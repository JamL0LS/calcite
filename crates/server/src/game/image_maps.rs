// `/imagemap <columns> <rows> <url>`: downloads a picture, dithers it onto a grid of locked maps and gives them to
// the player who ran it, like ImageFrame's create command on Paper. The download and dithering run on their own
// thread and come back as Event::ImageMapReady, the way profile lookups do.
use std::io::Read;
use std::thread;
use std::time::Duration;

use super::Game;
use super::commands::{CommandSource, Origin, broadcast_inventory, play_pickup_sound};
use super::entities::Dropped;
use super::text::Text;
use crate::messages::{ConnectionId, Event};
use crate::services::agent;
use crate::world::maps::{create_picture_map, image_tiles};

const COMMAND: &str = "imagemap";
const USAGE: &str = "Usage: /imagemap <columns> <rows> <url>";
const PERMISSION: u8 = 2;
const MAX_SIDE: u32 = 8;
const MAX_BYTES: u64 = 16 * 1024 * 1024;
const MAX_PIXELS: u64 = 64 * 1024 * 1024;
const CONNECT_TIMEOUT: Duration = Duration::from_secs(5);
const READ_TIMEOUT: Duration = Duration::from_secs(15);
const THREAD: &str = "ImageMap-Download";

pub struct ImageMapRequest {
    player: ConnectionId,
    columns: u32,
    rows: u32,
}

pub type ImageMapResult = Result<Vec<Box<[u8]>>, String>;

struct Parsed<'a> {
    columns: u32,
    rows: u32,
    url: &'a str,
}

fn parse(arguments: &str) -> Result<Parsed<'_>, String> {
    let mut parts = arguments.trim().splitn(3, ' ');
    let mut side = |name: &str| -> Result<u32, String> {
        let value: u32 = parts.next().and_then(|text| text.parse().ok()).ok_or(USAGE)?;
        if !(1..=MAX_SIDE).contains(&value) {
            return Err(format!("{name} must be between 1 and {MAX_SIDE}"));
        }
        Ok(value)
    };
    let columns = side("columns")?;
    let rows = side("rows")?;
    let url = parts.next().map(str::trim).filter(|url| !url.is_empty()).ok_or(USAGE)?;
    if !(url.starts_with("https://") || url.starts_with("http://")) {
        return Err("The url must start with http:// or https://".to_owned());
    }
    Ok(Parsed { columns, rows, url })
}

fn download(url: &str) -> Result<Vec<u8>, String> {
    // shortcut: any http(s) host is allowed, including private addresses; add an allow list before letting non-ops use it.
    let response = agent(CONNECT_TIMEOUT, READ_TIMEOUT).get(url).call().map_err(|error| format!("Download failed: {error}"))?;
    let status = response.status().as_u16();
    if status != 200 {
        return Err(format!("Download failed: HTTP {status}"));
    }
    let mut bytes = Vec::new();
    response
        .into_body()
        .into_reader()
        .take(MAX_BYTES + 1)
        .read_to_end(&mut bytes)
        .map_err(|error| format!("Download failed: {error}"))?;
    if bytes.len() as u64 > MAX_BYTES {
        return Err(format!("The image is over {} MiB", MAX_BYTES / 1024 / 1024));
    }
    Ok(bytes)
}

fn decode(bytes: &[u8], columns: u32, rows: u32) -> ImageMapResult {
    let reader = image::ImageReader::new(std::io::Cursor::new(bytes))
        .with_guessed_format()
        .map_err(|error| format!("Could not read the image: {error}"))?;
    let (width, height) = reader.into_dimensions().map_err(|error| format!("Could not read the image: {error}"))?;
    if u64::from(width) * u64::from(height) > MAX_PIXELS {
        return Err(format!("The image is too large ({width} x {height})"));
    }
    let picture = image::load_from_memory(bytes).map_err(|error| format!("Could not read the image: {error}"))?;
    Ok(image_tiles(&picture.to_rgba8(), columns, rows))
}

fn tell(game: &Game, player: ConnectionId, message: &str, color: &str) {
    game.tell_player(player, &Text::literal(message).color(color).into_tag());
}

impl Game {
    /// Runs `/imagemap` when `command` is one; returns false for every other command.
    pub(in crate::game) fn try_image_map_command(&mut self, source: &CommandSource, command: &str) -> bool {
        let command = command.strip_prefix('/').unwrap_or(command);
        let Some(arguments) = command.strip_prefix(COMMAND).filter(|rest| rest.is_empty() || rest.starts_with(' ')) else {
            return false;
        };
        let Origin::Player(player) = source.origin else {
            return false;
        };
        if source.permission < PERMISSION {
            // Fall through to vanilla, which answers with its usual unknown-command error.
            return false;
        }
        let parsed = match parse(arguments) {
            Ok(parsed) => parsed,
            Err(message) => {
                tell(self, player, &message, "red");
                return true;
            }
        };
        let request = ImageMapRequest { player, columns: parsed.columns, rows: parsed.rows };
        let url = parsed.url.to_owned();
        let events = self.shared.events.clone();
        tell(self, player, &format!("Downloading {url} ..."), "gray");
        let spawned = thread::Builder::new().name(THREAD.to_owned()).spawn(move || {
            let result = download(&url).and_then(|bytes| decode(&bytes, request.columns, request.rows));
            let _ = events.send(Event::ImageMapReady { request, result });
        });
        if spawned.is_err() {
            tell(self, player, "Could not start the download", "red");
        }
        true
    }

    pub(in crate::game) fn image_map_ready(&mut self, request: ImageMapRequest, result: ImageMapResult) {
        let player = request.player;
        let tiles = match result {
            Ok(tiles) => tiles,
            Err(message) => {
                if self.player(player).is_some() {
                    tell(self, player, &message, "red");
                }
                return;
            }
        };
        let Some(level) = self.player(player).map(|listener| listener.level_index()) else {
            return;
        };
        let dimension = self.shared.world.levels[level].name.clone();
        let stacks: Vec<_> = {
            let mut maps = self.shared.world.maps.lock();
            tiles.iter().map(|colors| create_picture_map(&mut maps, colors, &dimension)).collect()
        };
        for mut stack in stacks {
            let Some(listener) = self.player_mut(player) else {
                return;
            };
            if !listener.add_item(&mut stack) || stack.count > 0 {
                self.drop_from_player(player, stack, Dropped::Owned);
            }
        }
        play_pickup_sound(self, player);
        broadcast_inventory(self, player);
        let message = format!(
            "Made a {} x {} image. Place the maps in item frames left to right, top row first.",
            request.columns, request.rows
        );
        self.tell_player(player, &Text::literal(&message).color("green").into_tag());
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn parses_arguments() {
        let parsed = parse(" 3 2 https://example.com/a b.png").ok().expect("valid");
        assert_eq!((parsed.columns, parsed.rows, parsed.url), (3, 2, "https://example.com/a b.png"));
        assert!(parse(" 0 2 https://example.com/a.png").is_err());
        assert!(parse(" 9 2 https://example.com/a.png").is_err());
        assert!(parse(" 2 2 file:///etc/passwd").is_err());
        assert!(parse("").is_err());
    }
}
