import java.io.PrintStream;
import java.lang.reflect.Field;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.dedicated.DedicatedServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.util.debug.LevelDebugSynchronizers;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.behavior.Behavior;
import net.minecraft.world.entity.ai.behavior.BehaviorControl;
import net.minecraft.world.entity.ai.behavior.InsideBrownianWalk;
import net.minecraft.world.entity.ai.behavior.InteractWithDoor;
import net.minecraft.world.entity.ai.behavior.JumpOnBed;
import net.minecraft.world.entity.ai.behavior.PositionTracker;
import net.minecraft.world.entity.ai.behavior.SetClosestHomeAsWalkTarget;
import net.minecraft.world.entity.ai.behavior.SleepInBed;
import net.minecraft.world.entity.ai.behavior.WakeUp;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import net.minecraft.world.entity.animal.pig.Pig;
import net.minecraft.world.entity.schedule.Activity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;

public class VillagerRestParity {
    static final int SPAN = 3;
    static final int FIELD = 8;
    static final int NEIGHBOURS = 2;
    static final int PIG = 40;

    public static void main(String[] args) {
        PrintStream out = System.out;
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        VillageShell.bindTags();
        Townie.bootstrap();
        VillageShell.bind(Blocks.BED.red().builtInRegistryHolder(), Set.of(BlockTags.BEDS, BlockTags.VILLAGERS_CAN_SLEEP_ON_BED, BlockTags.VILLAGER_BABIES_CAN_JUMP_ON_BED));
        VillageShell.bind(Blocks.OAK_DOOR.builtInRegistryHolder(), Set.of(BlockTags.DOORS, BlockTags.WOODEN_DOORS, BlockTags.MOB_INTERACTABLE_DOORS));
        Holder<PoiType> home = VillageShell.kind(0);
        out.println("kind 0 " + home.hashCode() + " " + home.value().maxTickets() + " " + home.value().validRange());
        int ticks = Integer.parseInt(args[0]);
        try {
            for (int index = 1; index < args.length; index++) {
                run(out, Long.parseLong(args[index]), ticks);
            }
        } catch (Throwable error) {
            for (Throwable cause = error; cause != null; cause = cause.getCause()) {
                out.println("failure " + cause);
                for (StackTraceElement element : cause.getStackTrace()) {
                    out.println("failure   " + element);
                }
            }
            System.exit(1);
        }
    }

    static int around(RandomSource script, int spread) {
        return script.nextInt(spread * 2 + 1) - spread;
    }

    static void seedShuffle(long seed) throws ReflectiveOperationException {
        Field field = Collections.class.getDeclaredField("r");
        MobShell.UNSAFE.putObject(MobShell.UNSAFE.staticFieldBase(field), MobShell.UNSAFE.staticFieldOffset(field), new java.util.Random(seed));
    }

