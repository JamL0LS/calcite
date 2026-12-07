use calcite_random::{LegacyRandom, RandomSource, XoroshiroRandom};
use calcite_world::SequenceRandom;

pub trait LootRandom {
    fn next_int_bounded(&mut self, bound: i32) -> i32;
    fn next_float(&mut self) -> f32;
    fn next_boolean(&mut self) -> bool;

    fn with_level(&mut self, _draw: &mut dyn FnMut(&mut dyn LootRandom)) -> bool {
        false
    }

    fn with_sequence(&mut self, _key: &str, _draw: &mut dyn FnMut(&mut dyn LootRandom)) -> bool {
        false
    }
}

impl<T: LootRandom + ?Sized> LootRandom for &mut T {
    fn next_int_bounded(&mut self, bound: i32) -> i32 {
        (**self).next_int_bounded(bound)
    }

    fn next_float(&mut self) -> f32 {
        (**self).next_float()
    }

    fn next_boolean(&mut self) -> bool {
        (**self).next_boolean()
    }

    fn with_level(&mut self, draw: &mut dyn FnMut(&mut dyn LootRandom)) -> bool {
        (**self).with_level(draw)
    }

    fn with_sequence(&mut self, key: &str, draw: &mut dyn FnMut(&mut dyn LootRandom)) -> bool {
        (**self).with_sequence(key, draw)
    }
}

impl LootRandom for LegacyRandom {
    fn next_int_bounded(&mut self, bound: i32) -> i32 {
        RandomSource::next_int_bounded(self, bound)
    }

    fn next_float(&mut self) -> f32 {
        RandomSource::next_float(self)
    }

    fn next_boolean(&mut self) -> bool {
        RandomSource::next_boolean(self)
    }
}

impl LootRandom for XoroshiroRandom {
    fn next_int_bounded(&mut self, bound: i32) -> i32 {
        RandomSource::next_int_bounded(self, bound)
    }

    fn next_float(&mut self) -> f32 {
        RandomSource::next_float(self)
    }

    fn next_boolean(&mut self) -> bool {
        RandomSource::next_boolean(self)
    }
}

impl LootRandom for SequenceRandom<'_> {
    fn next_int_bounded(&mut self, bound: i32) -> i32 {
        SequenceRandom::next_int_bounded(self, bound)
    }

    fn next_float(&mut self) -> f32 {
        SequenceRandom::next_float(self)
    }

    fn next_boolean(&mut self) -> bool {
        SequenceRandom::next_boolean(self)
    }

    fn with_sequence(&mut self, key: &str, draw: &mut dyn FnMut(&mut dyn LootRandom)) -> bool {
        draw(&mut self.other(key));
        true
    }
}
