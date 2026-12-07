use calcite_worldgen::feature::place_bonus_chest;

use super::Level;

impl Level {
    pub fn place_bonus_chest(&mut self, position: [i32; 3]) -> bool {
        self.grow_feature(|level, random| place_bonus_chest(level, random, position))
    }
}
