import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.List;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.damagesource.DamageSources;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.item.PrimedTnt;
import net.minecraft.world.level.Explosion;
import net.minecraft.world.level.ExplosionDamageCalculator;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.ServerExplosion;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRule;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

public class ExplosionParity extends TickShell {
    static BlockState state(String text) throws Exception {
        return BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK, text, false).blockState();
    }

    static Vec3 vector(String[] words, int first) {
        return new Vec3(Double.parseDouble(words[first]), Double.parseDouble(words[first + 1]), Double.parseDouble(words[first + 2]));
    }

    static ServerExplosion explosion(ShellLevel level, String[] words) {
        float radius = Float.parseFloat(words[4]);
        boolean fire = words[5].equals("fire");
        Explosion.BlockInteraction interaction = switch (words[6]) {
            case "keep" -> Explosion.BlockInteraction.KEEP;
            case "destroy" -> Explosion.BlockInteraction.DESTROY;
            case "decay" -> Explosion.BlockInteraction.DESTROY_WITH_DECAY;
            default -> throw new IllegalArgumentException("unknown block interaction " + words[6]);
        };
        ExplosionDamageCalculator calculator = words[7].equals("portal") ? PrimedTnt.USED_PORTAL_DAMAGE_CALCULATOR : null;
        return new ServerExplosion(level, null, null, calculator, vector(words, 1), radius, fire, interaction);
    }

    @SuppressWarnings("unchecked")
    static void script(BufferedReader input) throws Exception {
        ShellLevel level = null;
        String name = "";
        String line;
        while ((line = input.readLine()) != null) {
            int comment = line.indexOf('#');
            String text = (comment >= 0 ? line.substring(0, comment) : line).trim();
            if (text.isEmpty()) {
                continue;
            }
            String[] words = text.split("\\s+");
            int[] numbers = new int[words.length];
            for (int i = 1; i < words.length; i++) {
                try {
                    numbers[i] = Integer.parseInt(words[i]);
                } catch (NumberFormatException notNumber) {
                    numbers[i] = 0;
                }
            }
            switch (words[0]) {
                case "scenario" -> {
                    name = words[1];
                    label = name + " setup";
                    level = level(words[2], "minecraft:plains", 63);
                    set(level, Level.class, "damageSources", new DamageSources(level.registryAccess()));
                }
                case "fill" -> {
                    BlockState state = state(words[7]);
                    for (int y = numbers[2]; y <= numbers[5]; y++) {
                        for (int z = numbers[3]; z <= numbers[6]; z++) {
                            for (int x = numbers[1]; x <= numbers[4]; x++) {
                                rawSet(level, x, y, z, state);
                            }
                        }
                    }
                }
                case "set" -> rawSet(level, numbers[1], numbers[2], numbers[3], state(words[4]));
                case "start" -> start(level);
                case "seed" -> level.getRandom().setSeed(Long.parseLong(words[1]));
                case "rule" -> {
                    GameRule<Boolean> rule = (GameRule<Boolean>) BuiltInRegistries.GAME_RULE.getValue(Identifier.withDefaultNamespace(words[1]));
                    level.rules.set(rule, Boolean.parseBoolean(words[2]), null);
                }
                case "rays" -> {
                    label = name + " rays";
                    Method calculate = ServerExplosion.class.getDeclaredMethod("calculateExplodedPositions");
                    calculate.setAccessible(true);
                    List<BlockPos> positions = (List<BlockPos>) calculate.invoke(explosion(level, words));
                    StringBuilder listed = new StringBuilder();
                    for (BlockPos pos : positions) {
                        listed.append(' ').append(pos.getX()).append(',').append(pos.getY()).append(',').append(pos.getZ());
                    }
                    out.println(label + " " + positions.size() + listed);
                    out.println(label + " random=" + level.getRandom().nextLong());
                }
                case "explode" -> {
                    label = name + " explode";
                    int count = explosion(level, words).explode();
                    level.chunks.light.engine.runLightUpdates();
                    flush();
                    out.println(label + " count=" + count + " random=" + level.getRandom().nextLong());
                }
                case "seen" -> {
                    Vec3 min = vector(words, 4);
                    Vec3 max = vector(words, 7);
                    PrimedTnt probe = new PrimedTnt(EntityTypes.TNT, level);
                    probe.setBoundingBox(new AABB(min, max));
                    out.println(name + " seen " + Float.floatToRawIntBits(ServerExplosion.getSeenPercent(vector(words, 1), probe)));
                }
                case "end" -> {
                    long hash = 0;
                    for (int x = -RADIUS * 16; x < (RADIUS + 1) * 16; x++) {
                        for (int z = -RADIUS * 16; z < (RADIUS + 1) * 16; z++) {
                            for (int y = level.getMinY(); y <= level.getMaxY(); y++) {
                                hash = hash * 31 + Block.BLOCK_STATE_REGISTRY.getId(level.getBlockState(new BlockPos(x, y, z)));
                            }
                        }
                    }
                    out.println(name + " end blocks=" + hash);
                }
                default -> throw new IllegalArgumentException("unknown explosion script command " + words[0]);
            }
        }
    }

    public static void main(String[] args) throws Exception {
        setUp();
        try {
            script(new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8)));
        } catch (Throwable error) {
            for (Throwable cause = error; cause != null; cause = cause.getCause()) {
                out.println("failure " + cause);
                for (StackTraceElement element : cause.getStackTrace()) {
                    out.println("failure   at " + element);
                }
            }
            throw error;
        }
    }
}
