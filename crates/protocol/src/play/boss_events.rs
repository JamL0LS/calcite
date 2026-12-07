use calcite_data::packets::play::clientbound;
use calcite_nbt::Tag;

use crate::writer::PacketWriter;

const ADD: i32 = 0;
const REMOVE: i32 = 1;
const PROGRESS: i32 = 2;
const NAME: i32 = 3;
const STYLE: i32 = 4;
const PROPERTIES: i32 = 5;

pub struct BossBarLook<'a> {
    pub name: &'a Tag,
    pub progress: f32,
    pub color: i32,
    pub overlay: i32,
    pub properties: u8,
}

pub fn add_boss_bar(id: u128, look: &BossBarLook) -> Vec<u8> {
    let mut packet = boss_event(id, ADD);
    packet
        .nbt(look.name)
        .f32(look.progress)
        .varint(look.color)
        .varint(look.overlay)
        .u8(look.properties);
    packet.finish()
}

pub fn remove_boss_bar(id: u128) -> Vec<u8> {
    boss_event(id, REMOVE).finish()
}

pub fn boss_bar_progress(id: u128, progress: f32) -> Vec<u8> {
    let mut packet = boss_event(id, PROGRESS);
    packet.f32(progress);
    packet.finish()
}

pub fn boss_bar_name(id: u128, name: &Tag) -> Vec<u8> {
    let mut packet = boss_event(id, NAME);
    packet.nbt(name);
    packet.finish()
}

pub fn boss_bar_style(id: u128, color: i32, overlay: i32) -> Vec<u8> {
    let mut packet = boss_event(id, STYLE);
    packet.varint(color).varint(overlay);
    packet.finish()
}

pub fn boss_bar_properties(id: u128, properties: u8) -> Vec<u8> {
    let mut packet = boss_event(id, PROPERTIES);
    packet.u8(properties);
    packet.finish()
}

fn boss_event(id: u128, operation: i32) -> PacketWriter {
    let mut packet = PacketWriter::new(clientbound::BOSS_EVENT);
    packet.uuid(id).varint(operation);
    packet
}
