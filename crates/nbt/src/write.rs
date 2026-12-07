use crate::mutf8::{self, Oversized};
use crate::tag::{Compound, Tag, java_double_bits, java_float_bits};

pub fn write_named(compound: &Compound, out: &mut Vec<u8>) -> Vec<Oversized> {
    let mut oversized = Vec::new();
    out.push(10);
    mutf8::write("", out, &mut oversized);
    write_compound(compound, out, &mut oversized);
    oversized
}

pub fn write_any(tag: Option<&Tag>, out: &mut Vec<u8>) {
    write_any_reporting(tag, out);
}

pub fn write_any_reporting(tag: Option<&Tag>, out: &mut Vec<u8>) -> Vec<Oversized> {
    let mut oversized = Vec::new();
    match tag {
        None => out.push(0),
        Some(tag) => {
            out.push(tag.type_id());
            write_payload(tag, out, &mut oversized);
        }
    }
    oversized
}

fn write_payload(tag: &Tag, out: &mut Vec<u8>, oversized: &mut Vec<Oversized>) {
    match tag {
        Tag::Byte(value) => out.push(*value as u8),
        Tag::Short(value) => out.extend_from_slice(&value.to_be_bytes()),
        Tag::Int(value) => out.extend_from_slice(&value.to_be_bytes()),
        Tag::Long(value) => out.extend_from_slice(&value.to_be_bytes()),
        Tag::Float(value) => out.extend_from_slice(&java_float_bits(*value).to_be_bytes()),
        Tag::Double(value) => out.extend_from_slice(&java_double_bits(*value).to_be_bytes()),
        Tag::ByteArray(values) => {
            write_length(values.len(), out);
            out.extend(values.iter().map(|value| *value as u8));
        }
        Tag::String(text) => mutf8::write(text, out, oversized),
        Tag::List(list) => write_list(list, out, oversized),
        Tag::Compound(compound) => write_compound(compound, out, oversized),
        Tag::IntArray(values) => {
            write_length(values.len(), out);
            values
                .iter()
                .for_each(|value| out.extend_from_slice(&value.to_be_bytes()));
        }
        Tag::LongArray(values) => {
            write_length(values.len(), out);
            values
                .iter()
                .for_each(|value| out.extend_from_slice(&value.to_be_bytes()));
        }
    }
}

fn write_length(length: usize, out: &mut Vec<u8>) {
    let length =
        i32::try_from(length).expect("NBT arrays and lists hold at most i32::MAX elements");
    out.extend_from_slice(&length.to_be_bytes());
}

fn write_compound(compound: &Compound, out: &mut Vec<u8>, oversized: &mut Vec<Oversized>) {
    for (key, tag) in compound.iter() {
        out.push(tag.type_id());
        mutf8::write(key, out, oversized);
        write_payload(tag, out, oversized);
    }
    out.push(0);
}

fn write_list(list: &[Tag], out: &mut Vec<u8>, oversized: &mut Vec<Oversized>) {
    let element_type = element_type(list);
    out.push(element_type);
    write_length(list.len(), out);
    for element in list {
        match element {
            Tag::Compound(compound) if element_type == 10 && !compound.is_wrapper() => {
                write_compound(compound, out, oversized)
            }
            _ if element_type == 10 => {
                out.push(element.type_id());
                mutf8::write("", out, oversized);
                write_payload(element, out, oversized);
                out.push(0);
            }
            _ => write_payload(element, out, oversized),
        }
    }
}

fn element_type(list: &[Tag]) -> u8 {
    let mut common = 0;
    for element in list {
        let type_id = element.type_id();
        if common == 0 {
            common = type_id;
        } else if common != type_id {
            return 10;
        }
    }
    common
}
