use md5::{Digest, Md5};

pub const GOLDEN_RATIO_64: i64 = -7_046_029_254_386_353_131;
pub const SILVER_RATIO_64: i64 = 7_640_891_576_956_012_809;

#[derive(Clone, Copy, Debug, PartialEq, Eq)]
pub struct Seed128 {
    pub lo: i64,
    pub hi: i64,
}

impl Seed128 {
    pub fn xor(self, lo: i64, hi: i64) -> Seed128 {
        Seed128 {
            lo: self.lo ^ lo,
            hi: self.hi ^ hi,
        }
    }

    pub fn mixed(self) -> Seed128 {
        Seed128 {
            lo: mix_stafford13(self.lo),
            hi: mix_stafford13(self.hi),
        }
    }
}

pub fn mix_stafford13(z: i64) -> i64 {
    let z = z as u64;
    let z = (z ^ (z >> 30)).wrapping_mul(0xBF58_476D_1CE4_E5B9);
    let z = (z ^ (z >> 27)).wrapping_mul(0x94D0_49BB_1331_11EB);
    (z ^ (z >> 31)) as i64
}

pub fn upgrade_seed_to_128bit(legacy_seed: i64) -> Seed128 {
    upgrade_seed_to_128bit_unmixed(legacy_seed).mixed()
}

pub fn upgrade_seed_to_128bit_unmixed(legacy_seed: i64) -> Seed128 {
    let lo = legacy_seed ^ SILVER_RATIO_64;
    let hi = lo.wrapping_add(GOLDEN_RATIO_64);
    Seed128 { lo, hi }
}

pub fn seed_from_hash_of(input: &str) -> Seed128 {
    let hash = Md5::digest(input.as_bytes());
    let (lo, hi) = hash.split_at(8);
    Seed128 {
        lo: i64::from_be_bytes(lo.try_into().expect("md5 is 16 bytes")),
        hi: i64::from_be_bytes(hi.try_into().expect("md5 is 16 bytes")),
    }
}

pub fn position_seed(x: i32, y: i32, z: i32) -> i64 {
    let seed = i64::from(x.wrapping_mul(3_129_871))
        ^ i64::from(z).wrapping_mul(116_129_781)
        ^ i64::from(y);
    let seed = seed
        .wrapping_mul(seed)
        .wrapping_mul(42_317_861)
        .wrapping_add(seed.wrapping_mul(11));
    seed >> 16
}
