use calcite_data::packets::play::clientbound;

use crate::reader::MAX_STRING;
use crate::writer::{EncodeError, PacketWriter};

pub struct AdvancementProgress<'a> {
    pub id: &'a str,
    pub criteria: Vec<(&'a str, Option<i64>)>,
}

pub fn update_advancements(
    reset: bool,
    added: &[&[u8]],
    removed: &[&str],
    progress: &[AdvancementProgress],
    show_advancements: bool,
) -> Result<Vec<u8>, EncodeError> {
    let mut packet = PacketWriter::new(clientbound::UPDATE_ADVANCEMENTS);
    packet.bool(reset).varint(added.len() as i32);
    for entry in added {
        packet.bytes(entry);
    }
    packet.varint(removed.len() as i32);
    for id in removed {
        packet.utf(id, MAX_STRING)?;
    }
    packet.varint(progress.len() as i32);
    for advancement in progress {
        packet
            .utf(advancement.id, MAX_STRING)?
            .varint(advancement.criteria.len() as i32);
        for &(name, obtained) in &advancement.criteria {
            packet.utf(name, MAX_STRING)?.bool(obtained.is_some());
            if let Some(time) = obtained {
                packet.i64(time);
            }
        }
    }
    Ok(packet.bool(show_advancements).finish())
}
