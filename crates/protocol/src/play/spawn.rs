use calcite_data::packets::play::clientbound;

use crate::writer::PacketWriter;

const ITEM_STACK_SERIALIZER: i32 = 7;
const ENTITY_DATA_END: u8 = 0xff;

pub fn set_entity_item(entity_id: i32, index: u8, item: &[u8]) -> Vec<u8> {
    let mut packet = PacketWriter::new(clientbound::SET_ENTITY_DATA);
    packet
        .varint(entity_id)
        .u8(index)
        .varint(ITEM_STACK_SERIALIZER)
        .bytes(item)
        .u8(ENTITY_DATA_END);
    packet.finish()
}
