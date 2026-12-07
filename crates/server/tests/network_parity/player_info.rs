use calcite_protocol::Reader;

const ADD_PLAYER: u8 = 0x01;
const INITIALIZE_CHAT: u8 = 0x02;
const GAME_MODE: u8 = 0x04;
const LISTED: u8 = 0x08;
const LATENCY: u8 = 0x10;
const DISPLAY_NAME: u8 = 0x20;
const LIST_ORDER: u8 = 0x40;
const HAT: u8 = 0x80;
const TEXT_LIMIT: usize = 32767;
const KEY_LIMIT: usize = 512;
const SIGNATURE_LIMIT: usize = 4096;
const NO_LATENCY: u8 = 0;

pub fn without_latency(packet: &[u8]) -> Vec<u8> {
    masked(packet).unwrap_or_else(|| packet.to_vec())
}

fn masked(packet: &[u8]) -> Option<Vec<u8>> {
    let mut reader = Reader::new(packet);
    reader.varint().ok()?;
    let actions = reader.u8().ok()?;
    if actions & LATENCY == 0 {
        return None;
    }
    let entries = reader.varint().ok()?;
    let mut out = Vec::with_capacity(packet.len());
    let mut copied = 0;
    for _ in 0..entries {
        reader.uuid().ok()?;
        if actions & ADD_PLAYER != 0 {
            reader.byte_array(TEXT_LIMIT).ok()?;
            for _ in 0..reader.varint().ok()? {
                reader.byte_array(TEXT_LIMIT).ok()?;
                reader.byte_array(TEXT_LIMIT).ok()?;
                if reader.bool().ok()? {
                    reader.byte_array(TEXT_LIMIT).ok()?;
                }
            }
        }
        if actions & INITIALIZE_CHAT != 0 && reader.bool().ok()? {
            reader.uuid().ok()?;
            reader.i64().ok()?;
            reader.byte_array(KEY_LIMIT).ok()?;
            reader.byte_array(SIGNATURE_LIMIT).ok()?;
        }
        if actions & GAME_MODE != 0 {
            reader.varint().ok()?;
        }
        if actions & LISTED != 0 {
            reader.bool().ok()?;
        }
        out.extend_from_slice(&packet[copied..packet.len() - reader.remaining()]);
        reader.varint().ok()?;
        out.push(NO_LATENCY);
        copied = packet.len() - reader.remaining();
        if actions & DISPLAY_NAME != 0 && reader.bool().ok()? {
            break;
        }
        if actions & LIST_ORDER != 0 {
            reader.varint().ok()?;
        }
        if actions & HAT != 0 {
            reader.bool().ok()?;
        }
    }
    out.extend_from_slice(&packet[copied..]);
    Some(out)
}
