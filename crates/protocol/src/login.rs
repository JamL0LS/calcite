use calcite_data::packets::login::{clientbound, serverbound};

use crate::component::Component;
use crate::cookie;
use crate::inbound::{self, PacketError, Table};
use crate::profile::{Property, write_properties};
use crate::reader::{DecodeError, Reader};
use crate::writer::{EncodeError, PacketWriter, write_utf, write_varint};

const MAX_REASON_JSON: usize = 262144;
const MAX_NAME_LENGTH: usize = 16;
const MAX_QUERY_ANSWER: usize = 1048576;
const MAX_SERVER_ID: usize = 20;
const SERVER_ID: &str = "";

const TABLE: Table = Table {
    state: "login",
    packets: &serverbound::BY_ID,
};

#[derive(Debug, Clone, PartialEq, Eq)]
pub enum Serverbound {
    Hello { name: String, profile_id: u128 },
    Key { key: Vec<u8>, challenge: Vec<u8> },
    CustomQueryAnswer,
    LoginAcknowledged,
    CookieResponse,
}

impl Serverbound {
    pub fn decode(body: &[u8]) -> Result<Serverbound, PacketError> {
        inbound::decode(body, &TABLE, |id, reader| match id {
            serverbound::HELLO => Ok(Serverbound::Hello {
                name: reader.utf(MAX_NAME_LENGTH)?,
                profile_id: reader.uuid()?,
            }),
            serverbound::KEY => {
                let key = reader.byte_array(reader.remaining())?.to_vec();
                let challenge = reader.byte_array(reader.remaining())?.to_vec();
                Ok(Serverbound::Key { key, challenge })
            }
            serverbound::CUSTOM_QUERY_ANSWER => {
                reader.varint()?;
                if reader.rest().len() > MAX_QUERY_ANSWER {
                    return Err(DecodeError::TooLarge);
                }
                Ok(Serverbound::CustomQueryAnswer)
            }
            serverbound::LOGIN_ACKNOWLEDGED => Ok(Serverbound::LoginAcknowledged),
            serverbound::COOKIE_RESPONSE => {
                cookie::read_response(reader)?;
                Ok(Serverbound::CookieResponse)
            }
            _ => Err(DecodeError::UnknownPacket(id)),
        })
    }
}

pub fn hello(name: &str, profile_id: u128) -> Result<Vec<u8>, EncodeError> {
    let mut out = Vec::with_capacity(name.len() + 18);
    write_varint(&mut out, serverbound::HELLO);
    write_utf(&mut out, name, MAX_NAME_LENGTH)?;
    out.extend_from_slice(&profile_id.to_be_bytes());
    Ok(out)
}

pub fn login_acknowledged() -> Vec<u8> {
    let mut out = Vec::with_capacity(1);
    write_varint(&mut out, serverbound::LOGIN_ACKNOWLEDGED);
    out
}

pub fn login_disconnect(reason: &Component) -> Result<Vec<u8>, EncodeError> {
    let json = reason.to_json();
    let mut out = Vec::with_capacity(json.len() + 4);
    write_varint(&mut out, clientbound::LOGIN_DISCONNECT);
    write_utf(&mut out, &json, MAX_REASON_JSON)?;
    Ok(out)
}

pub fn login_compression(threshold: i32) -> Vec<u8> {
    let mut out = Vec::with_capacity(6);
    write_varint(&mut out, clientbound::LOGIN_COMPRESSION);
    write_varint(&mut out, threshold);
    out
}

pub fn login_finished(
    profile_id: u128,
    name: &str,
    properties: &[Property],
    session_id: u128,
) -> Result<Vec<u8>, EncodeError> {
    let mut packet = PacketWriter::new(clientbound::LOGIN_FINISHED);
    packet.uuid(profile_id).utf(name, MAX_NAME_LENGTH)?;
    write_properties(&mut packet, properties)?;
    Ok(packet.uuid(session_id).finish())
}

pub fn encryption_request(public_key: &[u8], challenge: &[u8]) -> Vec<u8> {
    PacketWriter::new(clientbound::HELLO)
        .utf(SERVER_ID, MAX_SERVER_ID)
        .expect("the server id is empty")
        .varint(public_key.len() as i32)
        .bytes(public_key)
        .varint(challenge.len() as i32)
        .bytes(challenge)
        .bool(true)
        .finish()
}

pub struct EncryptionRequest {
    pub server_id: String,
    pub public_key: Vec<u8>,
    pub challenge: Vec<u8>,
    pub authenticate: bool,
}

pub fn read_encryption_request(packet: &[u8]) -> Result<EncryptionRequest, DecodeError> {
    let mut reader = Reader::new(packet);
    if reader.varint()? != clientbound::HELLO {
        return Err(DecodeError::UnknownPacket(clientbound::HELLO));
    }
    let server_id = reader.utf(MAX_SERVER_ID)?;
    let public_key = reader.byte_array(reader.remaining())?.to_vec();
    let challenge = reader.byte_array(reader.remaining())?.to_vec();
    let authenticate = reader.bool()?;
    reader.finish()?;
    Ok(EncryptionRequest {
        server_id,
        public_key,
        challenge,
        authenticate,
    })
}

pub fn key(encrypted_secret: &[u8], encrypted_challenge: &[u8]) -> Vec<u8> {
    PacketWriter::new(serverbound::KEY)
        .varint(encrypted_secret.len() as i32)
        .bytes(encrypted_secret)
        .varint(encrypted_challenge.len() as i32)
        .bytes(encrypted_challenge)
        .finish()
}
