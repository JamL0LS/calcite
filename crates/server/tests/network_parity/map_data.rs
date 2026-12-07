use calcite_protocol::Reader;

use super::normalize::hex;

pub fn masked_rotations(mut reader: Reader) -> Option<String> {
    let map = reader.varint().ok()?;
    let scale = reader.u8().ok()?;
    let locked = reader.bool().ok()?;
    if !reader.bool().ok()? {
        return None;
    }
    let mut shown = format!("map_item_data {map} scale {scale} locked {locked}");
    for _ in 0..reader.varint().ok()? {
        let kind = reader.varint().ok()?;
        let (x, y) = (reader.i8().ok()?, reader.i8().ok()?);
        reader.u8().ok()?;
        if reader.bool().ok()? {
            return None;
        }
        shown.push_str(&format!(" decoration {kind} at {x} {y} rotation masked"));
    }
    Some(format!("{shown} colors {}", hex(reader.rest())))
}
