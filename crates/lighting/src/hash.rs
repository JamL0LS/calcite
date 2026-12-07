use std::collections::{HashMap, HashSet};
use std::hash::{BuildHasherDefault, Hasher};

const MULTIPLIER: u64 = 0x9E37_79B9_7F4A_7C15;

#[derive(Default)]
pub struct NodeHasher(u64);

impl Hasher for NodeHasher {
    fn finish(&self) -> u64 {
        self.0
    }

    fn write(&mut self, bytes: &[u8]) {
        for &byte in bytes {
            self.0 = (self.0 ^ u64::from(byte)).wrapping_mul(MULTIPLIER);
        }
    }

    fn write_i64(&mut self, value: i64) {
        let mixed = (value as u64 ^ self.0).wrapping_mul(MULTIPLIER);
        self.0 = mixed ^ mixed >> 32;
    }
}

pub type NodeMap<V> = HashMap<i64, V, BuildHasherDefault<NodeHasher>>;
pub type NodeHashSet = HashSet<i64, BuildHasherDefault<NodeHasher>>;
