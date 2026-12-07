import com.google.common.collect.ImmutableList;
import java.io.PrintStream;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.List;
import java.util.Optional;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.Bootstrap;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.behavior.BehaviorControl;
import net.minecraft.world.entity.ai.behavior.GoToClosestVillage;
import net.minecraft.world.entity.ai.behavior.SetWalkTargetFromBlockMemory;
import net.minecraft.world.entity.ai.behavior.StrollAroundPoi;
import net.minecraft.world.entity.ai.behavior.StrollToPoi;
import net.minecraft.world.entity.ai.behavior.StrollToPoiList;
import net.minecraft.world.entity.ai.behavior.VillageBoundRandomStroll;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.Vec3;

public class VillagerStrollParity {
    static final class Walker extends Villager {
        HarnessPig pig;

        Walker() {
            super(null, null);
        }

        @Override
        public PathNavigation getNavigation() {
            return this.pig.getNavigation();
        }

        @Override
        public float getWalkTargetValue(BlockPos pos, LevelReader level) {
            return this.pig.getWalkTargetValue(pos, level);
        }

        @Override
        public RandomSource getRandom() {
            return this.pig.getRandom();
        }

        @Override
        public void releasePoi(MemoryModuleType<GlobalPos> type) {
            this.pig.events.add("release " + BuiltInRegistries.MEMORY_MODULE_TYPE.getKey(type).getPath());
        }
    }

