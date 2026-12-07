use calcite_ai::brain::mobs::creaking::{CreakingView, update_activity};

use super::super::view::MobCtx;
use super::Hostile;
use super::creaking::{ATTACK_ANIMATION_TICKS, active, can_move};
use crate::game::entities::tick::Effect;

const ATTACK_EVENT: u8 = 4;

impl MobCtx<'_> {
    pub(in super::super) fn creaking_strike(&mut self) {
        let Some(Hostile::Creaking(creaking)) = self.hostile.as_deref_mut() else {
            return;
        };
        creaking.attack_ticks = ATTACK_ANIMATION_TICKS;
        self.effects.push(Effect::EventOf(self.id, ATTACK_EVENT));
    }
}

impl CreakingView for MobCtx<'_> {
    fn unfrozen(&self) -> bool {
        can_move(self.data)
    }

    fn activated(&self) -> bool {
        active(self.data)
    }
}

pub fn after_brain(ctx: &mut MobCtx<'_>) {
    update_activity(ctx);
}
