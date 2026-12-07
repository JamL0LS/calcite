import java.io.PrintStream;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityReference;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.level.gamerules.GameRules;

public class PolarBearGoalParity {
    static final String[] GOALS = {"float", "melee", "panic", "followParent", "stroll", "lookAtPlayer", "lookAround"};
    static final String[] TARGETS = {"hurtBy", "defendCubs", "angry", "fox", "reset"};
    static final int CUB_AGE = -24000;

    static String bits(float value) {
        return Integer.toString(Float.floatToRawIntBits(value));
    }

    static float angle(RandomSource script) {
        return (script.nextFloat() - 0.5F) * 720.0F;
    }

    static double offset(RandomSource script, double spread) {
        return (script.nextDouble() - 0.5) * spread;
    }

    public static void main(String[] args) {
        PrintStream out = System.out;
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        int ticks = Integer.parseInt(args[0]);
        for (int index = 1; index < args.length; index++) {
            run(out, Long.parseLong(args[index]), ticks);
        }
    }

    static void change(RandomSource script, MobShell.Shell level, HarnessPolarBear mob, HarnessPolarBear[] others, Watcher[] players) {
        switch (script.nextInt(20)) {
            case 0, 1, 2 -> {
                Watcher watcher = players[script.nextInt(2)];
                watcher.moveTo(watcher.getX() + offset(script, 4.0), 0.0, watcher.getZ() + offset(script, 4.0));
            }
            case 3 -> players[script.nextInt(2)].spectator = script.nextInt(6) == 0;
            case 4 -> {
                Watcher watcher = players[script.nextInt(2)];
                watcher.creative = script.nextInt(5) == 0;
                watcher.getAbilities().invulnerable = watcher.creative;
            }
            case 5 -> {
                HarnessPolarBear other = others[script.nextInt(2)];
                other.moveTo(other.getX() + offset(script, 3.0), 0.0, other.getZ() + offset(script, 3.0));
            }
            case 6 -> others[script.nextInt(2)].age = script.nextBoolean() ? CUB_AGE : 0;
            case 7 -> mob.age = script.nextInt(3) == 0 ? CUB_AGE : 0;
            case 8 -> mob.setLastHurtByMob(players[script.nextInt(2)]);
            case 9 -> level.getGameRules().set(GameRules.UNIVERSAL_ANGER, script.nextInt(4) == 0, null);
            case 10 -> {
                mob.angerEnd = script.nextBoolean() ? level.time + script.nextInt(200) : -1L;
                int target = script.nextInt(3);
                mob.setPersistentAngerTarget(target == 2 ? null : EntityReference.of((LivingEntity) players[target]));
            }
            case 11 -> mob.ground = script.nextInt(6) != 0;
            case 12 -> mob.water = script.nextInt(8) == 0;
            case 13 -> level.difficulty = script.nextInt(8) == 0 ? Difficulty.PEACEFUL : Difficulty.NORMAL;
            case 14 -> mob.panic = script.nextInt(6) == 0;
            default -> {
            }
        }
    }

    static List<String> running(GoalSelector selector, String[] labels) {
        List<String> running = new ArrayList<>();
        int index = 0;
        for (WrappedGoal goal : selector.getAvailableGoals()) {
            if (goal.isRunning()) {
                running.add(labels[index]);
            }
            index++;
        }
        return running;
    }

    static void run(PrintStream out, long seed, int ticks) {
        RandomSource script = RandomSource.create(seed);
        MobShell.Shell level = MobShell.level(true);
        HarnessPolarBear mob = HarnessPolarBear.create(level, seed + 1, 7, script);
        mob.ground = true;
        mob.setYRot(angle(script));
        mob.yHeadRot = angle(script);
        mob.yBodyRot = angle(script);
        Watcher[] players = new Watcher[2];
        for (int index = 0; index < players.length; index++) {
            Watcher watcher = Watcher.create(level, 20 + index);
            MobShell.set(watcher, Entity.class, "uuid", new UUID(0L, 20 + index));
            watcher.moveTo(offset(script, 16.0), 0.0, offset(script, 16.0));
            players[index] = watcher;
        }
        HarnessPolarBear[] others = new HarnessPolarBear[2];
        for (int index = 0; index < others.length; index++) {
            HarnessPolarBear other = HarnessPolarBear.create(level, seed + 2 + index, 10 + index, script);
            other.moveTo(offset(script, 12.0), 0.0, offset(script, 12.0));
            other.age = index == 1 ? CUB_AGE : 0;
            others[index] = other;
        }
        BodyRotationControl body = new BodyRotationControl(mob);
        double x = 0.5;
        double z = 0.5;
        for (int tick = 0; tick < ticks; tick++) {
            change(script, level, mob, others, players);
            level.time++;
            mob.tickCount++;
            mob.xo = x;
            mob.yo = 0.0;
            mob.zo = z;
            mob.think();
            if (mob.zza != 0.0F) {
                if (mob.navigation.navigating) {
                    x += (mob.navigation.target.x - x) * 0.25;
                    z += (mob.navigation.target.z - z) * 0.25;
                }
                x += offset(script, 0.3);
                z += offset(script, 0.3);
                mob.moveTo(x, 0.0, z);
            }
            body.clientTick();
            LivingEntity target = mob.getTarget();
            List<String> running = running(mob.goals(), GOALS);
            running.addAll(running(mob.targets(), TARGETS));
            out.println(
                seed + " " + tick + " " + bits(mob.getYRot()) + " " + bits(mob.getXRot()) + " " + bits(mob.yHeadRot) + " " + bits(mob.yBodyRot) + " "
                    + bits(mob.getSpeed()) + " " + bits(mob.zza) + " " + bits(mob.xxa) + " " + mob.jumpingNow() + " " + mob.idle() + " "
                    + (target == null ? -1 : target.getId()) + " " + String.join(",", running) + " | " + String.join(";", mob.events)
            );
            mob.events.clear();
        }
    }
}
