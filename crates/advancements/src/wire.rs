use calcite_protocol::{write_utf, write_varint};

const MAX_STRING: usize = 32767;

pub fn identifier(out: &mut Vec<u8>, id: &str) {
    write_utf(out, id, MAX_STRING).expect("identifiers are short");
}

pub fn optional_identifier(out: &mut Vec<u8>, id: Option<&str>) {
    match id {
        Some(id) => {
            out.push(1);
            identifier(out, id);
        }
        None => out.push(0),
    }
}

pub fn requirements(out: &mut Vec<u8>, groups: &[Vec<String>]) {
    write_varint(out, groups.len() as i32);
    for group in groups {
        write_varint(out, group.len() as i32);
        for name in group {
            identifier(out, name);
        }
    }
}
