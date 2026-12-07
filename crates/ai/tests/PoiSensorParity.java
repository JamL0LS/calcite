import java.io.PrintStream;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.sensing.NearestBedSensor;
import net.minecraft.world.entity.ai.sensing.SecondaryPoiSensor;
import net.minecraft.world.entity.ai.sensing.Sensor;
import net.minecraft.world.entity.ai.sensing.SensorType;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.npc.villager.VillagerData;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;

public class PoiSensorParity {
    static final int KINDS = 2;

    static final class Seeker extends MobShell.Navigation {
        List<String> log;
        RandomSource pathScript;

        @Override
        public Path createPath(final Set<BlockPos> targets, final int reachRange) {
            List<BlockPos> listed = new ArrayList<>(targets);
            listed.sort(java.util.Comparator.<BlockPos>comparingInt(pos -> pos.getX()).thenComparingInt(pos -> pos.getY()).thenComparingInt(pos -> pos.getZ()));
            StringBuilder line = new StringBuilder("path " + reachRange);
            for (BlockPos target : listed) {
                line.append(' ').append(target.getX()).append(',').append(target.getY()).append(',').append(target.getZ());
            }
            int outcome = this.pathScript.nextInt(4);
            line.append(" -> ").append(outcome);
            this.log.add(line.toString());
            if (outcome == 0) {
                return null;
            }
            BlockPos target = listed.get(this.pathScript.nextInt(listed.size()));
            return new Path(List.of(new Node(target.getX(), target.getY(), target.getZ())), target, outcome != 1);
        }
    }

    static final class Sleeper extends Villager {
        boolean baby;
        Holder<VillagerProfession> profession;
        Seeker seeker;

        Sleeper() {
            super(null, null);
        }

        @Override
        public int getAge() {
            return this.baby ? -1 : 0;
        }

        @Override
        public VillagerData getVillagerData() {
            return Villager.createDefaultVillagerData().withProfession(this.profession);
        }

        @Override
        public PathNavigation getNavigation() {
            return this.seeker;
        }
    }

    static int around(RandomSource script, int spread) {
        return script.nextInt(spread * 2 + 1) - spread;
    }

    public static void main(String[] args) throws ReflectiveOperationException {
        PrintStream out = System.out;
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        VillageShell.bindTags();
        int ticks = Integer.parseInt(args[0]);
        for (int index = 1; index < args.length; index++) {
            run(out, Long.parseLong(args[index]), ticks);
        }
    }

    static Holder<VillagerProfession> profession(boolean farmer) {
        ResourceKey<VillagerProfession> key = farmer ? VillagerProfession.FARMER : VillagerProfession.NONE;
        return BuiltInRegistries.VILLAGER_PROFESSION.getOrThrow(key);
    }

    static void sense(Sensor<?> sensor, ServerLevel level, LivingEntity body) throws ReflectiveOperationException {
        Method tick = sensor.getClass().getDeclaredMethod("doTick", ServerLevel.class, sensor instanceof NearestBedSensor ? net.minecraft.world.entity.Mob.class : Villager.class);
        tick.setAccessible(true);
        tick.invoke(sensor, level, body);
    }

    static void change(RandomSource script, MobShell.Shell level, Sleeper body, List<BlockPos> farmland) {
        VillageShell.Pois pois = level.pois;
        switch (script.nextInt(12)) {
            case 0 -> body.baby = script.nextInt(4) != 0;
            case 1 -> {
                BlockPos at = body.blockPosition();
                int x = Math.max(-20, Math.min(20, at.getX() + around(script, 6)));
                int z = Math.max(-20, Math.min(20, at.getZ() + around(script, 6)));
                MobShell.place(body, x + 0.5, script.nextInt(2), z + 0.5, 0.6F, 1.95F);
            }
            case 2, 3 -> pois.add(new BlockPos(around(script, 30), script.nextInt(3) - 1, around(script, 30)), 0, false);
            case 4 -> pois.add(new BlockPos(around(script, 30), script.nextInt(3) - 1, around(script, 30)), 1, false);
            case 5 -> {
                if (!pois.records.isEmpty()) {
                    pois.records.remove(script.nextInt(pois.records.size()));
                }
            }
            case 6 -> {
                BlockPos at = body.blockPosition();
                BlockPos pos = new BlockPos(at.getX() + around(script, 5), at.getY() + script.nextInt(5) - 2, at.getZ() + around(script, 5));
                level.placed.put(pos.asLong(), Blocks.FARMLAND.defaultBlockState());
                farmland.add(pos);
            }
            case 7 -> {
                if (!farmland.isEmpty()) {
                    level.placed.remove(farmland.remove(script.nextInt(farmland.size())).asLong());
                }
            }
            case 8 -> body.profession = profession(script.nextInt(3) != 0);
            default -> {
            }
        }
    }

    static String memories(Brain<?> brain) {
        Optional<BlockPos> bed = brain.getMemory(MemoryModuleType.NEAREST_BED);
        String line = bed.map(pos -> pos.getX() + "," + pos.getY() + "," + pos.getZ()).orElse("-");
        Optional<List<GlobalPos>> sites = brain.getMemory(MemoryModuleType.SECONDARY_JOB_SITE);
        StringBuilder listed = new StringBuilder(sites.isPresent() ? "" : "-");
        for (GlobalPos site : sites.orElse(List.of())) {
            listed.append(site.pos().getX()).append(',').append(site.pos().getY()).append(',').append(site.pos().getZ()).append(';');
        }
        return line + " " + listed;
    }

    static void run(PrintStream out, long seed, int ticks) throws ReflectiveOperationException {
        RandomSource script = RandomSource.create(seed);
        MobShell.Shell level = MobShell.level(true);
        MobShell.set(level, net.minecraft.world.level.Level.class, "random", RandomSource.create(seed + 2));
        level.pois = VillageShell.Pois.create();
        Sleeper body = MobShell.allocate(Sleeper.class);
        MobShell.set(body, Entity.class, "level", level);
        MobShell.set(body, Entity.class, "id", 7);
        MobShell.set(body, Entity.class, "type", EntityTypes.VILLAGER);
        MobShell.set(body, Entity.class, "random", RandomSource.create(seed + 1));
        MobShell.set(body, Entity.class, "dimensions", EntityDimensions.scalable(0.6F, 1.95F));
        MobShell.set(body, Entity.class, "deltaMovement", Vec3.ZERO);
        MobShell.place(body, 0.5, 0.0, 0.5, 0.6F, 1.95F);
        body.baby = true;
        body.profession = profession(true);
        body.seeker = MobShell.allocate(Seeker.class);
        body.seeker.log = new ArrayList<>();
        body.seeker.pathScript = RandomSource.create(seed + 3);
        Brain<Sleeper> brain = Brain.<Sleeper>provider(List.of(SensorType.NEAREST_BED, SensorType.SECONDARY_POIS), b -> List.of()).makeBrain(body, Brain.Packed.EMPTY);
        MobShell.set(body, LivingEntity.class, "brain", brain);
        NearestBedSensor beds = new NearestBedSensor();
        SecondaryPoiSensor sites = new SecondaryPoiSensor();
        List<BlockPos> farmland = new ArrayList<>();
        for (int tick = 0; tick < ticks; tick++) {
            change(script, level, body, farmland);
            level.time++;
            if (script.nextInt(3) == 0) {
                brain.eraseMemory(MemoryModuleType.NEAREST_BED);
            }
            sense(beds, level, body);
            sense(sites, level, body);
            out.println(seed + " " + tick + " " + memories(brain) + " | " + String.join(";", body.seeker.log));
            body.seeker.log.clear();
        }
    }
}
