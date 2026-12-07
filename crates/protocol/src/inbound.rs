use crate::reader::{DecodeError, Reader};

#[derive(Debug, Clone, PartialEq, Eq)]
pub enum PacketError {
    UnknownId(i32),
    IdTooBig,
    IdTruncated,
    Malformed {
        name: &'static str,
        cause: DecodeError,
    },
    Oversized {
        state: &'static str,
        name: &'static str,
        class: &'static str,
        extra: usize,
    },
}

impl PacketError {
    pub fn java_message(&self) -> String {
        match self {
            PacketError::UnknownId(id) => {
                format!("io.netty.handler.codec.DecoderException: Received unknown packet id {id}")
            }
            PacketError::IdTooBig => {
                "io.netty.handler.codec.DecoderException: java.lang.RuntimeException: VarInt too big"
                    .to_owned()
            }
            PacketError::IdTruncated => {
                "io.netty.handler.codec.DecoderException: java.lang.IndexOutOfBoundsException"
                    .to_owned()
            }
            PacketError::Malformed { name, .. } => format!(
                "io.netty.handler.codec.DecoderException: Failed to decode packet 'serverbound/{name}'"
            ),
            PacketError::Oversized {
                state,
                name,
                class,
                extra,
            } => format!(
                "io.netty.handler.codec.DecoderException: java.io.IOException: Packet {state}/serverbound/{name} ({class}) was larger than I expected, found {extra} bytes extra whilst reading packet serverbound/{name}"
            ),
        }
    }
}

pub struct Table {
    pub state: &'static str,
    pub packets: &'static [(&'static str, &'static str)],
}

pub fn decode<T>(
    body: &[u8],
    table: &Table,
    read: impl FnOnce(i32, &mut Reader) -> Result<T, DecodeError>,
) -> Result<T, PacketError> {
    let mut reader = Reader::new(body);
    let id = reader.varint().map_err(|error| match error {
        DecodeError::VarIntTooBig => PacketError::IdTooBig,
        _ => PacketError::IdTruncated,
    })?;
    let &(name, class) = usize::try_from(id)
        .ok()
        .and_then(|index| table.packets.get(index))
        .ok_or(PacketError::UnknownId(id))?;
    let packet = read(id, &mut reader).map_err(|cause| PacketError::Malformed { name, cause })?;
    match reader.remaining() {
        0 => Ok(packet),
        extra => Err(PacketError::Oversized {
            state: table.state,
            name,
            class,
            extra,
        }),
    }
}
