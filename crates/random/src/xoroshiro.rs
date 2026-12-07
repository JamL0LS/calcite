use crate::seed::{
    GOLDEN_RATIO_64, SILVER_RATIO_64, Seed128, position_seed, seed_from_hash_of,
    upgrade_seed_to_128bit,
};
use crate::{PositionalRandomFactory, RandomSource, marsaglia_polar_pair};

const FLOAT_UNIT: f32 = 5.960_464_5e-8;
const DOUBLE_UNIT: f64 = 1.110_223_024_625_156_5e-16;

#[derive(Clone, Debug)]
pub struct XoroshiroRandom {
    lo: i64,
    hi: i64,
    next_next_gaussian: Option<f64>,
}

impl XoroshiroRandom {
    pub fn new(seed: i64) -> XoroshiroRandom {
        XoroshiroRandom::from_seed128(upgrade_seed_to_128bit(seed))
    }

    pub fn from_seed128(seed: Seed128) -> XoroshiroRandom {
        XoroshiroRandom::from_parts(seed.lo, seed.hi)
    }

    pub fn from_parts(lo: i64, hi: i64) -> XoroshiroRandom {
        let (lo, hi) = if lo | hi == 0 {
            (GOLDEN_RATIO_64, SILVER_RATIO_64)
        } else {
            (lo, hi)
        };
        XoroshiroRandom {
            lo,
            hi,
            next_next_gaussian: None,
        }
    }

    pub fn parts(&self) -> [i64; 2] {
        [self.lo, self.hi]
    }

    fn next_bits(&mut self, bits: u32) -> u64 {
        (self.next_long() as u64) >> (64 - bits)
    }
}

impl RandomSource for XoroshiroRandom {
    type Positional = XoroshiroPositionalRandomFactory;

    fn fork(&mut self) -> XoroshiroRandom {
        let lo = self.next_long();
        let hi = self.next_long();
        XoroshiroRandom::from_parts(lo, hi)
    }

    fn fork_positional(&mut self) -> XoroshiroPositionalRandomFactory {
        let lo = self.next_long();
        let hi = self.next_long();
        XoroshiroPositionalRandomFactory { lo, hi }
    }

    fn set_seed(&mut self, seed: i64) {
        *self = XoroshiroRandom::new(seed);
    }

    fn next_int(&mut self) -> i32 {
        self.next_long() as i32
    }

    fn next_int_bounded(&mut self, bound: i32) -> i32 {
        assert!(bound > 0, "Bound must be positive");
        let bound = u64::from(bound as u32);
        let mut multiplied = u64::from(self.next_int() as u32) * bound;
        let mut fraction = multiplied & 0xFFFF_FFFF;
        if fraction < bound {
            let unbiased_start = u64::from((bound as u32).wrapping_neg() % bound as u32);
            while fraction < unbiased_start {
                multiplied = u64::from(self.next_int() as u32) * bound;
                fraction = multiplied & 0xFFFF_FFFF;
            }
        }
        (multiplied >> 32) as i32
    }

    fn next_long(&mut self) -> i64 {
        let s0 = self.lo;
        let mut s1 = self.hi;
        let result = s0.wrapping_add(s1).rotate_left(17).wrapping_add(s0);
        s1 ^= s0;
        self.lo = s0.rotate_left(49) ^ s1 ^ (s1 << 21);
        self.hi = s1.rotate_left(28);
        result
    }

    fn next_boolean(&mut self) -> bool {
        self.next_long() & 1 != 0
    }

    fn next_float(&mut self) -> f32 {
        self.next_bits(24) as f32 * FLOAT_UNIT
    }

    fn next_double(&mut self) -> f64 {
        self.next_bits(53) as f64 * DOUBLE_UNIT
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
pub struct XoroshiroPositionalRandomFactory {
    lo: i64,
    hi: i64,
}

impl PositionalRandomFactory for XoroshiroPositionalRandomFactory {
    type Random = XoroshiroRandom;

    fn at(&self, x: i32, y: i32, z: i32) -> XoroshiroRandom {
        XoroshiroRandom::from_parts(position_seed(x, y, z) ^ self.lo, self.hi)
    }

    fn from_hash_of(&self, name: &str) -> XoroshiroRandom {
        XoroshiroRandom::from_seed128(seed_from_hash_of(name).xor(self.lo, self.hi))
    }

    fn from_seed(&self, seed: i64) -> XoroshiroRandom {
        XoroshiroRandom::from_parts(seed ^ self.lo, seed ^ self.hi)
    }
}
