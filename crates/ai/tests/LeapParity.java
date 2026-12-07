import com.google.common.collect.ImmutableList;
import com.google.common.collect.ImmutableSet;
import com.mojang.datafixers.util.Pair;
import java.io.PrintStream;
import java.lang.reflect.Field;
import java.util.Collections;
import java.util.List;
import java.util.Optional;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.ActivityData;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.behavior.BehaviorControl;
import net.minecraft.world.entity.ai.behavior.CountDownCooldownTicks;
import net.minecraft.world.entity.ai.behavior.DoNothing;
import net.minecraft.world.entity.ai.behavior.LongJumpMidJump;
import net.minecraft.world.entity.ai.behavior.LongJumpToRandomPos;
import net.minecraft.world.entity.ai.behavior.LookAtTargetSink;
import net.minecraft.world.entity.ai.behavior.MoveToTargetSink;
import net.minecraft.world.entity.ai.behavior.PrepareRamNearestTarget;
import net.minecraft.world.entity.ai.behavior.RandomStroll;
import net.minecraft.world.entity.ai.behavior.RunOne;
import net.minecraft.world.entity.ai.behavior.SetEntityLookTargetSometimes;
import net.minecraft.world.entity.ai.behavior.SetWalkTargetFromLookTarget;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.entity.ai.sensing.SensorType;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import net.minecraft.world.entity.schedule.Activity;
import net.minecraft.world.phys.Vec3;

public class LeapParity {
    static final UniformInt TIME_BETWEEN_JUMPS = UniformInt.of(20, 60);
    static final TargetingConditions RAM_TARGETING = TargetingConditions.forCombat().selector((target, level) -> target.getType() == EntityTypes.PIG);

