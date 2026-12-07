use crate::flags::Flags;
use crate::mob::MobView;
use crate::selector::Goal;

pub trait PufferView: MobView {
    fn scared(&self) -> bool;

    fn set_puffing(&mut self, puffing: bool);
}

#[derive(Default)]
pub struct PufferfishPuffGoal;

impl<C: PufferView> Goal<C> for PufferfishPuffGoal {
    fn flags(&self) -> Flags {
        Flags::NONE
    }

    fn can_use(&mut self, mob: &mut C) -> bool {
        mob.scared()
    }

    fn start(&mut self, mob: &mut C) {
        mob.set_puffing(true);
    }

    fn stop(&mut self, mob: &mut C) {
        mob.set_puffing(false);
    }
}
