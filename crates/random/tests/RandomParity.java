import java.io.BufferedWriter;
import java.io.IOException;
import java.io.OutputStreamWriter;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.levelgen.LegacyRandomSource;
import net.minecraft.world.level.levelgen.PositionalRandomFactory;
import net.minecraft.world.level.levelgen.RandomSupport;
import net.minecraft.world.level.levelgen.XoroshiroRandomSource;

public class RandomParity {
    static final int[] BOUNDS = {1, 2, 3, 5, 7, 10, 16, 17, 100, 1000, 1 << 20, (1 << 30) + 1, 1 << 30, Integer.MAX_VALUE};
    static final int[][] POSITIONS = {{0, 0, 0}, {1, 2, 3}, {-1, -64, -1}, {30000000, 320, -30000000}, {Integer.MIN_VALUE, 0, Integer.MAX_VALUE}, {123, -45, 678}};
    static final String[] NAMES = {"minecraft:ore_iron", "", "a", "ünïcødé", "minecraft:some/long/path", "\u0000", "😀"};
    static final int GAUSSIANS = 1_000_000;
    static BufferedWriter out;

    static void line(String label, long value) throws IOException {
        out.write(label);
        out.write('=');
        out.write(Long.toString(value));
        out.newLine();
    }

    static void bits(String label, double value) throws IOException {
        line(label, Double.doubleToLongBits(value));
    }

    static void bits(String label, float value) throws IOException {
        line(label, Float.floatToIntBits(value));
    }

    static void script(String kind, long seed, RandomSource random) throws IOException {
        String prefix = kind + " " + seed + " ";
        for (int bound : BOUNDS) {
            line(prefix + "nextInt(" + bound + ")", random.nextInt(bound));
        }
        line(prefix + "nextInt", random.nextInt());
        line(prefix + "nextLong", random.nextLong());
        line(prefix + "nextBoolean", random.nextBoolean() ? 1 : 0);
        bits(prefix + "nextFloat", random.nextFloat());
        bits(prefix + "nextDouble", random.nextDouble());
        for (int i = 0; i < 5; i++) {
            bits("~" + prefix + "nextGaussian", random.nextGaussian());
        }
        bits(prefix + "triangle", random.triangle(0.5, 2.0));
        bits(prefix + "triangleFloat", random.triangle(1.5F, 0.25F));
        line(prefix + "between", random.nextIntBetweenInclusive(-5, 17));
        line(prefix + "range", random.nextInt(-100, 250));
        random.consumeCount(7);
        line(prefix + "afterConsume", random.nextInt());
        RandomSource fork = random.fork();
        line(prefix + "fork", fork.nextLong());
        bits("~" + prefix + "forkGaussian", fork.nextGaussian());
        PositionalRandomFactory positional = random.forkPositional();
        for (int[] position : POSITIONS) {
            line(prefix + "at", positional.at(position[0], position[1], position[2]).nextLong());
        }
        for (String name : NAMES) {
            line(prefix + "fromHashOf", positional.fromHashOf(name).nextLong());
        }
        line(prefix + "fromSeed", positional.fromSeed(1234567L).nextInt());
        random.nextGaussian();
        random.setSeed(seed ^ 25214903917L);
        bits("~" + prefix + "afterSetSeed", random.nextGaussian());
        line(prefix + "afterSetSeedLong", random.nextLong());
    }

    public static void main(String[] args) throws IOException {
        out = new BufferedWriter(new OutputStreamWriter(System.out), 1 << 16);
        for (int[] position : POSITIONS) {
            line("positionSeed", Mth.getSeed(position[0], position[1], position[2]));
        }
        long[] fixedSeeds = {0L, 1L, -1L, 42L, Long.MIN_VALUE, Long.MAX_VALUE, 25214903917L};
        for (long seed : fixedSeeds) {
            script("legacy", seed, new LegacyRandomSource(seed));
            script("xoroshiro", seed, new XoroshiroRandomSource(seed));
        }
        for (int i = 0; i < 64; i++) {
            long seed = RandomSupport.mixStafford13(i * RandomSupport.GOLDEN_RATIO_64);
            script("legacy", seed, new LegacyRandomSource(seed));
            script("xoroshiro", seed, new XoroshiroRandomSource(seed));
        }
        RandomSource legacy = new LegacyRandomSource(7L);
        RandomSource xoroshiro = new XoroshiroRandomSource(7L);
        for (int i = 0; i < GAUSSIANS; i++) {
            bits("~lg", legacy.nextGaussian());
            bits("~xg", xoroshiro.nextGaussian());
        }
        out.flush();
    }
}
