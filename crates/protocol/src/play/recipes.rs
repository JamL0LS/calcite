use calcite_data::packets::play::clientbound;

use crate::writer::PacketWriter;

pub struct RecipeBookEntry<'a> {
    pub display: &'a [u8],
    pub notification: bool,
    pub highlight: bool,
}

pub fn update_recipes(body: &[u8]) -> Vec<u8> {
    PacketWriter::new(clientbound::UPDATE_RECIPES)
        .bytes(body)
        .finish()
}

pub fn recipe_book_settings(settings: [bool; 8]) -> Vec<u8> {
    let mut packet = PacketWriter::new(clientbound::RECIPE_BOOK_SETTINGS);
    for setting in settings {
        packet.bool(setting);
    }
    packet.finish()
}

pub fn recipe_book_add(entries: &[RecipeBookEntry], replace: bool) -> Vec<u8> {
    let mut packet = PacketWriter::new(clientbound::RECIPE_BOOK_ADD);
    packet.varint(entries.len() as i32);
    for entry in entries {
        let flags = u8::from(entry.notification) | (u8::from(entry.highlight) << 1);
        packet.bytes(entry.display).u8(flags);
    }
    packet.bool(replace).finish()
}

pub fn recipe_book_remove(displays: &[u32]) -> Vec<u8> {
    let mut packet = PacketWriter::new(clientbound::RECIPE_BOOK_REMOVE);
    packet.varint(displays.len() as i32);
    for &display in displays {
        packet.varint(display as i32);
    }
    packet.finish()
}
