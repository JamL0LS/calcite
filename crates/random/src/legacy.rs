use calcite_java::string_hash;

use crate::seed::position_seed;
use crate::{PositionalRandomFactory, RandomSource, marsaglia_polar_pair};

const MULTIPLIER: i64 = 25_214_903_917;
const INCREMENT: i64 = 11;
const MODULUS_MASK: i64 = (1 << 48) - 1;
const FLOAT_MULTIPLIER: f32 = 5.960_464_5e-8;
const DOUBLE_MULTIPLIER: f64 = 1.110_223_024_625_156_5e-16;

#[derive(Clone, Debug)]
pub struct LegacyRandom {
    seed: i64,
    next_next_gaussian: Option<f64>,
}

impl LegacyRandom {
    pub fn new(seed: i64) -> LegacyRandom {
        LegacyRandom {
            seed: scramble(seed),
            next_next_gaussian: None,
        }
    }

    fn next(&mut self, bits: u32) -> i32 {
        self.seed = self.seed.wrapping_mul(MULTIPLIER).wrapping_add(INCREMENT) & MODULUS_MASK;
        (self.seed >> (48 - bits)) as i32
    }

    pub fn state(&self) -> i64 {
        self.seed
    }

    pub fn set_wrapped_seed(&mut self, seed: i64) {
        self.seed = scramble(seed);
    }
}

fn scramble(seed: i64) -> i64 {
    (seed ^ MULTIPLIER) & MODULUS_MASK
}

impl RandomSource for LegacyRandom {
    type Positional = LegacyPositionalRandomFactory;

    fn fork(&mut self) -> LegacyRandom {
        LegacyRandom::new(self.next_long())
    }

    fn fork_positional(&mut self) -> LegacyPositionalRandomFactory {
        LegacyPositionalRandomFactory {
            seed: self.next_long(),
        }
    }

    fn set_seed(&mut self, seed: i64) {
        self.seed = scramble(seed);
        self.next_next_gaussian = None;
    }

    fn next_int(&mut self) -> i32 {
        self.next(32)
    }

    fn next_int_bounded(&mut self, bound: i32) -> i32 {
        assert!(bound > 0, "Bound must be positive");
        if bound & (bound - 1) == 0 {
            return ((i64::from(bound) * i64::from(self.next(31))) >> 31) as i32;
        }
        loop {
            let sample = self.next(31);
            let modulo = sample % bound;
            if sample.wrapping_sub(modulo).wrapping_add(bound - 1) >= 0 {
                return modulo;
            }
        }
    }

    fn next_long(&mut self) -> i64 {
        let upper = self.next(32);
        let lower = self.next(32);
        (i64::from(upper) << 32).wrapping_add(i64::from(lower))
    }

    fn next_boolean(&mut self) -> bool {
        self.next(1) != 0
    }

    fn next_float(&mut self) -> f32 {
        self.next(24) as f32 * FLOAT_MULTIPLIER
    }

    fn next_double(&mut self) -> f64 {
        let upper = self.next(26);
        let lower = self.next(27);
        ((i64::from(upper) << 27) + i64::from(lower)) as f64 * DOUBLE_MULTIPLIER
    }

    fn next_gaussian(&mut self) -> f64 {
        if let Some(value) = self.next_next_gaussian.take() {
            return value;
        }
        let (value, next) = marsaglia_polar_pair(self);
        self.next_next_gaussian = Some(next);
        value
    }
}

#[derive(Clone, Copy, Debug)]
pub struct LegacyPositionalRandomFactory {
    seed: i64,
}

impl PositionalRandomFactory for LegacyPositionalRandomFactory {
    type Random = LegacyRandom;

    fn at(&self, x: i32, y: i32, z: i32) -> LegacyRandom {
        LegacyRandom::new(position_seed(x, y, z) ^ self.seed)
    }

    fn from_hash_of(&self, name: &str) -> LegacyRandom {
        LegacyRandom::new(i64::from(string_hash(name)) ^ self.seed)
    }

    fn from_seed(&self, seed: i64) -> LegacyRandom {
        LegacyRandom::new(seed)
    }
}
