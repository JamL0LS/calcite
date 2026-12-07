#![allow(clippy::all)]

use std::borrow::Cow;

use crate::aabb::Aabb;
use crate::shape::ShapeData;

pub(crate) struct StateShapes {
    pub(crate) collision: u16,
    pub(crate) outline: u16,
    pub(crate) interaction: u16,
    pub(crate) visual: u16,
    pub(crate) flags: u8,
    pub(crate) detail: u8,
    pub(crate) fluid: u16,
}

pub(crate) struct BlockShapeRule {
    pub(crate) offset: u8,
    pub(crate) max_horizontal: f32,
    pub(crate) max_vertical: f32,
    pub(crate) rule: u8,
    pub(crate) item: u32,
}

include!(concat!(env!("OUT_DIR"), "/shapes.rs"));
