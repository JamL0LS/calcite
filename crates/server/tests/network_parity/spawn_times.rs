use calcite_data::packets::play::clientbound as play_out;
use calcite_protocol::Reader;

const NAME: &[u8] = b"next_mob_spawns_at";
const LONG_TAG: u8 = 4;
const LONG_BYTES: usize = 8;

pub fn masked(packet: &[u8]) -> Option<Vec<u8>> {
    if Reader::new(packet).varint().ok()? != play_out::BLOCK_ENTITY_DATA {
        return None;
    }
    let mut key = vec![LONG_TAG, 0, NAME.len() as u8];
    key.extend_from_slice(NAME);
    let start = packet.windows(key.len()).position(|window| window == key)? + key.len();
    let mut masked = packet.to_vec();
    masked.get_mut(start..start + LONG_BYTES)?.fill(0);
    Some(masked)
}
