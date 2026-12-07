import com.google.common.collect.ImmutableList;
import com.mojang.datafixers.util.Pair;
import java.io.PrintStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.Map;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.server.Bootstrap;
import net.minecraft.util.RandomSource;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.ai.ActivityData;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.behavior.AnimalMakeLove;
import net.minecraft.world.entity.ai.behavior.AnimalPanic;
import net.minecraft.world.entity.ai.behavior.BabyFollowAdult;
import net.minecraft.world.entity.ai.behavior.BackUpIfTooClose;
import net.minecraft.world.entity.ai.behavior.BecomePassiveIfMemoryPresent;
import net.minecraft.world.entity.ai.behavior.BlockPosTracker;
import net.minecraft.world.entity.ai.behavior.CopyMemoryWithExpiry;
import net.minecraft.world.entity.ai.behavior.MeleeAttack;
import net.minecraft.world.entity.ai.behavior.SetWalkTargetFromAttackTargetIfTargetOutOfReach;
import net.minecraft.world.entity.ai.behavior.StartAttacking;
import net.minecraft.world.entity.ai.behavior.StopAttackingIfTargetInvalid;
import net.minecraft.world.entity.ai.behavior.FollowTemptation;
import net.minecraft.world.entity.ai.behavior.BehaviorControl;
import net.minecraft.world.entity.ai.behavior.CountDownCooldownTicks;
import net.minecraft.world.entity.ai.behavior.DoNothing;
import net.minecraft.world.entity.ai.behavior.EntityTracker;
import net.minecraft.world.entity.ai.behavior.GateBehavior;
import net.minecraft.world.entity.ai.behavior.LookAtTargetSink;
import net.minecraft.world.entity.ai.behavior.MoveToTargetSink;
import net.minecraft.world.entity.ai.behavior.PositionTracker;
import net.minecraft.world.entity.ai.behavior.RandomStroll;
import net.minecraft.world.entity.ai.behavior.RunOne;
import net.minecraft.world.entity.ai.behavior.SetEntityLookTarget;
import net.minecraft.world.entity.ai.behavior.SetEntityLookTargetSometimes;
import net.minecraft.world.entity.ai.behavior.SetWalkTargetFromLookTarget;
import net.minecraft.world.entity.ai.behavior.ShufflingList;
import net.minecraft.world.entity.ai.behavior.Swim;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.ai.sensing.Sensor;
import net.minecraft.world.entity.ai.sensing.SensorType;
import net.minecraft.world.entity.ai.sensing.TemptingSensor;
import net.minecraft.world.item.Items;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.entity.schedule.Activity;

public class BehaviorParity {
    static String bits(float value) {
        return Integer.toString(Float.floatToRawIntBits(value));
    }

    static float angle(RandomSource script) {
        return (script.nextFloat() - 0.5F) * 720.0F;
    }

    static double offset(RandomSource script, double spread) {
        return (script.nextDouble() - 0.5) * spread;
    }

