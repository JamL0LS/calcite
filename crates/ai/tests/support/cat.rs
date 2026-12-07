use calcite_ai::CatView;

use super::world::World;

#[derive(Default)]
pub struct Litter {
    pub lying: bool,
    pub blocked: bool,
}

impl CatView for World {
    fn lying(&self) -> bool {
        self.hunt.litter.lying
    }

    fn set_lying(&mut self, lying: bool) {
        self.hunt.litter.lying = lying;
        self.events.push(format!("lying {lying}"));
    }

    fn can_sit_on(&self, [x, y, z]: [i32; 3]) -> bool {
        !self.hunt.litter.blocked && (x * 3 + z * 5 + y).rem_euclid(13) == 0
    }

    fn can_lie_on(&self, [x, y, z]: [i32; 3]) -> bool {
        !self.hunt.litter.blocked && (x * 5 + z * 3 + y * 2).rem_euclid(17) == 0
    }
}
