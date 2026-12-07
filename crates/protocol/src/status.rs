use calcite_data::packets::status::{clientbound, serverbound};

use crate::reader::{DecodeError, Reader};
use crate::writer::{EncodeError, write_utf, write_varint};

const MAX_STATUS_JSON: usize = 32767;

#[derive(Debug, Clone, Copy, PartialEq, Eq)]
pub enum Serverbound {
    StatusRequest,
    PingRequest(i64),
}

impl Serverbound {
    pub fn decode(body: &[u8]) -> Result<Serverbound, DecodeError> {
        let mut reader = Reader::new(body);
        let packet = match reader.varint()? {
            serverbound::STATUS_REQUEST => Serverbound::StatusRequest,
            serverbound::PING_REQUEST => Serverbound::PingRequest(reader.i64()?),
            id => return Err(DecodeError::UnknownPacket(id)),
        };
        reader.finish()?;
        Ok(packet)
    }

    pub fn encode(self) -> Vec<u8> {
        let mut out = Vec::new();
        match self {
            Serverbound::StatusRequest => write_varint(&mut out, serverbound::STATUS_REQUEST),
            Serverbound::PingRequest(time) => {
                write_varint(&mut out, serverbound::PING_REQUEST);
                out.extend_from_slice(&time.to_be_bytes());
            }
        }
        out
    }
}

pub fn status_response(json: &str) -> Result<Vec<u8>, EncodeError> {
    let mut out = Vec::with_capacity(json.len() + 4);
    write_varint(&mut out, clientbound::STATUS_RESPONSE);
    write_utf(&mut out, json, MAX_STATUS_JSON)?;
    Ok(out)
}

pub fn pong_response(time: i64) -> Vec<u8> {
    let mut out = Vec::with_capacity(9);
    write_varint(&mut out, clientbound::PONG_RESPONSE);
    out.extend_from_slice(&time.to_be_bytes());
    out
}
