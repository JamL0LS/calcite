import java.io.PrintStream;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.SharedConstants;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.server.Bootstrap;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;

public class GhastGoalParity {
    static final String[] GOALS = {"float", "look", "shoot"};
    static final String[] TARGETS = {"player"};
    static final double ALTITUDE = 40.0;
    static final double FLOOR = 30.0;
    static final double CEILING = 50.0;
    static final double DRAG = 0.9;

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
        Items.FIRE_CHARGE.builtInRegistryHolder().bindComponents(DataComponentMap.EMPTY);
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

    static void change(RandomSource script, MobShell.Shell level, Watcher[] players) {
        switch (script.nextInt(12)) {
            case 0, 1, 2, 3 -> {
                Watcher watcher = players[script.nextInt(2)];
                double x = watcher.getX() + offset(script, 6.0);
                double y = ALTITUDE + offset(script, 14.0);
                double z = watcher.getZ() + offset(script, 6.0);
                watcher.moveTo(x, y, z);
            }
            case 4 -> players[script.nextInt(2)].spectator = script.nextInt(6) == 0;
            case 5 -> {
                Watcher watcher = players[script.nextInt(2)];
                watcher.creative = script.nextInt(5) == 0;
                watcher.getAbilities().invulnerable = watcher.creative;
            }
            case 6 -> level.difficulty = script.nextInt(8) == 0 ? Difficulty.PEACEFUL : Difficulty.NORMAL;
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
        HarnessGhast mob = HarnessGhast.create(level, seed + 1, 7, script);
        double x = 0.5;
        double y = ALTITUDE;
        double z = 0.5;
        mob.moveTo(x, y, z);
        mob.setYRot(angle(script));
        mob.yHeadRot = angle(script);
        mob.yBodyRot = angle(script);
        Watcher[] players = new Watcher[2];
        for (int index = 0; index < players.length; index++) {
            Watcher watcher = Watcher.create(level, 20 + index);
            double startX = offset(script, 40.0);
            double startY = ALTITUDE + offset(script, 14.0);
            double startZ = offset(script, 40.0);
            watcher.moveTo(startX, startY, startZ);
            players[index] = watcher;
        }
        for (int tick = 0; tick < ticks; tick++) {
            change(script, level, players);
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
            if (y < FLOOR || y > CEILING) {
                y = ALTITUDE;
            }
            mob.moveTo(x, y, z);
            mob.setDeltaMovement(delta.scale(DRAG));
            LivingEntity target = mob.getTarget();
            List<String> running = running(mob.goals(), GOALS);
            running.addAll(running(mob.targets(), TARGETS));
            MoveControl<?> move = mob.move();
            Vec3 motion = mob.getDeltaMovement();
            out.println(
                seed + " " + tick + " " + bits(mob.getYRot()) + " " + bits(mob.getXRot()) + " " + bits(mob.yHeadRot) + " " + bits(mob.yBodyRot) + " "
                    + MobShell.bits(motion.x) + " " + MobShell.bits(motion.y) + " " + MobShell.bits(motion.z) + " " + MobShell.bits(x) + " "
                    + MobShell.bits(y) + " " + MobShell.bits(z) + " " + move.hasWanted() + " " + MobShell.bits(move.getWantedX()) + " "
                    + MobShell.bits(move.getWantedY()) + " " + MobShell.bits(move.getWantedZ()) + " " + (target == null ? -1 : target.getId()) + " "
                    + String.join(",", running) + " | " + String.join(";", mob.events)
            );
            mob.events.clear();
        }
    }
}