    public static void main(String[] args) throws Exception {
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

    static void seedShuffle(long seed) throws ReflectiveOperationException {
        Field field = Collections.class.getDeclaredField("r");
        MobShell.UNSAFE.putObject(MobShell.UNSAFE.staticFieldBase(field), MobShell.UNSAFE.staticFieldOffset(field), new java.util.Random(seed));
    }

    static Brain<HarnessPig> brain(RandomSource script, HarnessPig mob) throws ReflectiveOperationException {
        RunOne<HarnessPig> strolling = new RunOne<>(
            ImmutableList.of(Pair.of(RandomStroll.stroll(1.0F), 2), Pair.of(SetWalkTargetFromLookTarget.create(1.0F, 3), 2), Pair.of(new DoNothing(30, 60), 1))
        );
        BehaviorParity.reseed(script, strolling);
        ImmutableList<BehaviorControl<? super HarnessPig>> core = ImmutableList.of(
            new LookAtTargetSink(45, 90),
            new MoveToTargetSink(),
            new CountDownCooldownTicks(MemoryModuleType.LONG_JUMP_COOLDOWN_TICKS),
            new CountDownCooldownTicks(MemoryModuleType.RAM_COOLDOWN_TICKS)
        );
        ImmutableList<Pair<Integer, ? extends BehaviorControl<? super HarnessPig>>> idle = ImmutableList.of(
            Pair.of(0, SetEntityLookTargetSometimes.create(EntityTypes.PLAYER, 6.0F, UniformInt.of(30, 60))),
            Pair.of(3, strolling)
        );
        ImmutableList<Pair<Integer, ? extends BehaviorControl<? super HarnessPig>>> jumping = ImmutableList.of(
            Pair.of(0, new LongJumpMidJump(TIME_BETWEEN_JUMPS, SoundEvents.GOAT_STEP)),
            Pair.of(1, new LongJumpToRandomPos<>(TIME_BETWEEN_JUMPS, 5, 5, 3.5714288F, body -> SoundEvents.GOAT_LONG_JUMP))
        );
        ImmutableList<Pair<Integer, ? extends BehaviorControl<? super HarnessPig>>> ramming = ImmutableList.of(
            Pair.of(1, new PrepareRamNearestTarget<HarnessPig>(body -> 30, 4, 7, 1.25F, RAM_TARGETING, 20, body -> SoundEvents.GOAT_PREPARE_RAM))
        );
        Brain.Provider<HarnessPig> provider = Brain.provider(
            List.of(SensorType.NEAREST_LIVING_ENTITIES, SensorType.NEAREST_PLAYERS),
            body -> List.of(
                ActivityData.create(Activity.CORE, 0, core),
                ActivityData.create(
                    Activity.IDLE,
                    idle,
                    ImmutableSet.of(
                        Pair.of(MemoryModuleType.RAM_COOLDOWN_TICKS, MemoryStatus.VALUE_PRESENT),
                        Pair.of(MemoryModuleType.LONG_JUMP_COOLDOWN_TICKS, MemoryStatus.VALUE_PRESENT)
                    )
                ),
                ActivityData.create(
                    Activity.LONG_JUMP,
                    jumping,
                    ImmutableSet.of(
                        Pair.of(MemoryModuleType.WALK_TARGET, MemoryStatus.VALUE_ABSENT),
                        Pair.of(MemoryModuleType.LONG_JUMP_COOLDOWN_TICKS, MemoryStatus.VALUE_ABSENT)
                    )
                ),
                ActivityData.create(Activity.RAM, ramming, ImmutableSet.of(Pair.of(MemoryModuleType.RAM_COOLDOWN_TICKS, MemoryStatus.VALUE_ABSENT)))
            )
        );
        return provider.makeBrain(mob, Brain.Packed.EMPTY);
    }

    static void change(RandomSource script, HarnessPig mob, Brain<HarnessPig> brain, HarnessPig[] pigs, Watcher[] players) {
        switch (script.nextInt(16)) {
            case 0 -> mob.ground = script.nextInt(3) != 0;
            case 1 -> mob.water = script.nextInt(6) == 0;
            case 2 -> {
                if (script.nextInt(3) == 0) {
                    brain.eraseMemory(MemoryModuleType.LONG_JUMP_COOLDOWN_TICKS);
                }
            }
            case 3 -> {
                if (script.nextInt(3) == 0) {
                    brain.eraseMemory(MemoryModuleType.RAM_COOLDOWN_TICKS);
                }
            }
            case 4 -> brain.eraseMemory(MemoryModuleType.RAM_TARGET);
            case 5, 6 -> {
                HarnessPig pig = pigs[script.nextInt(3)];
                pig.moveTo(mob.getX() + BehaviorParity.offset(script, 8.0), 0.0, mob.getZ() + BehaviorParity.offset(script, 8.0));
            }
            case 7 -> pigs[script.nextInt(3)].alive = script.nextInt(5) != 0;
            case 8 -> mob.navigation.unreachable = !script.nextBoolean();
            case 9 -> mob.jumpBoost = script.nextInt(3) == 0 ? 0.2F : 0.0F;
            case 10 -> mob.moveTo(mob.getX() + BehaviorParity.offset(script, 2.0), 0.0, mob.getZ() + BehaviorParity.offset(script, 2.0));
            case 11 -> brain.eraseMemory(MemoryModuleType.WALK_TARGET);
            case 12 -> {
                Watcher watcher = players[script.nextInt(2)];
                watcher.moveTo(watcher.getX() + BehaviorParity.offset(script, 4.0), 0.0, watcher.getZ() + BehaviorParity.offset(script, 4.0));
            }
            case 13 -> mob.age = script.nextInt(3) == 0 ? -24000 : 0;
            default -> {
            }
        }
    }

    static String vector(Vec3 vector) {
        return MobShell.bits(vector.x) + "," + MobShell.bits(vector.y) + "," + MobShell.bits(vector.z);
    }

    static <T> String memory(Brain<HarnessPig> brain, MemoryModuleType<T> type) {
        Optional<T> value = BehaviorParity.memory(brain, type);
        return value.map(held -> held instanceof Vec3 point ? vector(point) : String.valueOf(held)).orElse("-");
    }

    static String leaps(HarnessPig mob, Brain<HarnessPig> brain) {
        return " jumpcool=" + memory(brain, MemoryModuleType.LONG_JUMP_COOLDOWN_TICKS)
            + " mid=" + memory(brain, MemoryModuleType.LONG_JUMP_MID_JUMP)
            + " ramcool=" + memory(brain, MemoryModuleType.RAM_COOLDOWN_TICKS)
            + " ram=" + memory(brain, MemoryModuleType.RAM_TARGET)
            + " active=" + brain.getActiveNonCoreActivity().map(Activity::getName).orElse("-")
            + " delta=" + vector(mob.getDeltaMovement());
    }

    static void run(PrintStream out, long seed, int ticks) throws ReflectiveOperationException {
        RandomSource script = RandomSource.create(seed);
        seedShuffle(seed + 5);
        MobShell.Shell level = MobShell.level(true);
        MobShell.set(level, net.minecraft.world.level.Level.class, "random", RandomSource.create(seed + 2));
        HarnessPig mob = MobShell.mob(level, seed + 1, 7);
        MobShell.set(mob, Entity.class, "type", EntityTypes.PIG);
        MobShell.set(mob, Entity.class, "passengers", ImmutableList.of());
        MobShell.set(mob, Entity.class, "random", mob.random);
        mob.navigation.script = script;
        mob.navigation.reportsPath = true;
        mob.ground = true;
        mob.leaper = true;
        mob.followRange = 35.0;
        mob.setDeltaMovement(Vec3.ZERO);
        mob.setYRot(BehaviorParity.angle(script));
        mob.yHeadRot = BehaviorParity.angle(script);
        mob.yBodyRot = BehaviorParity.angle(script);
        HarnessPig[] pigs = new HarnessPig[3];
        for (int index = 0; index < pigs.length; index++) {
            HarnessPig pig = MobShell.mob(level, seed + 2 + index, 10 + index);
            MobShell.set(pig, Entity.class, "type", EntityTypes.PIG);
            MobShell.set(pig, LivingEntity.class, "brain", new Brain<>());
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
        Brain<HarnessPig> brain = brain(script, mob);
        MobShell.set(mob, LivingEntity.class, "brain", brain);
        mob.brainy = true;
        brain.setMemory(MemoryModuleType.LONG_JUMP_COOLDOWN_TICKS, script.nextInt(40));
        brain.setMemory(MemoryModuleType.RAM_COOLDOWN_TICKS, script.nextInt(40));
        BodyRotationControl body = new BodyRotationControl(mob);
        for (int tick = 0; tick < ticks; tick++) {
            level.time = tick;
            change(script, mob, brain, pigs, players);
            mob.tickCount++;
            mob.xo = mob.getX();
            mob.yo = mob.getY();
            mob.zo = mob.getZ();
            mob.think();
            brain.setActiveActivityToFirstValid(ImmutableList.of(Activity.RAM, Activity.LONG_JUMP, Activity.IDLE));
            if (mob.zza != 0.0F) {
                mob.moveTo(mob.getX() + BehaviorParity.offset(script, 0.3), 0.0, mob.getZ() + BehaviorParity.offset(script, 0.3));
            }
            body.clientTick();
            out.println(
                seed + " " + tick + " " + BehaviorParity.bits(mob.getYRot()) + " " + BehaviorParity.bits(mob.getXRot()) + " " + BehaviorParity.bits(mob.yHeadRot)
                    + " " + BehaviorParity.bits(mob.yBodyRot) + " " + BehaviorParity.bits(mob.getSpeed()) + " " + BehaviorParity.bits(mob.zza) + " "
                    + mob.jumpingNow() + BehaviorParity.memories(brain) + leaps(mob, brain) + " | " + String.join(";", mob.events)
            );
            mob.events.clear();
        }
    }
}
