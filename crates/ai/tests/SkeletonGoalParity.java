import java.io.PrintStream;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.goal.WrappedGoal;

public class SkeletonGoalParity {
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

    static void change(RandomSource script, MobShell.Shell level, HarnessSkeleton mob, Watcher[] players) {
        switch (script.nextInt(24)) {
            case 0, 1, 2 -> {
                Watcher watcher = players[script.nextInt(2)];
                watcher.moveTo(watcher.getX() + offset(script, 4.0), 0.0, watcher.getZ() + offset(script, 4.0));
            }
            case 3 -> players[script.nextInt(2)].spectator = script.nextInt(6) == 0;
            case 4 -> players[script.nextInt(2)].visibility = script.nextBoolean() ? 1.0 : 0.3;
            case 5 -> players[script.nextInt(2)].alive = script.nextInt(6) != 0;
            case 6 -> {
                mob.hurtBy = players[script.nextInt(2)];
                mob.hurtByTime = mob.tickCount;
            }
            case 7 -> {
                Watcher watcher = players[script.nextInt(2)];
                watcher.creative = script.nextInt(5) == 0;
                watcher.getAbilities().invulnerable = watcher.creative;
            }
            case 8 -> level.difficulty = script.nextInt(8) == 0 ? Difficulty.PEACEFUL : Difficulty.NORMAL;
            case 9 -> {
                mob.bow = script.nextInt(4) != 0;
                mob.reassessWeaponGoal();
            }
            case 10 -> level.difficulty = script.nextBoolean() ? Difficulty.HARD : Difficulty.NORMAL;
            case 11 -> mob.fire = script.nextInt(3) == 0;
            case 12 -> level.dark = script.nextInt(3) == 0;
            case 13 -> mob.helmet = script.nextInt(4) == 0;
            default -> {
            }
        }
    }

    static List<String> running(HarnessSkeleton mob, GoalSelector selector) {
        List<String> running = new ArrayList<>();
        for (WrappedGoal goal : selector.getAvailableGoals()) {
            if (goal.isRunning()) {
                running.add(mob.label(goal.getGoal()));
            }
        }
        return running;
    }

    static void run(PrintStream out, long seed, int ticks) {
        RandomSource script = RandomSource.create(seed);
        MobShell.Shell level = MobShell.level(true);
        level.difficulty = Difficulty.NORMAL;
        HarnessSkeleton mob = HarnessSkeleton.create(level, seed + 1, 7, script);
        mob.ground = true;
        mob.bow = true;
        mob.reassessWeaponGoal();
        mob.setYRot(angle(script));
        mob.yHeadRot = angle(script);
        mob.yBodyRot = angle(script);
        Watcher[] players = new Watcher[2];
        for (int index = 0; index < players.length; index++) {
            Watcher watcher = Watcher.create(level, 20 + index);
            watcher.moveTo(offset(script, 24.0), 0.0, offset(script, 24.0));
            players[index] = watcher;
        }
        BodyRotationControl body = new BodyRotationControl(mob);
        double x = 0.5;
        double z = 0.5;
        for (int tick = 0; tick < ticks; tick++) {
            change(script, level, mob, players);
            level.time++;
            mob.tickCount++;
            mob.xo = x;
            mob.yo = 0.0;
            mob.zo = z;
            mob.think();
            if (mob.zza != 0.0F || mob.xxa != 0.0F) {
                x += offset(script, 0.3);
                z += offset(script, 0.3);
                mob.moveTo(x, 0.0, z);
            }
            body.clientTick();
            LivingEntity target = mob.getTarget();
            List<String> running = running(mob, mob.goals());
            running.addAll(running(mob, mob.targets()));
            out.println(
                seed + " " + tick + " " + bits(mob.getYRot()) + " " + bits(mob.getXRot()) + " " + bits(mob.yHeadRot) + " " + bits(mob.yBodyRot) + " "
                    + bits(mob.getSpeed()) + " " + bits(mob.zza) + " " + bits(mob.xxa) + " " + mob.jumpingNow() + " " + mob.idle() + " "
                    + (target == null ? -1 : target.getId()) + " " + mob.goals().getAvailableGoals().size() + " " + String.join(",", running) + " | "
                    + String.join(";", mob.events)
            );
            mob.events.clear();
        }
    }
}
