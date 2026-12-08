// Turns a picture into map colour bytes, the way ImageFrame does on Paper: stretch to the map grid, then
// Floyd-Steinberg dither onto the map palette.
use image::RgbaImage;
use image::imageops::{FilterType, resize};

use super::data::MAP_SIZE;

const SIZE: u32 = MAP_SIZE as u32;
const TRANSPARENT: u8 = 0;
const OPAQUE_FROM: u8 = 128;

// Base colours of vanilla MapColor, by id. Id 0 is "none" and draws as transparent. Checked by base_colours_match_vanilla.
const BASE: [u32; 62] = [
    0x000000, 0x7FB238, 0xF7E9A3, 0xC7C7C7, 0xFF0000, 0xA0A0FF, 0xA7A7A7, 0x007C00, 0xFFFFFF, 0xA4A8B8, 0x976D4D,
    0x707070, 0x4040FF, 0x8F7748, 0xFFFCF5, 0xD87F33, 0xB24CD8, 0x6699D8, 0xE5E533, 0x7FCC19, 0xF27FA5, 0x4C4C4C,
    0x999999, 0x4C7F99, 0x7F3FB2, 0x334CB2, 0x664C33, 0x667F33, 0x993333, 0x191919, 0xFAEE4D, 0x5CDBD5, 0x4A80FF,
    0x00D93A, 0x815631, 0x700200, 0xD1B1A1, 0x9F5224, 0x95576C, 0x706C8A, 0xBA8524, 0x677535, 0xA04D4E, 0x392923,
    0x876B62, 0x575C5C, 0x7A4958, 0x4C3E5C, 0x4C3223, 0x4C522A, 0x8E3C2E, 0x251610, 0xBD3031, 0x943F61, 0x5C191D,
    0x167E86, 0x3A8E8C, 0x562C3E, 0x14B485, 0x646464, 0xD8AF93, 0x7FA796,
];
// MapColor.Brightness LOW, NORMAL, HIGH, LOWEST: the low two bits of a packed colour.
const BRIGHTNESS: [u32; 4] = [180, 220, 255, 135];

fn palette() -> Vec<(u8, [i32; 3])> {
    let mut colors = Vec::with_capacity((BASE.len() - 1) * BRIGHTNESS.len());
    for (id, rgb) in BASE.iter().enumerate().skip(1) {
        for (shade, multiplier) in BRIGHTNESS.iter().enumerate() {
            let channel = |shift: u32| ((rgb >> shift & 0xFF) * multiplier / 255) as i32;
            colors.push(((id as u8) << 2 | shade as u8, [channel(16), channel(8), channel(0)]));
        }
    }
    colors
}

fn nearest(palette: &[(u8, [i32; 3])], rgb: [i32; 3]) -> (u8, [i32; 3]) {
    let distance = |color: &[i32; 3]| (0..3).map(|i| (color[i] - rgb[i]).pow(2)).sum::<i32>();
    *palette
        .iter()
        .min_by_key(|(_, color)| distance(color))
        .expect("the palette is not empty")
}

/// Stretches `picture` over a `columns` x `rows` grid of maps and returns each map's 128 x 128 colour bytes,
/// row by row from the top left.
pub fn image_tiles(picture: &RgbaImage, columns: u32, rows: u32) -> Vec<Box<[u8]>> {
    let (width, height) = (columns * SIZE, rows * SIZE);
    let scaled = resize(picture, width, height, FilterType::Triangle);
    let palette = palette();
    let mut colors = vec![TRANSPARENT; (width * height) as usize];
    let mut error = vec![[0i32; 3]; (width * height) as usize];
    for y in 0..height {
        for x in 0..width {
            let index = (y * width + x) as usize;
            let pixel = scaled.get_pixel(x, y).0;
            if pixel[3] < OPAQUE_FROM {
                continue;
            }
            let wanted = [0, 1, 2].map(|i| (i32::from(pixel[i]) + error[index][i]).clamp(0, 255));
            let (packed, got) = nearest(&palette, wanted);
            colors[index] = packed;
            let spill = [0, 1, 2].map(|i| wanted[i] - got[i]);
            let mut spread = |dx: i32, dy: u32, weight: i32| {
                let (nx, ny) = (x as i32 + dx, y + dy);
                if nx < 0 || nx >= width as i32 || ny >= height {
                    return;
                }
                let target = &mut error[(ny * width + nx as u32) as usize];
                for i in 0..3 {
                    target[i] += spill[i] * weight / 16;
                }
            };
            spread(1, 0, 7);
            spread(-1, 1, 3);
            spread(0, 1, 5);
            spread(1, 1, 1);
        }
    }
    let mut tiles = Vec::with_capacity((columns * rows) as usize);
    for row in 0..rows {
        for column in 0..columns {
            let mut tile = Vec::with_capacity((SIZE * SIZE) as usize);
            for y in 0..SIZE {
                let start = ((row * SIZE + y) * width + column * SIZE) as usize;
                tile.extend_from_slice(&colors[start..start + SIZE as usize]);
            }
            tiles.push(tile.into_boxed_slice());
        }
    }
    tiles
}

#[cfg(test)]
mod tests {
    use image::{Rgba, RgbaImage};

    use super::*;

    #[test]
    fn splits_into_tiles_and_matches_exact_palette_colours() {
        // Left half pure white (SNOW, HIGH = 8 << 2 | 2), right half fully transparent.
        let picture = RgbaImage::from_fn(256, 128, |x, _| if x < 128 { Rgba([255, 255, 255, 255]) } else { Rgba([0, 0, 0, 0]) });
        let tiles = image_tiles(&picture, 2, 1);
        assert_eq!(tiles.len(), 2);
        assert!(tiles.iter().all(|tile| tile.len() == 128 * 128));
        assert!(tiles[0][1..127].iter().all(|&color| color == 8 << 2 | 2));
        assert!(tiles[1][2..].iter().all(|&color| color == TRANSPARENT));
    }

    #[test]
    fn palette_has_every_shade_of_every_colour() {
        assert_eq!(palette().len(), 61 * 4);
        assert_eq!(nearest(&palette(), [255, 0, 0]).0, 4 << 2 | 2);
    }

    #[test]
    fn base_colours_match_vanilla() {
        let vanilla = calcite_vanilla::Vanilla::locate(std::path::Path::new(env!("CARGO_MANIFEST_DIR")));
        let source = std::fs::read_to_string(vanilla.resources().join("net/minecraft/world/level/material/MapColor.java"))
            .expect("the decompiled MapColor is readable");
        let colours: Vec<u32> = source
            .lines()
            .filter_map(|line| line.split_once("new MapColor(")?.1.split_once(')'))
            .map(|(args, _)| args.split(", ").nth(1).expect("an id and a colour").parse().expect("a decimal colour"))
            .collect();
        assert_eq!(colours, BASE);
    }
}
