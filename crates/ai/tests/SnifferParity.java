import com.google.common.collect.ImmutableList;
import com.mojang.datafixers.util.Pair;
import java.io.PrintStream;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.ActivityData;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.behavior.BehaviorControl;
import net.minecraft.world.entity.ai.behavior.GateBehavior;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.sensing.SensorType;
import net.minecraft.world.entity.animal.sniffer.Sniffer;
import net.minecraft.world.entity.animal.sniffer.SnifferAi;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.schedule.Activity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.material.Fluid;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.phys.Vec3;

public class SnifferParity {
    public static void main(String[] args) throws Exception {
        PrintStream out = System.out;
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        int ticks = Integer.parseInt(args[0]);
        try {
            bindTags();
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

    static void bindTags() throws ReflectiveOperationException {
        RabbitGoalParity.bind(Items.TORCHFLOWER_SEEDS.builtInRegistryHolder(), Set.of(ItemTags.SNIFFER_FOOD));
        RabbitGoalParity.bind(Blocks.GRASS_BLOCK.builtInRegistryHolder(), Set.of(BlockTags.SNIFFER_DIGGABLE_BLOCK));
    }

    @SuppressWarnings("unchecked")
    static List<ActivityData<Sniffer>> activities(RandomSource script) throws ReflectiveOperationException {
        List<ActivityData<Sniffer>> activities = SnifferAi.getActivities();
        for (ActivityData<Sniffer> data : activities) {
            for (Pair<Integer, ? extends BehaviorControl<? super Sniffer>> pair : data.behaviorPriorityPairs()) {
                if (pair.getSecond() instanceof GateBehavior<?> gate) {
                    BehaviorParity.reseed(script, gate);
                }
            }
        }
        return activities;
    }

    static HarnessSniffer sniffer(MobShell.Shell level, long seed) throws ReflectiveOperationException {
        HarnessSniffer mob = MobShell.allocate(HarnessSniffer.class);
        MobShell.body(mob, level, 7);
        mob.random = RandomSource.create(seed);
        mob.events = new ArrayList<>();
        mob.navigation = MobShell.navigation(level, mob, mob.events);
        mob.speedAttribute = 0.10000000149011612;
        mob.state = Sniffer.State.IDLING;
        mob.step = 0.6F;
        mob.clearHome();
        mob.moveTo(0.5, 0.0, 0.5);
        mob.install();
        level.entities.add(mob);
        MobShell.set(mob, Entity.class, "type", EntityTypes.SNIFFER);
        MobShell.set(mob, Entity.class, "passengers", ImmutableList.of());
        MobShell.set(mob, Entity.class, "random", mob.random);
        MobShell.set(mob, Entity.class, "mainSupportingBlockPos", Optional.empty());
        mob.setPathfindingMalus(PathType.WATER, -1.0F);
        mob.setPathfindingMalus(PathType.ON_TOP_OF_POWDER_SNOW, -1.0F);
        mob.setPathfindingMalus(PathType.DAMAGE_CAUTIOUS, -1.0F);
        return mob;
    }

    static void change(RandomSource script, HarnessSniffer mob, Brain<HarnessSniffer> brain, HarnessPig[] pigs, Watcher[] players) {
        switch (script.nextInt(96)) {
            case 0 -> mob.ground = script.nextInt(4) != 0;
            case 1 -> mob.water = script.nextInt(5) == 0;
            case 2 -> {
                HarnessPig pig = pigs[script.nextInt(3)];
                pig.moveTo(mob.getX() + BehaviorParity.offset(script, 6.0), 0.0, mob.getZ() + BehaviorParity.offset(script, 6.0));
            }
            case 3 -> pigs[script.nextInt(3)].alive = script.nextInt(5) != 0;
            case 4 -> mob.navigation.unreachable = script.nextInt(8) == 0;
            case 5 -> mob.inLove = script.nextInt(6) == 0;
            case 6 -> players[script.nextInt(2)].main = script.nextInt(4) == 0 ? FarmGoalParity.stack(Items.TORCHFLOWER_SEEDS) : ItemStack.EMPTY;
            case 7 -> {
                Watcher watcher = players[script.nextInt(2)];
                watcher.moveTo(watcher.getX() + BehaviorParity.offset(script, 4.0), 0.0, watcher.getZ() + BehaviorParity.offset(script, 4.0));
            }
            case 8 -> {
                if (script.nextInt(6) == 0) {
                    brain.setMemory(MemoryModuleType.IS_PANICKING, true);
                } else {
                    brain.eraseMemory(MemoryModuleType.IS_PANICKING);
                }
            }
            case 9 -> {
                if (script.nextInt(3) == 0) {
                    brain.eraseMemory(MemoryModuleType.WALK_TARGET);
                }
            }
            case 10 -> mob.age = script.nextInt(5) == 0 ? -48000 : 0;
            case 11 -> mob.moveTo(mob.getX() + BehaviorParity.offset(script, 2.0), mob.getY(), mob.getZ() + BehaviorParity.offset(script, 2.0));
            case 12 -> {
                if (script.nextInt(4) == 0) {
                    brain.eraseMemory(MemoryModuleType.SNIFF_COOLDOWN);
                }
            }
            case 13 -> mob.setYRot(BehaviorParity.angle(script));
            case 14 -> {
                if (script.nextInt(5) == 0) {
                    brain.eraseMemory(MemoryModuleType.SNIFFER_EXPLORED_POSITIONS);
                }
            }
            default -> {
            }
        }
    }

    static String block(BlockPos pos) {
        return pos.getX() + "," + pos.getY() + "," + pos.getZ();
    }

    @SuppressWarnings("unchecked")
    static String sniffed(HarnessSniffer mob, Brain<HarnessSniffer> brain) {
        Brain<HarnessPig> raw = (Brain<HarnessPig>) (Object) brain;
        StringBuilder line = new StringBuilder();
        line.append(" pos=").append(LeapParity.vector(mob.position()));
        try {
            java.lang.reflect.Field operation = net.minecraft.world.entity.ai.control.MoveControl.class.getDeclaredField("operation");
            operation.setAccessible(true);
            line.append(" op=").append(operation.get(mob.getMoveControl()));
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException(error);
        }
        line.append(" sniff=").append(mob.canSniff()).append(" ground=").append(mob.ground).append(" love=").append(mob.inLove);
        line.append(" state=").append(mob.state);
        line.append(" digging=").append(BehaviorParity.memory(raw, MemoryModuleType.SNIFFER_DIGGING).map(String::valueOf).orElse("-"));
        line.append(" target=").append(BehaviorParity.memory(raw, MemoryModuleType.SNIFFER_SNIFFING_TARGET).map(SnifferParity::block).orElse("-"));
        line.append(" happy=").append(BehaviorParity.memory(raw, MemoryModuleType.SNIFFER_HAPPY).map(String::valueOf).orElse("-"));
        line.append(" sniffcool=").append(brain.hasMemoryValue(MemoryModuleType.SNIFF_COOLDOWN) ? brain.getTimeUntilExpiry(MemoryModuleType.SNIFF_COOLDOWN) : -1);
        List<String> explored = new ArrayList<>();
        for (net.minecraft.core.GlobalPos pos : brain.getMemory(MemoryModuleType.SNIFFER_EXPLORED_POSITIONS).orElse(List.of())) {
            explored.add(block(pos.pos()));
        }
        line.append(" explored=").append(String.join(";", explored));
        line.append(" active=").append(brain.getActiveNonCoreActivity().map(Activity::getName).orElse("-"));
        return line.toString();
    }

    @SuppressWarnings("unchecked")
    static void run(PrintStream out, long seed, int ticks) throws ReflectiveOperationException {
        RandomSource script = RandomSource.create(seed);
        MobShell.Shell level = MobShell.level(true);
        MobShell.set(level, net.minecraft.world.level.Level.class, "random", RandomSource.create(seed + 2));
        HarnessSniffer mob = sniffer(level, seed + 1);
        level.grassy = true;
        mob.navigation.script = script;
        mob.navigation.reportsPath = true;
        mob.navigation.sure = true;
        mob.ground = true;
        mob.setDeltaMovement(Vec3.ZERO);
        mob.setYRot(BehaviorParity.angle(script));
        mob.yHeadRot = BehaviorParity.angle(script);
        mob.yBodyRot = BehaviorParity.angle(script);
        HarnessPig[] pigs = new HarnessPig[3];
        for (int index = 0; index < pigs.length; index++) {
            HarnessPig pig = MobShell.mob(level, seed + 2 + index, 10 + index);
            MobShell.set(pig, Entity.class, "type", EntityTypes.PIG);
            MobShell.set(pig, Entity.class, "uuid", new UUID(0L, 10L + index));
            MobShell.set(pig, LivingEntity.class, "brain", new Brain<>());
            pig.setDeltaMovement(Vec3.ZERO);
            pig.moveTo(BehaviorParity.offset(script, 12.0), 0.0, BehaviorParity.offset(script, 12.0));
            pigs[index] = pig;
        }
        Watcher[] players = new Watcher[2];
        for (int index = 0; index < players.length; index++) {
            Watcher watcher = Watcher.create(level, 20 + index);
            watcher.moveTo(BehaviorParity.offset(script, 20.0), 0.0, BehaviorParity.offset(script, 20.0));
            level.entities.add(watcher);
            players[index] = watcher;
        }
        List<ActivityData<Sniffer>> activities = activities(script);
        Brain.Provider<Sniffer> provider = Brain.provider(
            List.of(MemoryModuleType.SNIFFER_EXPLORED_POSITIONS),
            List.of(SensorType.NEAREST_LIVING_ENTITIES, SensorType.HURT_BY, SensorType.NEAREST_PLAYERS, SensorType.FOOD_TEMPTATIONS),
            body -> activities
        );
        Brain<HarnessSniffer> brain = (Brain<HarnessSniffer>) (Object) provider.makeBrain(mob, Brain.Packed.EMPTY);
        MobShell.set(mob, LivingEntity.class, "brain", brain);
        BodyRotationControl body = new BodyRotationControl(mob);
        for (int tick = 0; tick < ticks; tick++) {
            level.time = tick;
            change(script, mob, brain, pigs, players);
            mob.tickCount++;
            mob.xo = mob.getX();
            mob.yo = mob.getY();
            mob.zo = mob.getZ();
            mob.think();
            if (mob.zza != 0.0F) {
                mob.moveTo(mob.getX() + BehaviorParity.offset(script, 0.3), mob.getY(), mob.getZ() + BehaviorParity.offset(script, 0.3));
            }
            body.clientTick();
            out.println(
                seed + " " + tick + " " + BehaviorParity.bits(mob.getYRot()) + " " + BehaviorParity.bits(mob.getXRot()) + " " + BehaviorParity.bits(mob.yHeadRot)
                    + " " + BehaviorParity.bits(mob.yBodyRot) + " " + BehaviorParity.bits(mob.getSpeed()) + " " + BehaviorParity.bits(mob.zza) + " "
                    + mob.jumpingNow() + BehaviorParity.memories((Brain<HarnessPig>) (Object) brain) + sniffed(mob, brain) + " | " + String.join(";", mob.events)
            );
            mob.events.clear();
        }
    }
}
