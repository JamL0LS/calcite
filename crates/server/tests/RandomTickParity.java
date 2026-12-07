import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.BoneMealItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SculkSpreader;
import net.minecraft.world.level.block.entity.BeehiveBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.SculkCatalystBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.dimension.DimensionType;
import net.minecraft.world.level.gamerules.GameRule;
import net.minecraft.world.ticks.LevelChunkTicks;
import net.minecraft.world.ticks.SavedTick;

public class RandomTickParity extends TickShell {
    static BlockState state(String text) throws Exception {
        return BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK, text, false).blockState();
    }

    @SuppressWarnings("unchecked")
    static void finish(ShellLevel level, String name) throws Exception {
        label = name + " end";
        long hash = 0;
        for (int x = -RADIUS * 16; x < (RADIUS + 1) * 16; x++) {
            for (int z = -RADIUS * 16; z < (RADIUS + 1) * 16; z++) {
                for (int y = level.getMinY(); y <= level.getMaxY(); y++) {
                    hash = hash * 31 + Block.BLOCK_STATE_REGISTRY.getId(level.getBlockState(new BlockPos(x, y, z)));
                }
            }
        }
        out.println(label + " blocks=" + hash);
        for (int x = -RADIUS; x <= RADIUS; x++) {
            for (int z = -RADIUS; z <= RADIUS; z++) {
                LevelChunkTicks<Block> ticks = (LevelChunkTicks<Block>) chunk(level, x, z).getBlockTicks();
                for (SavedTick<Block> tick : ticks.pack(level.gameTime)) {
                    BlockPos pos = tick.pos();
                    out.println(label + " tick " + BuiltInRegistries.BLOCK.getKey(tick.type()) + " " + pos.getX() + "," + pos.getY() + "," + pos.getZ()
                        + "=" + tick.delay() + "," + tick.priority().getValue());
                }
                LevelChunkTicks<net.minecraft.world.level.material.Fluid> fluids = (LevelChunkTicks<net.minecraft.world.level.material.Fluid>) chunk(level, x, z).getFluidTicks();
                for (SavedTick<net.minecraft.world.level.material.Fluid> tick : fluids.pack(level.gameTime)) {
                    BlockPos pos = tick.pos();
                    out.println(label + " tick " + BuiltInRegistries.FLUID.getKey(tick.type()) + " " + pos.getX() + "," + pos.getY() + "," + pos.getZ()
                        + "=" + tick.delay() + "," + tick.priority().getValue());
                }
            }
        }
        List<BeehiveBlockEntity> hives = new ArrayList<>();
        for (int x = -RADIUS; x <= RADIUS; x++) {
            for (int z = -RADIUS; z <= RADIUS; z++) {
                for (BlockEntity entity : chunk(level, x, z).getBlockEntities().values()) {
                    if (entity instanceof BeehiveBlockEntity hive) {
                        hives.add(hive);
                    }
                }
            }
        }
        hives.sort(Comparator.comparing(BlockEntity::getBlockPos));
        Method bees = BeehiveBlockEntity.class.getDeclaredMethod("getBees");
        bees.setAccessible(true);
        for (BeehiveBlockEntity hive : hives) {
            BlockPos pos = hive.getBlockPos();
            List<String> occupants = new ArrayList<>();
            for (Object bee : (List<?>) bees.invoke(hive)) {
                BeehiveBlockEntity.Occupant occupant = (BeehiveBlockEntity.Occupant) bee;
                occupants.add(occupant.ticksInHive() + "/" + occupant.minTicksInHive());
            }
            out.println(label + " bees " + pos.getX() + "," + pos.getY() + "," + pos.getZ() + "=" + String.join(" ", occupants));
        }
        List<net.minecraft.world.level.block.entity.ChestBlockEntity> chests = new ArrayList<>();
        for (int x = -RADIUS; x <= RADIUS; x++) {
            for (int z = -RADIUS; z <= RADIUS; z++) {
                for (BlockEntity entity : chunk(level, x, z).getBlockEntities().values()) {
                    if (entity instanceof net.minecraft.world.level.block.entity.ChestBlockEntity chest && !chest.isEmpty()) {
                        chests.add(chest);
                    }
                }
            }
        }
        chests.sort(Comparator.comparing(BlockEntity::getBlockPos));
        for (net.minecraft.world.level.block.entity.ChestBlockEntity chest : chests) {
            BlockPos pos = chest.getBlockPos();
            List<String> items = new ArrayList<>();
            for (int slot = 0; slot < chest.getContainerSize(); slot++) {
                ItemStack stack = chest.getItem(slot);
                if (!stack.isEmpty()) {
                    items.add(slot + ":" + BuiltInRegistries.ITEM.getKey(stack.getItem()) + "*" + stack.getCount());
                }
            }
            out.println(label + " chest " + pos.getX() + "," + pos.getY() + "," + pos.getZ() + "=" + String.join(" ", items));
        }
        out.println(label + " random=" + level.getRandom().nextLong() + "," + get(level, Level.class, "randValue"));
    }

    static void upgrade(ShellLevel level, String[] words, int[] numbers) throws Exception {
        net.minecraft.world.level.chunk.LevelChunk chunk = chunk(level, numbers[1], numbers[2]);
        net.minecraft.nbt.CompoundTag tag = new net.minecraft.nbt.CompoundTag();
        net.minecraft.nbt.CompoundTag indices = new net.minecraft.nbt.CompoundTag();
        net.minecraft.nbt.ListTag blockTicks = new net.minecraft.nbt.ListTag();
        net.minecraft.nbt.ListTag fluidTicks = new net.minecraft.nbt.ListTag();
        tag.putInt("Sides", numbers[3]);
        for (int i = 4; i < words.length; i++) {
            int equals = words[i].indexOf('=');
            if (equals >= 0) {
                String[] parts = words[i].substring(equals + 1).split("@");
                String[] values = parts[1].split(",");
                net.minecraft.nbt.CompoundTag tick = new net.minecraft.nbt.CompoundTag();
                tick.putString("i", parts[0]);
                String[] keys = {"x", "y", "z", "t", "p"};
                for (int k = 0; k < keys.length; k++) {
                    tick.putInt(keys[k], Integer.parseInt(values[k]));
                }
                (words[i].startsWith("block") ? blockTicks : fluidTicks).add(tick);
            } else {
                String[] parts = words[i].split(":");
                indices.putIntArray(parts[0], java.util.Arrays.stream(parts[1].split(",")).mapToInt(Integer::parseInt).toArray());
            }
        }
        tag.put("Indices", indices);
        tag.put("neighbor_block_ticks", blockTicks);
        tag.put("neighbor_fluid_ticks", fluidTicks);
        net.minecraft.world.level.chunk.UpgradeData data = new net.minecraft.world.level.chunk.UpgradeData(tag, level);
        set(chunk, net.minecraft.world.level.chunk.ChunkAccess.class, "upgradeData", data);
        data.upgrade(chunk);
    }

    static SculkCatalystBlockEntity catalyst(ShellLevel level, int[] numbers) throws Exception {
        BlockPos pos = new BlockPos(numbers[1], numbers[2], numbers[3]);
        return (SculkCatalystBlockEntity) chunk(level, pos.getX() >> 4, pos.getZ() >> 4).getBlockEntity(pos);
    }

    static void cursors(SculkCatalystBlockEntity catalyst) throws Exception {
        Field delay = SculkSpreader.ChargeCursor.class.getDeclaredField("updateDelay");
        delay.setAccessible(true);
        for (SculkSpreader.ChargeCursor cursor : catalyst.getListener().getSculkSpreader().getCursors()) {
            BlockPos pos = cursor.getPos();
            String faces = cursor.getFacingData() == null ? "none" : String.valueOf(net.minecraft.world.level.block.MultifaceBlock.pack(cursor.getFacingData()));
            out.println(label + " cursor " + pos.getX() + "," + pos.getY() + "," + pos.getZ() + " charge=" + cursor.getCharge() + " decay="
                + cursor.getDecayDelay() + " delay=" + delay.getInt(cursor) + " faces=" + faces);
        }
    }

    static void sky(String dimensionName, long ticks, float rain, float thunder) {
        DimensionType type = dimension(dimensionName);
        net.minecraft.world.attribute.EnvironmentAttributeSystem.Builder builder = net.minecraft.world.attribute.EnvironmentAttributeSystem.builder();
        builder.addConstantLayer(type.attributes());
        net.minecraft.world.clock.ClockInstance clock = new net.minecraft.world.clock.ClockInstance() {
            public long totalTicks() {
                return ticks;
            }

            public float partialTick() {
                return 0.0F;
            }

            public float rate() {
                return 1.0F;
            }

            public boolean isPaused() {
                return false;
            }
        };
        for (Holder<net.minecraft.world.timeline.Timeline> timeline : type.timelines()) {
            builder.addTimelineLayer(timeline, definition -> clock);
        }
        if (type.hasSkyLight() && !type.hasCeiling() && !dimensionName.equals("the_end")) {
            net.minecraft.world.attribute.WeatherAttributes.addBuiltinLayers(builder, new net.minecraft.world.attribute.WeatherAttributes.WeatherAccess() {
                public float rainLevel() {
                    return rain;
                }

                public float thunderLevel() {
                    return thunder * rain;
                }
            });
        }
        net.minecraft.world.attribute.EnvironmentAttributeSystem system = builder.build();
        float light = system.getDimensionValue(net.minecraft.world.attribute.EnvironmentAttributes.SKY_LIGHT_LEVEL);
        float sun = system.getDimensionValue(net.minecraft.world.attribute.EnvironmentAttributes.SUN_ANGLE);
        out.println("sky " + dimensionName + " " + ticks + " " + rain + " " + thunder + "=" + (int)(15.0F - light) + " sun=" + Float.floatToRawIntBits(sun));
    }

    static net.minecraft.world.attribute.EnvironmentAttributeSystem system(ShellLevel level, long ticks, boolean weather, float rain, float thunder) throws Exception {
        net.minecraft.world.attribute.EnvironmentAttributeSystem.Builder builder = net.minecraft.world.attribute.EnvironmentAttributeSystem.builder();
        Method layers = net.minecraft.world.attribute.EnvironmentAttributeSystem.class.getDeclaredMethod(
            "addStaticLayers", net.minecraft.world.attribute.EnvironmentAttributeSystem.Builder.class, net.minecraft.world.level.LevelAccessor.class
        );
        layers.setAccessible(true);
        layers.invoke(null, builder, level);
        net.minecraft.world.clock.ClockInstance clock = new net.minecraft.world.clock.ClockInstance() {
            public long totalTicks() {
                return ticks;
            }

            public float partialTick() {
                return 0.0F;
            }

            public float rate() {
                return 1.0F;
            }

            public boolean isPaused() {
                return false;
            }
        };
        for (Holder<net.minecraft.world.timeline.Timeline> timeline : level.type.timelines()) {
            builder.addTimelineLayer(timeline, definition -> clock);
        }
        if (weather && level.type.hasSkyLight() && !level.type.hasCeiling() && level.type != dimension("the_end")) {
            net.minecraft.world.attribute.WeatherAttributes.addBuiltinLayers(builder, new net.minecraft.world.attribute.WeatherAttributes.WeatherAccess() {
                public float rainLevel() {
                    return rain;
                }

                public float thunderLevel() {
                    return thunder * rain;
                }
            });
        }
        return builder.build();
    }

    static String bits(float value) {
        return String.valueOf(Float.floatToRawIntBits(value));
    }

    @SuppressWarnings("unchecked")
    static <T> String show(net.minecraft.world.attribute.EnvironmentAttribute<T> attribute, Object value) {
        if (value instanceof Float number) {
            return bits(number);
        }
        if (value instanceof org.joml.Vector4fc vector) {
            return bits(vector.x()) + "," + bits(vector.y()) + "," + bits(vector.z()) + "," + bits(vector.w());
        }
        if (value instanceof org.joml.Vector3fc vector) {
            return bits(vector.x()) + "," + bits(vector.y()) + "," + bits(vector.z());
        }
        return attribute.valueCodec().encodeStart(lookup.createSerializationContext(net.minecraft.nbt.NbtOps.INSTANCE), (T) value).getOrThrow().toString();
    }

    static void attributes(ShellLevel level, long ticks, float rain, float thunder, BlockPos pos) throws Exception {
        net.minecraft.world.attribute.EnvironmentAttributeSystem system = system(level, ticks, true, rain, thunder);
        for (net.minecraft.world.attribute.EnvironmentAttribute<?> attribute : BuiltInRegistries.ENVIRONMENT_ATTRIBUTE) {
            Object value = attribute.isPositional()
                ? system.getValue(attribute, net.minecraft.world.phys.Vec3.atCenterOf(pos))
                : system.getDimensionValue(attribute);
            out.println(label + " attribute " + ticks + " " + rain + " " + thunder + " " + BuiltInRegistries.ENVIRONMENT_ATTRIBUTE.getKey(attribute) + "=" + show(attribute, value));
        }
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
                    level = level(words[2], words[3], numbers[4]);
                    set(level, net.minecraft.server.level.ServerLevel.class, "players", new ArrayList<>());
                    recordSounds = false;
                    level.chunks.generator = (net.minecraft.world.level.levelgen.FlatLevelSource) unsafe.allocateInstance(net.minecraft.world.level.levelgen.FlatLevelSource.class);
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
                case "seed" -> {
                    level.getRandom().setSeed(Long.parseLong(words[1]));
                    set(level, Level.class, "randValue", numbers[2]);
                }
                case "rain" -> {
                    float rain = Float.parseFloat(words[1]);
                    set(level, Level.class, "rainLevel", rain);
                    set(level, Level.class, "oRainLevel", rain);
                }
                case "rule" -> {
                    GameRule<Integer> rule = (GameRule<Integer>) BuiltInRegistries.GAME_RULE.getValue(Identifier.withDefaultNamespace(words[1]));
                    level.rules.set(rule, numbers[2], null);
                }
                case "tick" -> {
                    for (int i = 0; i < numbers[1]; i++) {
                        level.gameTime++;
                        label = name + " t" + level.gameTime;
                        ShellLevel current = level;
                        level.blocks.tick(level.gameTime, 65536, (pos, type) -> tickBlock(current, pos, type));
                        for (int x = -TICKING; x <= TICKING; x++) {
                            for (int z = -TICKING; z <= TICKING; z++) {
                                level.tickChunk(chunk(level, x, z), numbers[2]);
                            }
                        }
                        level.chunks.light.engine.runLightUpdates();
                        flush();
                    }
                }
                case "random" -> {
                    label = name + " random";
                    BlockPos pos = new BlockPos(numbers[1], numbers[2], numbers[3]);
                    int count = words.length > 4 ? numbers[4] : 1;
                    for (int i = 0; i < count; i++) {
                        level.getBlockState(pos).randomTick(level, pos, level.getRandom());
                        level.chunks.light.engine.runLightUpdates();
                        flush();
                    }
                }
                case "upgrade" -> {
                    label = name + " upgrade";
                    upgrade(level, words, numbers);
                    level.chunks.light.engine.runLightUpdates();
                    flush();
                }
                case "item" -> ((net.minecraft.world.level.block.entity.ChestBlockEntity) level.getBlockEntity(new BlockPos(numbers[1], numbers[2], numbers[3])))
                    .setItem(numbers[4], new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(words[5])), numbers[6]));
                case "place" -> {
                    label = name + " place";
                    level.setBlock(new BlockPos(numbers[1], numbers[2], numbers[3]), state(words[4]), 3);
                    level.chunks.light.engine.runLightUpdates();
                    flush();
                }
                case "bonemeal" -> {
                    label = name + " bonemeal";
                    boolean grew = BoneMealItem.growCrop(new ItemStack(Items.BONE_MEAL), level, new BlockPos(numbers[1], numbers[2], numbers[3]));
                    level.chunks.light.engine.runLightUpdates();
                    flush();
                    out.println(label + " grew " + grew);
                }
                case "water" -> {
                    label = name + " water";
                    Direction face = words.length > 4 ? Direction.byName(words[4]) : null;
                    boolean grew = BoneMealItem.growWaterPlant(new ItemStack(Items.BONE_MEAL), level, new BlockPos(numbers[1], numbers[2], numbers[3]), face);
                    level.chunks.light.engine.runLightUpdates();
                    flush();
                    out.println(label + " grew " + grew);
                }
                case "precipitation" -> {
                    label = name + " precipitation";
                    level.tickPrecipitation(new BlockPos(numbers[1], 0, numbers[2]));
                    level.chunks.light.engine.runLightUpdates();
                    flush();
                }
                case "sounds" -> recordSounds = true;
                case "charge" -> catalyst(level, numbers).getListener().getSculkSpreader()
                    .addCursors(new BlockPos(numbers[4], numbers[5], numbers[6]), numbers[7]);
                case "catalyst" -> {
                    label = name + " catalyst";
                    BlockPos pos = new BlockPos(numbers[1], numbers[2], numbers[3]);
                    for (int i = 0; i < numbers[4]; i++) {
                        SculkCatalystBlockEntity.serverTick(level, pos, level.getBlockState(pos), catalyst(level, numbers));
                        level.chunks.light.engine.runLightUpdates();
                        flush();
                        cursors(catalyst(level, numbers));
                    }
                }
                case "darken" -> set(level, Level.class, "skyDarken", numbers[1]);
                case "difficulty" -> difficulty = net.minecraft.world.Difficulty.values()[numbers[1]];
                case "biome_attributes" -> {
                    net.minecraft.world.attribute.EnvironmentAttributeSystem.Builder builder = net.minecraft.world.attribute.EnvironmentAttributeSystem.builder();
                    Method layers = net.minecraft.world.attribute.EnvironmentAttributeSystem.class.getDeclaredMethod(
                        "addStaticLayers", net.minecraft.world.attribute.EnvironmentAttributeSystem.Builder.class, net.minecraft.world.level.LevelAccessor.class
                    );
                    layers.setAccessible(true);
                    layers.invoke(null, builder, level);
                    level.attributes = builder.build();
                }
                case "attributes" -> {
                    label = name + " attributes";
                    attributes(level, Long.parseLong(words[1]), Float.parseFloat(words[2]), Float.parseFloat(words[3]), new BlockPos(numbers[4], numbers[5], numbers[6]));
                }
                case "timeline_attributes" -> level.attributes = system(level, Long.parseLong(words[1]), false, 0.0F, 0.0F);
                case "sky" -> sky(words[1], Long.parseLong(words[2]), Float.parseFloat(words[3]), Float.parseFloat(words[4]));
                case "end" -> finish(level, name);
                default -> throw new IllegalArgumentException("unknown random tick script command " + words[0]);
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
