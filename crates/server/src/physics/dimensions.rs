use serde::Deserialize;

use super::Aabb;

#[derive(Clone, Copy, Debug, PartialEq, Deserialize)]
#[serde(rename_all = "kebab-case", deny_unknown_fields)]
pub struct Dimensions {
    pub width: f32,
    pub height: f32,
    pub eye_height: f32,
}

impl Dimensions {
    pub fn area(self, [x, y, z]: [f64; 3]) -> Aabb {
        let half = f64::from(self.width / 2.0);
        let height = f64::from(self.height);
        Aabb::new([x - half, y, z - half], [x + half, y + height, z + half])
    }

    pub fn scaled(self, scale: f32) -> Dimensions {
        if scale == 1.0 {
            return self;
        }
        Dimensions {
            width: self.width * scale,
            height: self.height * scale,
            eye_height: self.eye_height * scale,
        }
    }
}
