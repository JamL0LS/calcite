import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.mojang.serialization.JsonOps;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Optional;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.util.KeyframeTrackSampler;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.DifficultyInstance;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.level.MoonPhase;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.timeline.AttributeTrack;

public class DifficultyParity {
    static String bits(float value) {
        return Integer.toString(Float.floatToRawIntBits(value));
    }

    @SuppressWarnings({"unchecked", "rawtypes"})
    public static void main(String[] args) throws Exception {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        RandomSource random = RandomSource.create(Long.parseLong(args[0]));
        int count = Integer.parseInt(args[1]);
        JsonObject moon = JsonParser.parseReader(new InputStreamReader(
            DifficultyParity.class.getResourceAsStream("/data/minecraft/timeline/moon.json"), StandardCharsets.UTF_8)).getAsJsonObject();
        int period = moon.get("period_ticks").getAsInt();
        AttributeTrack track = AttributeTrack.createCodec(EnvironmentAttributes.MOON_PHASE)
            .parse(JsonOps.INSTANCE, moon.getAsJsonObject("tracks").get("minecraft:visual/moon_phase")).getOrThrow();
        KeyframeTrackSampler sampler = track.argumentTrack().bakeSampler(Optional.of(period), track.modifier().argumentKeyframeLerp(EnvironmentAttributes.MOON_PHASE));
        for (int index = 0; index < count; index++) {
            long ticks = switch (random.nextInt(3)) {
                case 0 -> random.nextInt(400000);
                case 1 -> random.nextInt(8) * 24000L + random.nextInt(3) - 1;
                default -> Math.abs(random.nextLong() % 100000000000L);
            };
            if (ticks < 0) {
                ticks = 0;
            }
            MoonPhase phase = (MoonPhase) sampler.sample(ticks);
            System.out.println("moon " + ticks + "=" + phase.index());
            Difficulty difficulty = Difficulty.byId(random.nextInt(4));
            long total = random.nextInt(3) == 0 ? random.nextInt(100000) : Math.abs(random.nextLong() % 4000000L);
            long local = random.nextInt(3) == 0 ? random.nextInt(1000) : Math.abs(random.nextLong() % 8000000L);
            float brightness = DimensionType.MOON_BRIGHTNESS_PER_PHASE[random.nextInt(8)];
            DifficultyInstance instance = new DifficultyInstance(difficulty, total, local, brightness);
            System.out.println("difficulty " + difficulty.getId() + " " + total + " " + local + " " + bits(brightness) + "="
                + bits(instance.getEffectiveDifficulty()) + " " + bits(instance.getSpecialMultiplier()));
        }
    }
}
