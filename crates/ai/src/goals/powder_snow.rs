use crate::flags::{Flag, Flags};
use crate::mob::MobView;
use crate::selector::Goal;

#[derive(Default)]
pub struct ClimbOnTopOfPowderSnowGoal;

impl<C: MobView> Goal<C> for ClimbOnTopOfPowderSnowGoal {
    fn flags(&self) -> Flags {
        Flags::of(&[Flag::Jump])
    }

    fn can_use(&mut self, mob: &mut C) -> bool {
        mob.climbs_out_of_powder_snow()
    }

    fn requires_update_every_tick(&self) -> bool {
        true
    }

    fn tick(&mut self, mob: &mut C) {
        mob.controls().jump.jump();
    }
}
