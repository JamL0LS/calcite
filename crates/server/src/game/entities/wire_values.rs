use calcite_data::data_serializers::{LONG, OPTIONAL_LIVING_ENTITY_REFERENCE};
use calcite_protocol::play::EntityValue;

const VARLONG_BITS: u32 = 7;
const VARLONG_MORE: u8 = 0x80;
const VARLONG_MASK: u64 = 0x7f;
const PRESENT: u8 = 1;
const UUID_BYTES: usize = 16;

pub fn long_value(value: i64) -> EntityValue {
    let mut bytes = Vec::new();
    let mut rest = value as u64;
    loop {
        let low = (rest & VARLONG_MASK) as u8;
        rest >>= VARLONG_BITS;
        if rest == 0 {
            bytes.push(low);
            break;
        }
        bytes.push(low | VARLONG_MORE);
    }
    EntityValue::Raw(i32::from(LONG), bytes)
}

pub fn long_of(value: &EntityValue) -> i64 {
    let EntityValue::Raw(_, bytes) = value else {
        return 0;
    };
    let mut result = 0u64;
    for (index, byte) in bytes.iter().enumerate() {
        result |= (u64::from(*byte) & VARLONG_MASK) << (VARLONG_BITS * index as u32);
    }
    result as i64
}

pub fn reference_value(uuid: Option<u128>) -> EntityValue {
    let wire = i32::from(OPTIONAL_LIVING_ENTITY_REFERENCE);
    match uuid {
        None => EntityValue::Empty(wire),
        Some(uuid) => {
            let mut bytes = vec![PRESENT];
            bytes.extend_from_slice(&uuid.to_be_bytes());
            EntityValue::Raw(wire, bytes)
        }
    }
}

pub fn reference_of(value: &EntityValue) -> Option<u128> {
    let EntityValue::Raw(_, bytes) = value else {
        return None;
    };
    let uuid: [u8; UUID_BYTES] = bytes.get(1..=UUID_BYTES)?.try_into().ok()?;
    Some(u128::from_be_bytes(uuid))
}