    public static void main(String[] args) throws Exception {
        PrintStream out = System.out;
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        String mode = args[0];
        int ticks = Integer.parseInt(args[1]);
        try {
            for (int index = 2; index < args.length; index++) {
                run(out, Long.parseLong(args[index]), ticks, mode);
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

    static void reseed(RandomSource script, GateBehavior<?> gate) throws ReflectiveOperationException {
        Field list = GateBehavior.class.getDeclaredField("behaviors");
        list.setAccessible(true);
        Field random = ShufflingList.class.getDeclaredField("random");
        random.setAccessible(true);
        random.set(list.get(gate), RandomSource.create(script.nextLong()));
    }

    static Brain<HarnessPig> brain(RandomSource script, HarnessPig mob) throws ReflectiveOperationException {
        RunOne<HarnessPig> idle = new RunOne<>(
            ImmutableList.of(
                Pair.of(SetEntityLookTarget.create(EntityTypes.PLAYER, 8.0F), 2),
                Pair.of(SetEntityLookTarget.create(MobCategory.CREATURE, 8.0F), 1),
                Pair.of(SetEntityLookTargetSometimes.create(8.0F, UniformInt.of(30, 60)), 1),
                Pair.of(RandomStroll.stroll(1.0F), 2),
                Pair.of(SetWalkTargetFromLookTarget.create(1.0F, 2), 1),
                Pair.of(new DoNothing(30, 60), 1)
            )
        );
        reseed(script, idle);
        ImmutableList<Pair<Integer, ? extends BehaviorControl<? super HarnessPig>>> core = ImmutableList.of(
            Pair.of(0, new Swim<>(0.8F)),
            Pair.of(0, new LookAtTargetSink(45, 90)),
            Pair.of(1, new MoveToTargetSink()),
            Pair.of(2, new CountDownCooldownTicks(MemoryModuleType.GAZE_COOLDOWN_TICKS))
        );
        ImmutableList<Pair<Integer, ? extends BehaviorControl<? super HarnessPig>>> looking = ImmutableList.of(Pair.of(5, idle));
        Brain.Provider<HarnessPig> provider = Brain.provider(
            List.of(SensorType.NEAREST_LIVING_ENTITIES, SensorType.NEAREST_PLAYERS),
            body -> List.of(ActivityData.create(Activity.CORE, core), ActivityData.create(Activity.IDLE, looking))
        );
        return provider.makeBrain(mob, Brain.Packed.EMPTY);
    }

    @SuppressWarnings("unchecked")
    static Brain<HarnessPig> animalBrain(RandomSource script, HarnessPig mob) throws ReflectiveOperationException {
        RunOne<HarnessPig> idle = new RunOne<>(
            ImmutableList.of(
                Pair.of(SetEntityLookTarget.create(EntityTypes.PLAYER, 6.0F), 1),
                Pair.of(RandomStroll.stroll(1.0F), 2),
                Pair.of(new DoNothing(30, 60), 1)
            )
        );
        reseed(script, idle);
        ImmutableList<Pair<Integer, ? extends BehaviorControl<? super HarnessPig>>> core = ImmutableList.of(
            Pair.of(0, new Swim<>(0.8F)),
            Pair.of(1, new AnimalPanic<>(2.0F)),
            Pair.of(2, new LookAtTargetSink(45, 90)),
            Pair.of(3, new MoveToTargetSink()),
            Pair.of(4, new CountDownCooldownTicks(MemoryModuleType.TEMPTATION_COOLDOWN_TICKS))
        );
        ImmutableList<Pair<Integer, ? extends BehaviorControl<? super HarnessPig>>> looking = ImmutableList.of(
            Pair.of(0, new AnimalMakeLove(EntityTypes.PIG)),
            Pair.of(1, new FollowTemptation(body -> 1.25F)),
            Pair.of(2, BabyFollowAdult.create(UniformInt.of(5, 16), 1.25F)),
            Pair.of(3, idle)
        );
        Brain.Provider<HarnessPig> provider = Brain.provider(
            List.of(SensorType.NEAREST_LIVING_ENTITIES, SensorType.NEAREST_PLAYERS, SensorType.NEAREST_ADULT),
            body -> List.of(ActivityData.create(Activity.CORE, core), ActivityData.create(Activity.IDLE, looking))
        );
        Brain<HarnessPig> brain = provider.makeBrain(mob, Brain.Packed.EMPTY);
        Field sensorsField = Brain.class.getDeclaredField("sensors");
        sensorsField.setAccessible(true);
        Map<SensorType<?>, Sensor<?>> sensors = (Map<SensorType<?>, Sensor<?>>) sensorsField.get(brain);
        TemptingSensor tempting = new TemptingSensor(stack -> stack.is(Items.CARROT));
        tempting.randomlyDelayStart(mob.getRandom());
        sensors.put(SensorType.FROG_TEMPTATIONS, tempting);
        Method register = Brain.class.getDeclaredMethod("registerMemory", MemoryModuleType.class);
        register.setAccessible(true);
        register.invoke(brain, MemoryModuleType.TEMPTING_PLAYER);
        return brain;
    }

    static Brain<HarnessPig> combatBrain(RandomSource script, HarnessPig mob) {
        ImmutableList<Pair<Integer, ? extends BehaviorControl<? super HarnessPig>>> core = ImmutableList.of(
            Pair.of(0, new LookAtTargetSink(45, 90)),
            Pair.of(1, new MoveToTargetSink()),
            Pair.of(2, StopAttackingIfTargetInvalid.<HarnessPig>create())
        );
        ImmutableList<Pair<Integer, ? extends BehaviorControl<? super HarnessPig>>> fighting = ImmutableList.of(
            Pair.of(0, BecomePassiveIfMemoryPresent.create(MemoryModuleType.GAZE_COOLDOWN_TICKS, 40)),
            Pair.of(1, StartAttacking.<HarnessPig>create((level, body) -> body.getBrain().getMemory(MemoryModuleType.NEAREST_VISIBLE_ATTACKABLE_PLAYER))),
            Pair.of(2, BackUpIfTooClose.create(2, 0.5F)),
            Pair.of(3, SetWalkTargetFromAttackTargetIfTargetOutOfReach.create(1.0F)),
            Pair.of(4, MeleeAttack.<HarnessPig>create(20)),
            Pair.of(5, CopyMemoryWithExpiry.<HarnessPig, LivingEntity>create(body -> true, MemoryModuleType.NEAREST_VISIBLE_ATTACKABLE_PLAYER, MemoryModuleType.AVOID_TARGET, UniformInt.of(5, 20)))
        );
        Brain.Provider<HarnessPig> provider = Brain.provider(
            List.of(SensorType.NEAREST_LIVING_ENTITIES, SensorType.NEAREST_PLAYERS),
            body -> List.of(ActivityData.create(Activity.CORE, core), ActivityData.create(Activity.IDLE, fighting))
        );
        return provider.makeBrain(mob, Brain.Packed.EMPTY);
    }

    static Brain<HarnessPig> villageBrain(RandomSource script, HarnessPig mob) throws ReflectiveOperationException {
        RunOne<HarnessPig> idle = new RunOne<>(
            ImmutableList.of(
                Pair.of(RandomStroll.fly(1.0F), 2),
                Pair.of(RandomStroll.swim(0.75F), 3),
                Pair.of(new DoNothing(20, 40), 1)
            )
        );
        reseed(script, idle);
        ImmutableList<Pair<Integer, ? extends BehaviorControl<? super HarnessPig>>> core = ImmutableList.of(
            Pair.of(0, new LookAtTargetSink(45, 90)),
            Pair.of(1, new MoveToTargetSink())
        );
        ImmutableList<Pair<Integer, ? extends BehaviorControl<? super HarnessPig>>> strolling = ImmutableList.of(Pair.of(0, idle));
        Brain.Provider<HarnessPig> provider = Brain.provider(
            List.of(SensorType.NEAREST_LIVING_ENTITIES, SensorType.IS_IN_WATER, SensorType.VILLAGER_HOSTILES, SensorType.VILLAGER_BABIES, SensorType.GOLEM_DETECTED),
            body -> List.of(ActivityData.create(Activity.CORE, core), ActivityData.create(Activity.IDLE, strolling))
        );
        return provider.makeBrain(mob, Brain.Packed.EMPTY);
    }

    static void changeVillage(RandomSource script, HarnessPig mob, Brain<HarnessPig> brain, MobShell.Shell level, HarnessPig[] pigs, Watcher[] players) {
        switch (script.nextInt(12)) {
            case 0 -> mob.water = script.nextInt(3) == 0;
            case 1 -> level.flooded = script.nextInt(3) == 0;
            case 2 -> pigs[script.nextInt(3)].age = script.nextInt(2) == 0 ? -24000 : 0;
            case 3, 4 -> {
                HarnessPig pig = pigs[script.nextInt(3)];
                pig.moveTo(mob.getX() + offset(script, 10.0), 0.0, mob.getZ() + offset(script, 10.0));
            }
            case 5 -> {
                Watcher watcher = players[script.nextInt(2)];
                watcher.moveTo(watcher.getX() + offset(script, 4.0), 0.0, watcher.getZ() + offset(script, 4.0));
            }
            case 6 -> {
                if (script.nextInt(3) == 0) {
                    mob.setHomeTo(new BlockPos(script.nextInt(9) - 4, 0, script.nextInt(9) - 4), 2 + script.nextInt(8));
                } else {
                    mob.clearHome();
                }
            }
            case 7 -> pigs[script.nextInt(3)].alive = script.nextInt(5) != 0;
            case 8 -> brain.setMemory(MemoryModuleType.WALK_TARGET, new WalkTarget(new BlockPos(script.nextInt(21) - 10, 0, script.nextInt(21) - 10), 0.7F, script.nextInt(3)));
            default -> {
            }
        }
    }

    static void changeFights(RandomSource script, HarnessPig mob, Brain<HarnessPig> brain, MobShell.Shell level, Watcher[] players) {
        switch (script.nextInt(14)) {
            case 0 -> players[script.nextInt(2)].alive = script.nextInt(5) != 0;
            case 1, 2 -> {
                Watcher watcher = players[script.nextInt(2)];
                watcher.moveTo(watcher.getX() + offset(script, 4.0), 0.0, watcher.getZ() + offset(script, 4.0));
            }
            case 3 -> players[script.nextInt(2)].spectator = script.nextInt(4) == 0;
            case 4 -> players[script.nextInt(2)].visibility = script.nextBoolean() ? 1.0 : 0.3;
            case 5 -> mob.navigation.unreachable = !script.nextBoolean();
            case 6 -> level.difficulty = script.nextInt(4) == 0 ? net.minecraft.world.Difficulty.PEACEFUL : net.minecraft.world.Difficulty.NORMAL;
            case 7 -> {
                if (script.nextInt(4) == 0) {
                    brain.setMemory(MemoryModuleType.GAZE_COOLDOWN_TICKS, 1 + script.nextInt(10));
                }
            }
            case 8, 9 -> {
                Watcher watcher = players[script.nextInt(2)];
                watcher.moveTo(mob.getX() + offset(script, 3.0), 0.0, mob.getZ() + offset(script, 3.0));
            }
            default -> {
            }
        }
    }

    static void changeAnimals(RandomSource script, HarnessPig mob, Brain<HarnessPig> brain, HarnessPig[] pigs, Watcher[] players) {
        switch (script.nextInt(14)) {
            case 0 -> mob.inLove = script.nextInt(5) != 0;
            case 1 -> pigs[script.nextInt(3)].inLove = script.nextInt(5) != 0;
            case 2 -> pigs[script.nextInt(3)].panicking = script.nextInt(4) == 0;
            case 3 -> pigs[script.nextInt(3)].age = script.nextInt(3) == 0 ? -24000 : 0;
            case 4 -> mob.age = script.nextInt(3) == 0 ? -24000 : 0;
            case 5 -> {
                Watcher watcher = players[script.nextInt(2)];
                watcher.main = FarmGoalParity.item(script.nextInt(2));
            }
            case 6 -> {
                if (script.nextInt(4) == 0) {
                    brain.setMemory(MemoryModuleType.IS_PANICKING, true);
                }
            }
            case 7, 8 -> {
                Watcher watcher = players[script.nextInt(2)];
                watcher.moveTo(watcher.getX() + offset(script, 4.0), 0.0, watcher.getZ() + offset(script, 4.0));
            }
            case 9 -> {
                HarnessPig pig = pigs[script.nextInt(3)];
                pig.moveTo(pig.getX() + offset(script, 3.0), 0.0, pig.getZ() + offset(script, 3.0));
            }
            case 10 -> players[script.nextInt(2)].spectator = script.nextInt(4) == 0;
            case 11 -> {
                HarnessPig pig = pigs[script.nextInt(3)];
                pig.moveTo(mob.getX() + offset(script, 2.0), 0.0, mob.getZ() + offset(script, 2.0));
            }
            default -> {
            }
        }
    }

    static String tracker(PositionTracker tracker) {
        if (tracker instanceof EntityTracker entity) {
            return "e" + entity.getEntity().getId();
        }
        BlockPos block = tracker.currentBlockPosition();
        return "b" + block.getX() + "," + block.getY() + "," + block.getZ();
    }

    static <T> Optional<T> memory(Brain<HarnessPig> brain, MemoryModuleType<T> type) {
        return brain.checkMemory(type, net.minecraft.world.entity.ai.memory.MemoryStatus.REGISTERED) ? brain.getMemory(type) : Optional.empty();
    }

    static String memories(Brain<HarnessPig> brain) {
        StringBuilder line = new StringBuilder();
        line.append(" look=").append(memory(brain, MemoryModuleType.LOOK_TARGET).map(BehaviorParity::tracker).orElse("-"));
        Optional<WalkTarget> walk = memory(brain, MemoryModuleType.WALK_TARGET);
        line.append(" walk=").append(walk.map(target -> tracker(target.getTarget()) + "/" + bits(target.getSpeedModifier()) + "/" + target.getCloseEnoughDist()).orElse("-"));
        line.append(" path=").append(brain.hasMemoryValue(MemoryModuleType.PATH));
        line.append(" cant=").append(memory(brain, MemoryModuleType.CANT_REACH_WALK_TARGET_SINCE).map(String::valueOf).orElse("-"));
        line.append(" gaze=").append(memory(brain, MemoryModuleType.GAZE_COOLDOWN_TICKS).map(String::valueOf).orElse("-"));
        line.append(" mobs=").append(memory(brain, MemoryModuleType.NEAREST_LIVING_ENTITIES).map(list -> ids(list)).orElse("-"));
        line.append(" players=").append(memory(brain, MemoryModuleType.NEAREST_PLAYERS).map(list -> ids(list)).orElse("-"));
        line.append(" seen=").append(memory(brain, MemoryModuleType.NEAREST_VISIBLE_PLAYER).map(player -> String.valueOf(player.getId())).orElse("-"));
        line.append(" prey=").append(memory(brain, MemoryModuleType.NEAREST_VISIBLE_ATTACKABLE_PLAYER).map(player -> String.valueOf(player.getId())).orElse("-"));
        line.append(" panic=").append(brain.hasMemoryValue(MemoryModuleType.IS_PANICKING));
        line.append(" breed=").append(memory(brain, MemoryModuleType.BREED_TARGET).map(target -> String.valueOf(target.getId())).orElse("-"));
        line.append(" tempt=").append(memory(brain, MemoryModuleType.TEMPTING_PLAYER).map(player -> String.valueOf(player.getId())).orElse("-"));
        line.append(" cool=").append(memory(brain, MemoryModuleType.TEMPTATION_COOLDOWN_TICKS).map(String::valueOf).orElse("-"));
        line.append(" attack=").append(memory(brain, MemoryModuleType.ATTACK_TARGET).map(target -> String.valueOf(target.getId())).orElse("-"));
        line.append(" cooling=").append(memory(brain, MemoryModuleType.ATTACK_COOLING_DOWN).isPresent());
        line.append(" pacified=").append(memory(brain, MemoryModuleType.PACIFIED).isPresent());
        line.append(" avoid=").append(memory(brain, MemoryModuleType.AVOID_TARGET).map(target -> String.valueOf(target.getId())).orElse("-"));
        line.append(" adult=").append(memory(brain, MemoryModuleType.NEAREST_VISIBLE_ADULT).map(adult -> String.valueOf(adult.getId())).orElse("-"));
        line.append(" water=").append(memory(brain, MemoryModuleType.IS_IN_WATER).isPresent());
        line.append(" hostile=").append(memory(brain, MemoryModuleType.NEAREST_HOSTILE).map(hostile -> String.valueOf(hostile.getId())).orElse("-"));
        line.append(" babies=").append(memory(brain, MemoryModuleType.VISIBLE_VILLAGER_BABIES).map(list -> ids(list)).orElse("-"));
        line.append(" golem=").append(memory(brain, MemoryModuleType.GOLEM_DETECTED_RECENTLY).isPresent());
        return line.toString();
    }

    static String ids(List<? extends Entity> entities) {
        List<String> ids = new ArrayList<>();
        for (Entity entity : entities) {
            ids.add(String.valueOf(entity.getId()));
        }
        return String.join(",", ids);
    }

    static void change(RandomSource script, HarnessPig mob, Brain<HarnessPig> brain, HarnessPig[] pigs, Watcher[] players) {
        switch (script.nextInt(14)) {
            case 0 -> mob.floating = script.nextInt(4) == 0;
            case 1 -> pigs[script.nextInt(3)].alive = script.nextInt(5) != 0;
            case 2, 3 -> {
                Watcher watcher = players[script.nextInt(2)];
                watcher.moveTo(watcher.getX() + offset(script, 4.0), 0.0, watcher.getZ() + offset(script, 4.0));
            }
            case 4 -> players[script.nextInt(2)].spectator = script.nextInt(4) == 0;
            case 5 -> players[script.nextInt(2)].visibility = script.nextBoolean() ? 1.0 : 0.3;
            case 6 -> {
                HarnessPig pig = pigs[script.nextInt(3)];
                pig.moveTo(pig.getX() + offset(script, 3.0), 0.0, pig.getZ() + offset(script, 3.0));
            }
            case 7 -> mob.navigation.unreachable = !script.nextBoolean();
            case 8 -> brain.setMemory(MemoryModuleType.GAZE_COOLDOWN_TICKS, script.nextInt(40));
            case 9 -> brain.setMemory(MemoryModuleType.WALK_TARGET, new WalkTarget(new BlockPos(script.nextInt(21) - 10, 0, script.nextInt(21) - 10), 0.7F, script.nextInt(3)));
            case 10 -> brain.setMemory(MemoryModuleType.LOOK_TARGET, new BlockPosTracker(new BlockPos(script.nextInt(21) - 10, 1, script.nextInt(21) - 10)));
            default -> {
            }
        }
    }

    static void run(PrintStream out, long seed, int ticks, String mode) throws ReflectiveOperationException {
        RandomSource script = RandomSource.create(seed);
        MobShell.Shell level = MobShell.level(true);
        MobShell.set(level, net.minecraft.world.level.Level.class, "random", RandomSource.create(seed + 2));
        HarnessPig mob = MobShell.mob(level, seed + 1, 7);
        MobShell.set(mob, Entity.class, "type", EntityTypes.PIG);
        MobShell.set(mob, Entity.class, "passengers", ImmutableList.of());
        mob.navigation.script = script;
        mob.navigation.reportsPath = true;
        mob.ground = true;
        mob.followRange = 35.0;
        mob.setYRot(angle(script));
        mob.yHeadRot = angle(script);
        mob.yBodyRot = angle(script);
        HarnessPig[] pigs = new HarnessPig[3];
        for (int index = 0; index < pigs.length; index++) {
            HarnessPig pig = MobShell.mob(level, seed + 2 + index, 10 + index);
            MobShell.set(pig, Entity.class, "type", EntityTypes.PIG);
            MobShell.set(pig, LivingEntity.class, "brain", new Brain<>());
            pig.moveTo(offset(script, 12.0), 0.0, offset(script, 12.0));
            pigs[index] = pig;
        }
        Watcher[] players = new Watcher[2];
        for (int index = 0; index < players.length; index++) {
            Watcher watcher = Watcher.create(level, 20 + index);
            watcher.moveTo(offset(script, 20.0), 0.0, offset(script, 20.0));
            level.entities.add(watcher);
            players[index] = watcher;
        }
        Brain<HarnessPig> brain = switch (mode) {
            case "animal" -> animalBrain(script, mob);
            case "combat" -> combatBrain(script, mob);
            case "village" -> villageBrain(script, mob);
            default -> brain(script, mob);
        };
        if (mode.equals("village")) {
            MobShell.set(pigs[0], Entity.class, "type", EntityTypes.ZOMBIE);
            MobShell.set(pigs[1], Entity.class, "type", EntityTypes.VILLAGER);
            MobShell.set(pigs[2], Entity.class, "type", EntityTypes.IRON_GOLEM);
            mob.setPathfindingMalus(PathType.WATER, 0.0F);
            mob.setPathfindingMalus(PathType.WATER_BORDER, 0.0F);
        }
        MobShell.set(mob, LivingEntity.class, "brain", brain);
        mob.brainy = true;
        BodyRotationControl body = new BodyRotationControl(mob);
        double x = 0.5;
        double z = 0.5;
        for (int tick = 0; tick < ticks; tick++) {
            level.time = tick;
            switch (mode) {
                case "animal" -> changeAnimals(script, mob, brain, pigs, players);
                case "combat" -> changeFights(script, mob, brain, level, players);
                case "village" -> changeVillage(script, mob, brain, level, pigs, players);
                default -> change(script, mob, brain, pigs, players);
            }
            mob.tickCount++;
            mob.xo = x;
            mob.yo = 0.0;
            mob.zo = z;
            mob.think();
            if (mob.zza != 0.0F) {
                x += offset(script, 0.3);
                z += offset(script, 0.3);
                mob.moveTo(x, 0.0, z);
            }
            body.clientTick();
            out.println(
                seed + " " + tick + " " + bits(mob.getYRot()) + " " + bits(mob.getXRot()) + " " + bits(mob.yHeadRot) + " " + bits(mob.yBodyRot) + " "
                    + bits(mob.getSpeed()) + " " + bits(mob.zza) + " " + mob.jumpingNow() + memories(brain) + " | " + String.join(";", mob.events)
            );
            mob.events.clear();
        }
    }
}
