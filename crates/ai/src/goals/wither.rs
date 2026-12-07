use crate::flags::{Flag, Flags};
use crate::mob::MobView;
use crate::selector::Goal;

pub trait WitherView: MobView {
    fn invulnerable_ticks(&self) -> i32;
}

pub struct WitherDoNothingGoal;

impl<C: WitherView> Goal<C> for WitherDoNothingGoal {
    fn flags(&self) -> Flags {
        Flags::of(&[Flag::Move, Flag::Jump, Flag::Look])
    }

    fn can_use(&mut self, mob: &mut C) -> bool {
        mob.invulnerable_ticks() > 0
    }
}
