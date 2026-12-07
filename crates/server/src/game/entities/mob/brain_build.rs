use calcite_ai::brain::{Behavior, Timed};

use super::MobBehavior;
use super::view::MobCtx;

pub fn timed<T: 'static>(task: T, (min, max): (i32, i32)) -> Box<MobBehavior>
where
    Timed<T>: for<'a> Behavior<MobCtx<'a>>,
{
    Box::new(Timed::lasting(task, min, max))
}

pub fn default_timed<T: 'static>(task: T) -> Box<MobBehavior>
where
    Timed<T>: for<'a> Behavior<MobCtx<'a>>,
{
    Box::new(Timed::new(task))
}

pub fn type_id(name: &str) -> u32 {
    calcite_data::entity_type_id(name).expect("vanilla registers the type") as u32
}
