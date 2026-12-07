use calcite_parity::{compare_lines, double_bits, float_bits, run_java};
use calcite_random::{
    GOLDEN_RATIO_64, LegacyRandom, PositionalRandomFactory, RandomSource, XoroshiroRandom,
    mix_stafford13, position_seed,
};

const BOUNDS: [i32; 14] = [
    1,
    2,
    3,
    5,
    7,
    10,
    16,
    17,
    100,
    1000,
    1 << 20,
    (1 << 30) + 1,
    1 << 30,
    i32::MAX,
];
const POSITIONS: [[i32; 3]; 6] = [
    [0, 0, 0],
    [1, 2, 3],
    [-1, -64, -1],
    [30_000_000, 320, -30_000_000],
    [i32::MIN, 0, i32::MAX],
    [123, -45, 678],
];
const NAMES: [&str; 7] = [
    "minecraft:ore_iron",
    "",
    "a",
    "ünïcødé",
    "minecraft:some/long/path",
    "\0",
    "😀",
];
const GAUSSIANS: usize = 1_000_000;

#[derive(Default)]
struct Output(Vec<String>);

impl Output {
    fn line(&mut self, label: &str, value: i64) {
        self.0.push(format!("{label}={value}"));
    }

    fn double(&mut self, label: &str, value: f64) {
        self.line(label, double_bits(value));
    }

    fn float(&mut self, label: &str, value: f32) {
        self.line(label, float_bits(value));
    }
}

fn script<R: RandomSource>(out: &mut Output, kind: &str, seed: i64, mut random: R) {
    let prefix = format!("{kind} {seed} ");
    for bound in BOUNDS {
        out.line(
            &format!("{prefix}nextInt({bound})"),
            i64::from(random.next_int_bounded(bound)),
        );
    }
    out.line(&format!("{prefix}nextInt"), i64::from(random.next_int()));
    out.line(&format!("{prefix}nextLong"), random.next_long());
    out.line(
        &format!("{prefix}nextBoolean"),
        i64::from(random.next_boolean()),
    );
    out.float(&format!("{prefix}nextFloat"), random.next_float());
    out.double(&format!("{prefix}nextDouble"), random.next_double());
    for _ in 0..5 {
        out.double(&format!("~{prefix}nextGaussian"), random.next_gaussian());
    }
    out.double(&format!("{prefix}triangle"), random.triangle(0.5, 2.0));
    out.float(
        &format!("{prefix}triangleFloat"),
        random.triangle_f32(1.5, 0.25),
    );
    out.line(
        &format!("{prefix}between"),
        i64::from(random.next_int_between_inclusive(-5, 17)),
    );
    out.line(
        &format!("{prefix}range"),
        i64::from(random.next_int_in_range(-100, 250)),
    );
    random.consume_count(7);
    out.line(
        &format!("{prefix}afterConsume"),
        i64::from(random.next_int()),
    );
    let mut fork = random.fork();
    out.line(&format!("{prefix}fork"), fork.next_long());
    out.double(&format!("~{prefix}forkGaussian"), fork.next_gaussian());
    let positional = random.fork_positional();
    for [x, y, z] in POSITIONS {
        out.line(&format!("{prefix}at"), positional.at(x, y, z).next_long());
    }
    for name in NAMES {
        out.line(
            &format!("{prefix}fromHashOf"),
            positional.from_hash_of(name).next_long(),
        );
    }
    out.line(
        &format!("{prefix}fromSeed"),
        i64::from(positional.from_seed(1_234_567).next_int()),
    );
    random.next_gaussian();
    random.set_seed(seed ^ 25_214_903_917);
    out.double(&format!("~{prefix}afterSetSeed"), random.next_gaussian());
    out.line(&format!("{prefix}afterSetSeedLong"), random.next_long());
}

#[test]
fn random_sources_match_vanilla() {
    let mut out = Output::default();
    for [x, y, z] in POSITIONS {
        out.line("positionSeed", position_seed(x, y, z));
    }
    let fixed_seeds = [0, 1, -1, 42, i64::MIN, i64::MAX, 25_214_903_917];
    let mixed_seeds = (0..64).map(|i: i64| mix_stafford13(i.wrapping_mul(GOLDEN_RATIO_64)));
    for seed in fixed_seeds.into_iter().chain(mixed_seeds) {
        script(&mut out, "legacy", seed, LegacyRandom::new(seed));
        script(&mut out, "xoroshiro", seed, XoroshiroRandom::new(seed));
    }
    let mut legacy = LegacyRandom::new(7);
    let mut xoroshiro = XoroshiroRandom::new(7);
    for _ in 0..GAUSSIANS {
        out.double("~lg", legacy.next_gaussian());
        out.double("~xg", xoroshiro.next_gaussian());
    }
    let vanilla = run_java(
        env!("CARGO_MANIFEST_DIR"),
        "tests/RandomParity.java",
        &[],
        &[],
    );
    let comparison = compare_lines(&vanilla, &out.0);
    println!(
        "gaussian: {} of {} results differ from HotSpot in the last bits",
        comparison.inexact, comparison.approximate
    );
    assert!(
        comparison.inexact * 10_000 <= comparison.approximate,
        "too many gaussians differ from HotSpot"
    );
}