    public static void main(String[] args) {
        PrintStream out = System.out;
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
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

    static GlobalPos near(RandomSource script, HarnessPig mob, int spread) {
        ResourceKey<Level> dimension = script.nextInt(6) == 0 ? Level.NETHER : Level.OVERWORLD;
        BlockPos at = mob.blockPosition();
        int x = at.getX() + around(script, spread);
        int z = at.getZ() + around(script, spread);
        return GlobalPos.of(dimension, new BlockPos(x, 0, z));
    }

    static void change(RandomSource script, MobShell.Shell level, HarnessPig mob, Brain<?> brain) {
        switch (script.nextInt(13)) {
            case 0 -> mob.moveTo(mob.getX() + BehaviorParity.offset(script, 6.0), 0.0, mob.getZ() + BehaviorParity.offset(script, 6.0));
            case 1 -> brain.setMemory(MemoryModuleType.JOB_SITE, near(script, mob, 12));
            case 2 -> brain.setMemory(MemoryModuleType.MEETING_POINT, near(script, mob, 50));
            case 3 -> {
                List<GlobalPos> sites = new ArrayList<>();
                int count = script.nextInt(4);
                for (int index = 0; index < count; index++) {
                    sites.add(near(script, mob, 6));
                }
                brain.setMemory(MemoryModuleType.SECONDARY_JOB_SITE, sites);
            }
            case 4, 5 -> brain.eraseMemory(MemoryModuleType.WALK_TARGET);
            case 6 -> brain.eraseMemory(script.nextBoolean() ? MemoryModuleType.JOB_SITE : MemoryModuleType.MEETING_POINT);
            case 7 -> {
                level.pois.centers.clear();
                int count = script.nextInt(3);
                SectionPos here = SectionPos.of(mob.blockPosition());
                for (int index = 0; index < count; index++) {
                    int x = here.x() + around(script, 3);
                    int y = around(script, 1);
                    int z = here.z() + around(script, 3);
                    level.pois.centers.add(SectionPos.of(x, y, z));
                }
            }
            case 8 -> {
                if (script.nextBoolean()) {
                    brain.eraseMemory(MemoryModuleType.CANT_REACH_WALK_TARGET_SINCE);
                } else {
                    brain.setMemory(MemoryModuleType.CANT_REACH_WALK_TARGET_SINCE, level.time - script.nextInt(300));
                }
            }
            default -> {
            }
        }
    }

    static String walk(Optional<WalkTarget> walk) {
        return walk.map(found -> {
            BlockPos pos = found.getTarget().currentBlockPosition();
            return pos.getX() + "," + pos.getY() + "," + pos.getZ() + "@" + Float.floatToIntBits(found.getSpeedModifier()) + "/" + found.getCloseEnoughDist();
        }).orElse("-");
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    static void run(PrintStream out, long seed, int ticks) {
        RandomSource script = RandomSource.create(seed);
        MobShell.Shell level = MobShell.level(true);
        MobShell.set(level, Level.class, "random", RandomSource.create(seed + 2));
        MobShell.set(level, Level.class, "dimension", Level.OVERWORLD);
        level.pois = VillageShell.Pois.create();
        HarnessPig mob = MobShell.mob(level, seed + 1, 7);
        MobShell.set(mob, Entity.class, "type", EntityTypes.PIG);
        MobShell.set(mob, Entity.class, "passengers", ImmutableList.of());
        MobShell.set(mob, Entity.class, "random", mob.random);
        mob.navigation.script = script;
        mob.navigation.reportsPath = true;
        mob.ground = true;
        mob.followRange = 35.0;
        mob.setDeltaMovement(Vec3.ZERO);
        mob.setYRot(BehaviorParity.angle(script));
        mob.yHeadRot = BehaviorParity.angle(script);
        mob.yBodyRot = BehaviorParity.angle(script);
        for (int index = 0; index < 3; index++) {
            HarnessPig pig = MobShell.mob(level, seed + 2 + index, 10 + index);
            MobShell.set(pig, Entity.class, "type", EntityTypes.PIG);
            MobShell.set(pig, LivingEntity.class, "brain", new Brain<>());
            pig.moveTo(BehaviorParity.offset(script, 12.0), 0.0, BehaviorParity.offset(script, 12.0));
        }
        for (int index = 0; index < 2; index++) {
            Watcher watcher = Watcher.create(level, 20 + index);
            watcher.moveTo(BehaviorParity.offset(script, 20.0), 0.0, BehaviorParity.offset(script, 20.0));
            level.entities.add(watcher);
        }
        Brain<HarnessPig> brain = Brain.<HarnessPig>provider(
            List.of(MemoryModuleType.WALK_TARGET, MemoryModuleType.JOB_SITE, MemoryModuleType.MEETING_POINT, MemoryModuleType.SECONDARY_JOB_SITE, MemoryModuleType.CANT_REACH_WALK_TARGET_SINCE),
            List.of(),
            body -> List.of()
        ).makeBrain(mob, Brain.Packed.EMPTY);
        MobShell.set(mob, LivingEntity.class, "brain", brain);
        Walker walker = MobShell.allocate(Walker.class);
        walker.pig = mob;
        MobShell.set(walker, Entity.class, "level", level);
        MobShell.set(walker, LivingEntity.class, "brain", brain);
        MobShell.set(walker, Mob.class, "pathfindingMalus", new EnumMap<>(PathType.class));
        walker.clearHome();
        BehaviorControl listStroll = StrollToPoiList.create(MemoryModuleType.SECONDARY_JOB_SITE, 0.5F, 1, 6, MemoryModuleType.JOB_SITE);
        List<BehaviorControl> behaviors = List.of(
            StrollAroundPoi.create(MemoryModuleType.JOB_SITE, 0.4F, 4),
            StrollToPoi.create(MemoryModuleType.JOB_SITE, 0.4F, 1, 10),
            listStroll,
            StrollAroundPoi.create(MemoryModuleType.MEETING_POINT, 0.4F, 40),
            VillageBoundRandomStroll.create(0.5F),
            VillageBoundRandomStroll.create(0.75F, 2, 2),
            SetWalkTargetFromBlockMemory.create(MemoryModuleType.MEETING_POINT, 0.5F, 6, 30, 200),
            GoToClosestVillage.create(0.5F, 4)
        );
        List<BehaviorControl> walking = List.of(listStroll, behaviors.get(6), behaviors.get(7));
        for (int tick = 0; tick < ticks; tick++) {
            change(script, level, mob, brain);
            level.time++;
            MobShell.place(walker, mob.getX(), mob.getY(), mob.getZ(), 0.6F, 1.95F);
            StringBuilder started = new StringBuilder();
            for (BehaviorControl behavior : behaviors) {
                LivingEntity body = walking.contains(behavior) ? walker : mob;
                boolean start = behavior.tryStart(level, body, level.time);
                started.append(start ? 'S' : '.');
                if (start) {
                    behavior.tickOrStop(level, body, level.time);
                }
            }
            out.println(
                seed + " " + tick + " " + started + " " + walk(brain.getMemory(MemoryModuleType.WALK_TARGET)) + " "
                    + brain.getMemory(MemoryModuleType.CANT_REACH_WALK_TARGET_SINCE).orElse(-1L) + " " + MobShell.bits(mob.getX()) + " "
                    + MobShell.bits(mob.getZ()) + " | " + String.join(";", mob.events)
            );
            mob.events.clear();
        }
    }
}
