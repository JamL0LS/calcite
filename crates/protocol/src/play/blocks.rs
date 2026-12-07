use calcite_data::packets::play::clientbound;

use crate::writer::PacketWriter;

const POSITION_BITS: u32 = 12;

pub fn section_blocks_update(section: i64, changes: &[(i16, i32)]) -> Vec<u8> {
    let mut packet = PacketWriter::new(clientbound::SECTION_BLOCKS_UPDATE);
    packet.i64(section).varint(changes.len() as i32);
    for &(position, state) in changes {
        packet.varlong((i64::from(state) << POSITION_BITS) | i64::from(position));
    }
    packet.finish()
}

pub fn level_event(kind: i32, position: i64, data: i32, global: bool) -> Vec<u8> {
    PacketWriter::new(clientbound::LEVEL_EVENT)
        .i32(kind)
        .i64(position)
        .i32(data)
        .bool(global)
        .finish()
}

pub fn block_event(position: i64, b0: u8, b1: u8, block: i32) -> Vec<u8> {
    PacketWriter::new(clientbound::BLOCK_EVENT)
        .i64(position)
        .u8(b0)
        .u8(b1)
        .varint(block)
        .finish()
}

pub fn block_entity_data(position: i64, kind: i32, tag: &calcite_nbt::Compound) -> Vec<u8> {
    PacketWriter::new(clientbound::BLOCK_ENTITY_DATA)
        .i64(position)
        .varint(kind)
        .nbt(&calcite_nbt::Tag::Compound(tag.clone()))
        .finish()
}

pub fn chunks_biomes(chunks: &[((i32, i32), Vec<u8>)]) -> Vec<u8> {
    let mut packet = PacketWriter::new(clientbound::CHUNKS_BIOMES);
    packet.varint(chunks.len() as i32);
    for ((x, z), data) in chunks {
        let position = i64::from(*x as u32) | (i64::from(*z as u32) << 32);
        packet.i64(position).bytes(data);
    }
    packet.finish()
}
