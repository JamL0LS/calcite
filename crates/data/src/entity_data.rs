use crate::generated::{ENTITY_DATA, ENTITY_LINEAGE};

#[derive(Clone, Copy, Debug, PartialEq)]
pub enum DataDefault {
    Byte(u8),
    Int(i32),
    Long(i64),
    Float(f32),
    Bool(bool),
    Text(&'static str),
    Component(&'static str),
    Empty,
    Item(&'static str),
    Floats3([f32; 3]),
    Floats4([f32; 4]),
    BlockPos([i32; 3]),
    Id(i32),
    Holder(&'static str, &'static str),
    Opaque(&'static str),
}

#[derive(Clone, Copy, Debug, PartialEq)]
pub struct EntityDataSlot {
    pub owner: &'static str,
    pub field: &'static str,
    pub serializer: u8,
    pub default: DataDefault,
}

pub fn entity_data_layout(entity_type: usize) -> &'static [EntityDataSlot] {
    ENTITY_DATA[entity_type]
}

pub fn entity_class(entity_type: usize) -> &'static str {
    ENTITY_LINEAGE[entity_type][0]
}

pub fn entity_is(entity_type: usize, class: &str) -> bool {
    ENTITY_LINEAGE[entity_type].contains(&class)
}
