use crate::BlockState;
use crate::generated::{FACE_COUNTS, FACE_OCCLUSION, LIGHT_SHAPES, STATE_LIGHT};

const USES_SHAPE: u32 = 1 << 8;
const CAN_OCCLUDE: u32 = 1 << 9;
const PROPAGATES_SKYLIGHT_DOWN: u32 = 1 << 10;

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub struct LightProperties(u32);

impl LightProperties {
    pub fn emission(self) -> u8 {
        (self.0 & 15) as u8
    }

    pub fn dampening(self) -> u8 {
        (self.0 >> 4 & 15) as u8
    }

    pub fn uses_shape(self) -> bool {
        self.0 & USES_SHAPE != 0
    }

    pub fn can_occlude(self) -> bool {
        self.0 & CAN_OCCLUDE != 0
    }

    pub fn propagates_skylight_down(self) -> bool {
        self.0 & PROPAGATES_SKYLIGHT_DOWN != 0
    }

    pub fn is_empty_shape(self) -> bool {
        !self.can_occlude() || !self.uses_shape()
    }

    pub fn shape(self) -> u16 {
        (self.0 >> 16) as u16
    }

    pub fn face(self, direction: usize) -> u16 {
        LIGHT_SHAPES[usize::from(self.shape())][direction]
    }
}

impl BlockState {
    pub fn light(self) -> LightProperties {
        LightProperties(STATE_LIGHT[usize::from(self.id())])
    }
}

pub fn light_faces_occlude(axis: usize, first: u16, second: u16) -> bool {
    let count = FACE_COUNTS[axis];
    let words = count.div_ceil(64);
    let (first, second) = (usize::from(first), usize::from(second));
    FACE_OCCLUSION[axis][first * words + second / 64] >> (second % 64) & 1 == 1
}
