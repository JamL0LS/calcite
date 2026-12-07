import java.io.PrintStream;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.SharedConstants;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.world.item.Items;
import net.minecraft.core.BlockPos;
import net.minecraft.server.Bootstrap;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.phys.Vec3;

public class BlazeGoalParity {
    static final String[] GOALS = {"attack", "restriction", "stroll", "lookAtPlayer", "lookAround"};
    static final String[] TARGETS = {"hurtBy", "player"};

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
        Items.FIRE_CHARGE.builtInRegistryHolder().bindComponents(DataComponentMap.EMPTY);
        try {
            for (int index = 1; index < args.length; index++) {
                run(out, Long.parseLong(args[index]), ticks);
            }
        } catch (Throwable error) {
            err.println("failure " + error.getClass().getName() + " " + error.getMessage());
            for (StackTraceElement frame : error.getStackTrace()) {
                err.println("  " + frame);
            }
            throw error;
        }
    }

    static void change(RandomSource script, MobShell.Shell level, HarnessBlaze mob, Watcher[] players) {
        switch (script.nextInt(20)) {
            case 0, 1, 2 -> {
                Watcher watcher = players[script.nextInt(2)];
                watcher.moveTo(watcher.getX() + offset(script, 5.0), script.nextInt(8) * 0.5, watcher.getZ() + offset(script, 5.0));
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
            case 9 -> mob.setSilent(script.nextInt(3) == 0);
            case 10 -> {
                if (script.nextInt(3) == 0) {
                    mob.clearHome();
                } else {
                    mob.setHomeTo(new BlockPos(script.nextInt(31) - 15, 0, script.nextInt(31) - 15), 2 + script.nextInt(6));
                }
            }
            case 11 -> mob.setDeltaMovement(Vec3.ZERO);
            case 12 -> mob.ground = script.nextBoolean();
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
        HarnessBlaze mob = HarnessBlaze.create(level, seed + 1, 7, script);
        mob.ground = true;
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
            if (mob.zza != 0.0F) {
                x += offset(script, 0.3);
                z += offset(script, 0.3);
                mob.moveTo(x, 0.0, z);
            }
            body.clientTick();
            LivingEntity target = mob.getTarget();
            List<String> running = running(mob.goals(), GOALS);
            running.addAll(running(mob.targets(), TARGETS));
            Vec3 delta = mob.getDeltaMovement();
            out.println(
                seed + " " + tick + " " + bits(mob.getYRot()) + " " + bits(mob.getXRot()) + " " + bits(mob.yHeadRot) + " " + bits(mob.yBodyRot) + " "
                    + bits(mob.getSpeed()) + " " + bits(mob.zza) + " " + bits(mob.xxa) + " " + mob.jumpingNow() + " " + mob.idle() + " "
                    + (target == null ? -1 : target.getId()) + " " + mob.isOnFire() + " " + MobShell.bits(delta.y) + " " + String.join(",", running)
                    + " | " + String.join(";", mob.events)
            );
            mob.events.clear();
        }
    }
}