    static MobShell.Shell level(long seed) {
        MobShell.Shell level = MobShell.level(true);
        MobShell.set(level, Level.class, "random", RandomSource.create(seed + 2));
        MobShell.set(level, Level.class, "dimension", Level.OVERWORLD);
        MobShell.set(level, Level.class, "registryAccess", RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY));
        level.pois = VillageShell.Pois.create();
        level.keepsBlocks = true;
        level.standsOnStone = true;
        DedicatedServer server = MobShell.allocate(DedicatedServer.class);
        Map<ResourceKey<Level>, ServerLevel> levels = new HashMap<>();
        levels.put(Level.OVERWORLD, level);
        MobShell.set(server, MinecraftServer.class, "levels", levels);
        MobShell.set(level, ServerLevel.class, "server", server);
        LevelDebugSynchronizers debug = MobShell.allocate(LevelDebugSynchronizers.class);
        MobShell.set(debug, LevelDebugSynchronizers.class, "sleeping", true);
        MobShell.set(level, ServerLevel.class, "debugSynchronizers", debug);
        for (int x = -FIELD; x <= FIELD; x++) {
            for (int z = -FIELD; z <= FIELD; z++) {
                for (int y = 0; y <= 2; y++) {
                    level.placed.put(BlockPos.asLong(x, y, z), Blocks.AIR.defaultBlockState());
                }
            }
        }
        return level;
    }

    static BlockState block(RandomSource script) {
        return switch (script.nextInt(6)) {
            case 0 -> Blocks.AIR.defaultBlockState();
            case 1 -> Blocks.STONE.defaultBlockState();
            case 2, 3 -> Blocks.OAK_DOOR.defaultBlockState().setValue(DoorBlock.OPEN, script.nextBoolean());
            default -> Blocks.BED.red().defaultBlockState().setValue(BedBlock.OCCUPIED, script.nextInt(3) == 0);
        };
    }

    static BlockPos near(RandomSource script, Entity body, int spread) {
        BlockPos at = body.blockPosition();
        return new BlockPos(at.getX() + around(script, spread), script.nextInt(2), at.getZ() + around(script, spread));
    }

    static Path path(RandomSource script, Entity body) {
        int count = 2 + script.nextInt(3);
        List<Node> nodes = new ArrayList<>();
        for (int index = 0; index < count; index++) {
            BlockPos pos = near(script, body, 2);
            nodes.add(new Node(pos.getX(), 0, pos.getZ()));
        }
        Path path = new Path(nodes, nodes.get(count - 1).asBlockPos(), true);
        path.setNextNodeIndex(script.nextInt(count + 1));
        return path;
    }

    static void change(RandomSource script, MobShell.Shell level, Townie body, List<Townie> neighbours, Pig pig) {
        Brain<?> brain = body.getBrain();
        switch (script.nextInt(18)) {
            case 0, 1 -> {
                double y = script.nextInt(3) == 0 ? 0.6875 : 0.0;
                MobShell.place(body, around(script, SPAN) + 0.5 + around(script, 1) * 0.25, y, around(script, SPAN) + 0.5 + around(script, 1) * 0.25, 0.6F, 1.95F);
            }
            case 2, 3 -> level.placed.put(new BlockPos(around(script, SPAN), script.nextInt(2), around(script, SPAN)).asLong(), block(script));
            case 4 -> {
                if (script.nextInt(4) == 0) {
                    brain.eraseMemory(MemoryModuleType.HOME);
                } else {
                    BlockPos pos = near(script, body, 1);
                    brain.setMemory(MemoryModuleType.HOME, GlobalPos.of(script.nextInt(8) == 0 ? Level.NETHER : Level.OVERWORLD, new BlockPos(pos.getX(), 0, pos.getZ())));
                }
            }
            case 5 -> {
                brain.setDefaultActivity(script.nextBoolean() ? Activity.REST : Activity.IDLE);
                brain.useDefaultActivity();
            }
            case 6 -> {
                body.baby = script.nextBoolean();
                body.passenger = script.nextInt(6) == 0;
            }
            case 7 -> {
                if (!level.pois.records.isEmpty() && script.nextInt(3) == 0) {
                    level.pois.records.remove(script.nextInt(level.pois.records.size()));
                } else {
                    level.pois.add(new BlockPos(around(script, FIELD), 0, around(script, FIELD)), 0, script.nextInt(3) == 0);
                }
            }
            case 8, 9 -> {
                if (script.nextInt(4) == 0) {
                    brain.eraseMemory(MemoryModuleType.PATH);
                } else {
                    brain.setMemory(MemoryModuleType.PATH, path(script, body));
                }
            }
            case 10 -> {
                Townie neighbour = neighbours.get(script.nextInt(NEIGHBOURS));
                BlockPos pos = near(script, body, 2);
                MobShell.place(neighbour, pos.getX() + 0.5, 0.0, pos.getZ() + 0.5, 0.6F, 1.95F);
                if (script.nextInt(3) == 0) {
                    neighbour.getBrain().eraseMemory(MemoryModuleType.PATH);
                } else {
                    neighbour.getBrain().setMemory(MemoryModuleType.PATH, path(script, neighbour));
                }
            }
            case 11 -> {
                List<LivingEntity> nearby = new ArrayList<>();
                for (Townie neighbour : neighbours) {
                    if (script.nextInt(4) != 0) {
                        nearby.add(neighbour);
                    }
                }
                if (script.nextBoolean()) {
                    nearby.add(script.nextInt(nearby.size() + 1), pig);
                }
                if (nearby.isEmpty() && script.nextBoolean()) {
                    brain.eraseMemory(MemoryModuleType.NEAREST_LIVING_ENTITIES);
                } else {
                    brain.setMemory(MemoryModuleType.NEAREST_LIVING_ENTITIES, nearby);
                }
            }
            case 12 -> {
                if (script.nextInt(3) == 0) {
                    brain.eraseMemory(MemoryModuleType.NEAREST_BED);
                } else {
                    brain.setMemory(MemoryModuleType.NEAREST_BED, near(script, body, 2));
                }
            }
            case 13 -> brain.eraseMemory(MemoryModuleType.WALK_TARGET);
            case 14 -> {
                if (script.nextBoolean()) {
                    brain.eraseMemory(MemoryModuleType.LAST_WOKEN);
                } else {
                    brain.setMemory(MemoryModuleType.LAST_WOKEN, level.time - script.nextInt(150));
                }
            }
            case 15 -> {
                Set<GlobalPos> doors = new HashSet<>();
                doors.add(GlobalPos.of(script.nextInt(8) == 0 ? Level.NETHER : Level.OVERWORLD, near(script, body, 3)));
                brain.setMemory(MemoryModuleType.DOORS_TO_CLOSE, doors);
            }
            case 16 -> body.sleeping = script.nextInt(3) == 0;
            default -> {
            }
        }
    }

    static String tracker(Optional<? extends PositionTracker> tracker) {
        return tracker.map(found -> {
            BlockPos pos = found.currentBlockPosition();
            return pos.getX() + "," + pos.getY() + "," + pos.getZ();
        }).orElse("-");
    }

    static String walk(Optional<WalkTarget> walk) {
        return walk.map(found -> tracker(Optional.of(found.getTarget())) + "@" + Float.floatToIntBits(found.getSpeedModifier()) + "/" + found.getCloseEnoughDist()).orElse("-");
    }

    static String global(GlobalPos at) {
        BlockPos pos = at.pos();
        return (at.dimension() == Level.OVERWORLD ? "" : "N:") + pos.getX() + "," + pos.getY() + "," + pos.getZ();
    }

    static String doors(Optional<Set<GlobalPos>> doors) {
        if (doors.isEmpty() || doors.get().isEmpty()) {
            return "-";
        }
        List<String> listed = new ArrayList<>();
        for (GlobalPos at : doors.get()) {
            listed.add(global(at));
        }
        Collections.sort(listed);
        return String.join(";", listed);
    }

    static String field(MobShell.Shell level) {
        StringBuilder line = new StringBuilder();
        for (int x = -SPAN; x <= SPAN; x++) {
            for (int z = -SPAN; z <= SPAN; z++) {
                for (int y = 0; y <= 1; y++) {
                    BlockState state = level.getBlockState(new BlockPos(x, y, z));
                    if (state.getBlock() instanceof DoorBlock) {
                        line.append(state.getValue(DoorBlock.OPEN) ? 'O' : 'D');
                    } else if (state.getBlock() instanceof BedBlock) {
                        line.append(state.getValue(BedBlock.OCCUPIED) ? 'B' : 'b');
                    } else {
                        line.append(state.isAir() ? '.' : '#');
                    }
                }
            }
        }
        return line.toString();
    }

    static String sortedPaths(String event) {
        if (!event.startsWith("paths ")) {
            return event;
        }
        String[] fields = event.split(" ");
        List<String> targets = new ArrayList<>(List.of(fields).subList(2, fields.length - 2));
        Collections.sort(targets);
        return fields[0] + " " + fields[1] + " " + String.join(" ", targets) + " -> " + fields[fields.length - 1];
    }

    static List<BehaviorControl<? super Townie>> behaviors() {
        return List.of(InteractWithDoor.create(), WakeUp.create(), new SleepInBed(), SetClosestHomeAsWalkTarget.create(0.5F), InsideBrownianWalk.create(0.5F), new JumpOnBed(0.5F));
    }

    static void run(PrintStream out, long seed, int ticks) throws ReflectiveOperationException {
        RandomSource script = RandomSource.create(seed);
        seedShuffle(seed + 5);
        MobShell.Shell level = level(seed);
        List<String> log = new ArrayList<>();
        level.log = log;
        Townie body = Townie.create(level, 7, seed + 10, log, List.of(
            MemoryModuleType.HOME, MemoryModuleType.LAST_WOKEN, MemoryModuleType.LAST_SLEPT, MemoryModuleType.WALK_TARGET, MemoryModuleType.CANT_REACH_WALK_TARGET_SINCE,
            MemoryModuleType.PATH, MemoryModuleType.DOORS_TO_CLOSE, MemoryModuleType.NEAREST_LIVING_ENTITIES, MemoryModuleType.NEAREST_BED
        ));
        List<Townie> neighbours = new ArrayList<>();
        for (int index = 0; index < NEIGHBOURS; index++) {
            neighbours.add(Townie.create(level, 20 + index, seed + 20 + index * 2, new ArrayList<>(), List.of(MemoryModuleType.PATH)));
        }
        Pig pig = MobShell.allocate(Pig.class);
        MobShell.set(pig, Entity.class, "id", PIG);
        List<BehaviorControl<? super Townie>> behaviors = behaviors();
        for (int tick = 0; tick < ticks; tick++) {
            change(script, level, body, neighbours, pig);
            level.time++;
            for (BehaviorControl<? super Townie> behavior : behaviors) {
                if (behavior.getStatus() == Behavior.Status.STOPPED) {
                    behavior.tryStart(level, body, level.time);
                }
            }
            StringBuilder running = new StringBuilder();
            for (BehaviorControl<? super Townie> behavior : behaviors) {
                if (behavior.getStatus() == Behavior.Status.RUNNING) {
                    behavior.tickOrStop(level, body, level.time);
                }
                running.append(behavior.getStatus() == Behavior.Status.RUNNING ? 'R' : '.');
            }
            Brain<?> brain = body.getBrain();
            List<String> events = new ArrayList<>();
            for (String event : log) {
                events.add(sortedPaths(event));
            }
            Collections.sort(events);
            log.clear();
            out.println(
                seed + " " + tick + " " + running + " " + walk(brain.getMemory(MemoryModuleType.WALK_TARGET)) + " " + brain.getMemory(MemoryModuleType.LAST_SLEPT).orElse(-1L)
                    + " " + brain.getMemory(MemoryModuleType.LAST_WOKEN).orElse(-1L) + " " + brain.getMemory(MemoryModuleType.CANT_REACH_WALK_TARGET_SINCE).orElse(-1L)
                    + " " + doors(brain.getMemory(MemoryModuleType.DOORS_TO_CLOSE)) + " " + (body.sleeping ? "S" : "-") + " " + Double.doubleToLongBits(body.getY())
                    + " " + field(level) + " | " + String.join(";", events)
            );
        }
    }
}
