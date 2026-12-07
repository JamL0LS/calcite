import java.io.PrintStream;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.phys.Vec3;

public class PhantomGoalParity {
    static final String[] GOALS = {"strategy", "sweep", "circle"};
    static final String[] TARGETS = {"player"};
    static final double START_HEIGHT = 20.0;
    static final double LEDGE = 3.0;
    static final double FAR_SQR = 196.0;
    static final double RETURN_SPREAD = 16.0;
    static final double STEP_SPREAD = 2.0;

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
        PrintStream err = System.err;
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        int ticks = Integer.parseInt(args[0]);
        try {
            for (int index = 1; index < args.length; index++) {
                run(out, Long.parseLong(args[index]), ticks);
            }
        } catch (Throwable error) {
            err.println("failure " + error);
            for (StackTraceElement frame : error.getStackTrace()) {
                err.println("  " + frame);
            }
            throw error;
        }
    }

    static void change(RandomSource script, MobShell.Shell level, HarnessPhantom mob, HarnessPhantom.Hisser cat, Watcher[] players) {
        mob.horizontalCollision = false;
        mob.hurtRecently = false;
        switch (script.nextInt(16)) {
            case 0, 1 -> {
                Watcher watcher = players[script.nextInt(2)];
                double dx = watcher.getX() - mob.getX();
                double dz = watcher.getZ() - mob.getZ();
                boolean far = dx * dx + dz * dz > FAR_SQR;
                double spread = far ? RETURN_SPREAD : STEP_SPREAD;
                double x = (far ? mob.getX() : watcher.getX()) + offset(script, spread);
                double y = script.nextInt(3) == 0 ? LEDGE : 0.0;
                double z = (far ? mob.getZ() : watcher.getZ()) + offset(script, spread);
                watcher.moveTo(x, y, z);
            }
            case 4 -> players[script.nextInt(2)].spectator = script.nextInt(6) == 0;
            case 5 -> {
                Watcher watcher = players[script.nextInt(2)];
                watcher.creative = script.nextInt(5) == 0;
                watcher.getAbilities().invulnerable = watcher.creative;
            }
            case 6 -> level.difficulty = script.nextInt(8) == 0 ? Difficulty.PEACEFUL : Difficulty.NORMAL;
            case 7 -> mob.horizontalCollision = script.nextInt(6) == 0;
            case 8 -> mob.hurtRecently = script.nextInt(6) == 0;
            case 9 -> cat.alive = script.nextInt(8) == 0;
            case 10 -> players[script.nextInt(2)].visibility = script.nextBoolean() ? 1.0 : 0.3;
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
        HarnessPhantom mob = HarnessPhantom.create(level, seed + 1, 7, script);
        double x = 0.5;
        double y = START_HEIGHT;
        double z = 0.5;
        mob.moveTo(x, y, z);
        mob.setYRot(angle(script));
        Watcher[] players = new Watcher[2];
        for (int index = 0; index < players.length; index++) {
            Watcher watcher = Watcher.create(level, 20 + index);
            double startX = offset(script, 20.0);
            double startZ = offset(script, 20.0);
            watcher.moveTo(startX, 0.0, startZ);
            players[index] = watcher;
        }
        HarnessPhantom.Hisser cat = HarnessPhantom.Hisser.create();
        cat.moveTo(x, y, z);
        level.entities.add(cat);
        for (int tick = 0; tick < ticks; tick++) {
            change(script, level, mob, cat, players);
            level.time++;
            mob.tickCount++;
            mob.xo = x;
            mob.yo = y;
            mob.zo = z;
            mob.think();
            Vec3 delta = mob.getDeltaMovement();
            x += delta.x;
            y += delta.y;
            z += delta.z;
            mob.moveTo(x, y, z);
            cat.moveTo(x, y, z);
            LivingEntity target = mob.getTarget();
            List<String> running = running(mob.goals(), GOALS);
            running.addAll(running(mob.targets(), TARGETS));
            Vec3 goal = mob.moveTarget();
            out.println(
                seed + " " + tick + " " + bits(mob.getYRot()) + " " + bits(mob.getXRot()) + " " + bits(mob.yBodyRot) + " " + MobShell.bits(delta.x) + " "
                    + MobShell.bits(delta.y) + " " + MobShell.bits(delta.z) + " " + MobShell.bits(x) + " " + MobShell.bits(y) + " " + MobShell.bits(z) + " "
                    + mob.phase() + " " + mob.anchor() + " " + MobShell.bits(goal.x) + " " + MobShell.bits(goal.y) + " " + MobShell.bits(goal.z) + " "
                    + (target == null ? -1 : target.getId()) + " " + String.join(",", running) + " | " + String.join(";", mob.events)
            );
            mob.events.clear();
        }
    }
}
