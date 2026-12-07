const HORIZONTAL_BITS: u32 = 26;
const VERTICAL_BITS: u32 = 64 - 2 * HORIZONTAL_BITS;
const HORIZONTAL_MASK: i64 = (1 << HORIZONTAL_BITS) - 1;
const VERTICAL_MASK: i64 = (1 << VERTICAL_BITS) - 1;
const MIX_MULTIPLIER: u64 = 0x9E37_79B9_7F4A_7C15;
const UNMIX_MULTIPLIER: u64 = 0xF1DE_83E1_9937_733D;

pub fn as_long(x: i32, y: i32, z: i32) -> i64 {
    (i64::from(x) & HORIZONTAL_MASK) << (VERTICAL_BITS + HORIZONTAL_BITS)
        | (i64::from(y) & VERTICAL_MASK)
        | (i64::from(z) & HORIZONTAL_MASK) << VERTICAL_BITS
}

pub fn mix(value: i64) -> i64 {
    let mut hash = (value as u64).wrapping_mul(MIX_MULTIPLIER);
    hash ^= hash >> 32;
    (hash ^ (hash >> 16)) as i64
}

pub fn unmix(value: i64) -> i64 {
    let shifted = value as u64 ^ (value as u64 >> 16);
    let unshifted = shifted ^ (shifted >> 32);
    let unhashed = unshifted ^ (unshifted >> 32);
    unhashed.wrapping_mul(UNMIX_MULTIPLIER) as i64
}

pub fn block_of_long(value: i64) -> [i32; 3] {
    let x = (value >> (VERTICAL_BITS + HORIZONTAL_BITS)) as i32;
    let y = (value << (64 - VERTICAL_BITS) >> (64 - VERTICAL_BITS)) as i32;
    let z = (value << HORIZONTAL_BITS >> (VERTICAL_BITS + HORIZONTAL_BITS)) as i32;
    [x, y, z]
}

pub fn floor(value: f64) -> i32 {
    calcite_java::mth::floor(value)
}

pub fn ceil(value: f64) -> i32 {
    calcite_java::mth::ceil_double(value)
}

pub fn block_of(position: [f64; 3]) -> [i32; 3] {
    position.map(floor)
}
