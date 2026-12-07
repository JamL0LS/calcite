use crate::reader::{DecodeError, Reader};

const MAX_PAYLOAD: usize = 5120;

pub fn read_response(reader: &mut Reader) -> Result<(), DecodeError> {
    reader.identifier()?;
    if reader.bool()? {
        reader.byte_array(MAX_PAYLOAD)?;
    }
    Ok(())
}
