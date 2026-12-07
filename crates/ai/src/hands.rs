use crate::mob::MobView;

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub enum Hand {
    Main,
    Off,
}

pub trait ItemHands: MobView {
    fn using_item(&self) -> bool;

    fn start_using_item(&mut self, hand: Hand);

    fn stop_using_item(&mut self);

    fn ticks_using_item(&self) -> i32;
}
