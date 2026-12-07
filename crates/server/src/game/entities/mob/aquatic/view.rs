use calcite_ai::{FleeRoom, Glimpse, MobView, SquidView, SwimmerView};
use calcite_pathfinding::{BlockPathTypes, PathComputationType};

use super::Aquatic;
use crate::game::entities::mob::MobCtx;

impl SquidView for MobCtx<'_> {
    fn has_movement_vector(&self) -> bool {
        matches!(self.aquatic.as_deref(), Some(Aquatic::Squid(squid)) if squid.motion.moving())
    }

    fn set_movement_vector(&mut self, vector: [f64; 3]) {
        if let Some(Aquatic::Squid(squid)) = self.aquatic.as_deref_mut() {
            squid.motion.movement_vector = vector;
        }
    }

    fn hurt_by_mob(&self) -> Option<Glimpse> {
        self.glimpse(self.hurt_by_mob?)
    }

    fn flee_room(&self, block: [i32; 3]) -> FleeRoom {
        let state = self.me.world.block_state(self.me.level, block);
        if state.fluid().is_water() {
            FleeRoom::Water
        } else if state.is_air() {
            FleeRoom::Air
        } else {
            FleeRoom::Blocked
        }
    }
}

impl SwimmerView for MobCtx<'_> {
    fn swimmable(&self, block: [i32; 3]) -> bool {
        let state = self.me.world.block_state(self.me.level, block);
        BlockPathTypes::current().is_pathfindable(state, PathComputationType::Water)
    }
}
