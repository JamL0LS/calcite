use calcite_nbt::Tag;

pub use super::super::text::compound;

use super::super::component::{self, Component};
use super::super::scoreboard::Team;
use crate::messages::Profile;

pub fn left_message(player: &Profile, team: Option<&Team>) -> Tag {
    compound(vec![
        ("translate", text("multiplayer.player.left")),
        ("with", Tag::List(vec![display_name(player, team)])),
        ("color", text("yellow")),
    ])
}

pub fn joined_message(player: &Profile, old_name: Option<&str>, team: Option<&Team>) -> Tag {
    let mut with = vec![display_name(player, team)];
    let key = match old_name {
        Some(old_name) if !old_name.eq_ignore_ascii_case(&player.name) => {
            with.push(text(old_name));
            "multiplayer.player.joined.renamed"
        }
        _ => "multiplayer.player.joined",
    };
    compound(vec![
        ("translate", text(key)),
        ("with", Tag::List(with)),
        ("color", text("yellow")),
    ])
}

pub fn display_name(player: &Profile, team: Option<&Team>) -> Tag {
    component::encode(&display_component(player, team))
}

pub fn display_component(player: &Profile, team: Option<&Team>) -> Component {
    let name = Component::literal(player.name.clone());
    let name = match team {
        Some(team) => team.format_name(name),
        None => name,
    };
    component::decorate_player_name(name, &player.name, player.id)
}

pub fn text(value: &str) -> Tag {
    Tag::String(value.to_owned())
}
