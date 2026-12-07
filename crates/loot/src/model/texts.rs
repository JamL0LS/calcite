use std::sync::Arc;

use calcite_nbt::Tag;

use super::tables::EntityTarget;

#[derive(Debug)]
pub struct EntityText {
    pub target: EntityTarget,
    pub lines: Box<[Tag]>,
}

#[derive(Clone, Debug)]
pub struct ResolvedText {
    pub text: usize,
    pub lines: Box<[Result<Tag, String>]>,
}

impl EntityText {
    pub fn address(&self) -> usize {
        std::ptr::from_ref(self) as usize
    }
}

pub type SharedText = Arc<EntityText>;
