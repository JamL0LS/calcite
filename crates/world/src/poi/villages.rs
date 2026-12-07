use crate::pos_hash::PosSet;

use calcite_data::tag_generation;

use super::SectionKey;

pub const MAX_VILLAGE_DISTANCE: i32 = 6;
pub const NOT_VILLAGE: i32 = 7;
const LISTED_CENTERS: usize = 64;

#[derive(Default)]
pub struct Villages {
    centers: PosSet<SectionKey>,
    stale: PosSet<SectionKey>,
    generation: u64,
}

impl Villages {
    pub fn changed(&mut self, key: SectionKey) {
        self.stale.insert(key);
    }

    pub fn refresh(
        &mut self,
        loaded: impl Iterator<Item = SectionKey>,
        is_center: impl Fn(SectionKey) -> bool,
    ) {
        let generation = tag_generation();
        if self.generation != generation {
            self.generation = generation;
            self.centers.clear();
            self.stale = loaded.collect();
        }
        for key in self.stale.drain() {
            if is_center(key) {
                self.centers.insert(key);
            } else {
                self.centers.remove(&key);
            }
        }
    }

    pub fn distance(&self, (x, y, z): SectionKey) -> i32 {
        if self.centers.len() <= LISTED_CENTERS {
            return self
                .centers
                .iter()
                .map(|&(center_x, center_y, center_z)| {
                    (center_x - x)
                        .abs()
                        .max((center_y - y).abs())
                        .max((center_z - z).abs())
                })
                .filter(|distance| *distance <= MAX_VILLAGE_DISTANCE)
                .min()
                .unwrap_or(NOT_VILLAGE);
        }
        for distance in 0..=MAX_VILLAGE_DISTANCE {
            for dx in -distance..=distance {
                for dy in -distance..=distance {
                    for dz in -distance..=distance {
                        if dx.abs().max(dy.abs()).max(dz.abs()) == distance
                            && self.centers.contains(&(x + dx, y + dy, z + dz))
                        {
                            return distance;
                        }
                    }
                }
            }
        }
        NOT_VILLAGE
    }
}
