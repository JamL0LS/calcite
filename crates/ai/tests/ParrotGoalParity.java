import java.io.PrintStream;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.goal.WrappedGoal;

public class ParrotGoalParity {
    static final String[] GOALS = {"float", "lookAtPlayer", "sit", "followOwner", "wander", "shoulder", "followMob"};
    static final double OWNER_SPREAD = 16.0;
    static final double OWNER_REACH_SQR = 132.25;
    static final int PIGS = 2;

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
            err.println("failure " + error.getClass().getName() + " " + error.getMessage());
            for (StackTraceElement frame : error.getStackTrace()) {
                err.println("  " + frame);
            }
            throw error;
        }
    }

    static void placeOwner(RandomSource script, HarnessParrot mob, Master master) {
        master.moveTo(mob.getX() + offset(script, OWNER_SPREAD), 0.0, mob.getZ() + offset(script, OWNER_SPREAD));
    }

    static void change(RandomSource script, HarnessParrot mob, Watcher[] players, Master master, HarnessPig[] pigs) {
        switch (script.nextInt(22)) {
            case 0, 1, 2 -> {
                Watcher watcher = players[script.nextInt(2)];
                watcher.moveTo(watcher.getX() + offset(script, 4.0), 0.0, watcher.getZ() + offset(script, 4.0));
            }
            case 3 -> players[script.nextInt(2)].spectator = script.nextInt(6) == 0;
            case 4 -> placeOwner(script, mob, master);
            case 5 -> {
                mob.tame = script.nextInt(3) != 0;
                mob.owner = mob.tame ? master : null;
            }
            case 6 -> mob.setOrderedToSit(script.nextInt(3) == 0);
            case 7 -> mob.ground = script.nextInt(4) != 0;
            case 8 -> mob.water = script.nextInt(8) == 0;
            case 9 -> mob.leashed = script.nextInt(6) == 0;
            case 10 -> master.spectator = script.nextInt(8) == 0;
            case 11 -> master.getAbilities().flying = script.nextInt(4) == 0;
            case 12 -> master.wet = script.nextInt(5) == 0;
            case 13 -> master.isInPowderSnow = script.nextInt(6) == 0;
            case 14 -> mob.shoulderReady = script.nextInt(3) != 0;
            case 15 -> mob.shoulderAccepts = script.nextBoolean();
            case 16 -> {
                HarnessPig pig = pigs[script.nextInt(PIGS)];
                pig.moveTo(mob.getX() + offset(script, 12.0), 0.0, mob.getZ() + offset(script, 12.0));
            }
            case 17 -> pigs[script.nextInt(PIGS)].invisible = script.nextInt(4) == 0;
            case 18 -> {
                HarnessPig pig = pigs[script.nextInt(PIGS)];
                if (script.nextBoolean()) {
                    pig.look().setLookAt(mob.getX(), mob.getY(), mob.getZ());
                } else {
                    pig.look().setLookAt(pig.getX(), 0.0, pig.getZ());
                }
            }
            case 19 -> mob.setNoActionTime(0);
            case 20 -> master.moveTo(mob.getX() + offset(script, 0.6), 0.0, mob.getZ() + offset(script, 0.6));
            default -> {
            }
        }
        if (mob.distanceToSqr(master) >= OWNER_REACH_SQR) {
            placeOwner(script, mob, master);
        }
    }

    static List<String> running(GoalSelector selector) {
        List<String> running = new ArrayList<>();
        int index = 0;
        for (WrappedGoal goal : selector.getAvailableGoals()) {
            if (goal.isRunning()) {
                running.add(GOALS[index]);
            }
            index++;
        }
        return running;
    }

    static void run(PrintStream out, long seed, int ticks) {
        RandomSource script = RandomSource.create(seed);
        MobShell.Shell level = MobShell.level(true);
        HarnessParrot mob = HarnessParrot.create(level, seed + 1, 7, script);
        mob.ground = true;
        mob.tame = true;
        mob.setYRot(angle(script));
        mob.yHeadRot = angle(script);
        mob.yBodyRot = angle(script);
        mob.setXRot((script.nextFloat() - 0.5F) * 60.0F);
        Watcher[] players = new Watcher[2];
        for (int index = 0; index < players.length; index++) {
            Watcher watcher = Watcher.create(level, 20 + index);
            watcher.moveTo(offset(script, 24.0), 0.0, offset(script, 24.0));
            players[index] = watcher;
        }
        Master master = Master.create(level, 30);
        placeOwner(script, mob, master);
        mob.owner = master;
        HarnessPig[] pigs = new HarnessPig[PIGS];
        for (int index = 0; index < PIGS; index++) {
            pigs[index] = MobShell.mob(level, seed + 10 + index, 40 + index);
            pigs[index].moveTo(offset(script, 12.0), 0.0, offset(script, 12.0));
        }
        HarnessParrot decoy = HarnessParrot.create(level, seed + 20, 45, script);
        decoy.moveTo(offset(script, 6.0), 0.0, offset(script, 6.0));
        mob.install();
        BodyRotationControl body = new BodyRotationControl(mob);
        double x = 0.5;
        double z = 0.5;
        for (int tick = 0; tick < ticks; tick++) {
            change(script, mob, players, master, pigs);
            level.time++;
            mob.tickCount++;
            mob.xo = x;
            mob.yo = 0.0;
            mob.zo = z;
            mob.xRotO = mob.getXRot();
            mob.yHeadRotO = mob.yHeadRot;
            mob.think();
            if (mob.zza != 0.0F) {
                x += offset(script, 0.3);
                z += offset(script, 0.3);
                mob.moveTo(x, 0.0, z);
            }
            body.clientTick();
            out.println(
                seed + " " + tick + " " + bits(mob.getYRot()) + " " + bits(mob.getXRot()) + " " + bits(mob.yHeadRot) + " " + bits(mob.yBodyRot) + " "
                    + bits(mob.getSpeed()) + " " + bits(mob.zza) + " " + bits(mob.xxa) + " " + bits(mob.yya) + " " + mob.jumpingNow() + " " + mob.idle() + " "
                    + mob.weightless + " " + bits(mob.waterMalus) + " " + String.join(",", running(mob.goals())) + " | " + String.join(";", mob.events)
            );
            mob.events.clear();
        }
    }
}
