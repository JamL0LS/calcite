import java.io.PrintStream;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.phys.Vec3;

public class FishGoalParity {
    static final String[] LABELS = {"panic", "avoidPlayer", "swim", "followLeader"};
    static final int SCHOOL = 9;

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

    static void change(RandomSource script, HarnessCod mob, HarnessCod[] others, Watcher[] players) {
        switch (script.nextInt(16)) {
            case 0 -> mob.panic = script.nextInt(6) == 0;
            case 1 -> mob.water = script.nextInt(4) != 0;
            case 2 -> mob.eyeWater = script.nextInt(4) != 0;
            case 3 -> others[script.nextInt(others.length)].alive = script.nextInt(5) != 0;
            case 4 -> {
                Watcher watcher = players[script.nextInt(2)];
                watcher.moveTo(watcher.getX() + offset(script, 6.0), watcher.getY(), watcher.getZ() + offset(script, 6.0));
            }
            case 5 -> players[script.nextInt(2)].spectator = script.nextInt(4) == 0;
            case 6 -> {
                Watcher watcher = players[script.nextInt(2)];
                watcher.creative = script.nextInt(3) == 0;
                watcher.getAbilities().invulnerable = watcher.creative;
            }
            case 7, 8 -> {
                HarnessCod other = others[script.nextInt(others.length)];
                other.moveTo(other.getX() + offset(script, 4.0), other.getY() + offset(script, 1.0), other.getZ() + offset(script, 4.0));
            }
            case 9 -> {
                HarnessCod follower = others[script.nextInt(others.length)];
                HarnessCod leader = others[script.nextInt(others.length)];
                if (follower != leader && !follower.isFollower()) {
                    follower.startFollowing(leader);
                }
            }
            case 10 -> {
                HarnessCod follower = others[script.nextInt(others.length)];
                if (follower.isFollower()) {
                    follower.stopFollowing();
                }
            }
            case 11 -> mob.setDeltaMovement(Vec3.ZERO);
            case 12 -> mob.setNoActionTime(0);
            default -> {
            }
        }
    }

    static void run(PrintStream out, long seed, int ticks) {
        RandomSource script = RandomSource.create(seed);
        MobShell.Shell level = MobShell.level(false);
        level.flooded = true;
        HarnessCod mob = HarnessCod.create(level, seed + 1, 7);
        mob.navigation.script = script;
        mob.water = true;
        mob.eyeWater = true;
        mob.setYRot(angle(script));
        mob.yHeadRot = angle(script);
        mob.yBodyRot = angle(script);
        HarnessCod[] others = new HarnessCod[SCHOOL];
        for (int index = 0; index < others.length; index++) {
            HarnessCod other = HarnessCod.create(level, seed + 2 + index, 10 + index);
            other.moveTo(offset(script, 14.0), 1.0 + script.nextInt(4), offset(script, 14.0));
            others[index] = other;
        }
        Watcher[] players = new Watcher[2];
        for (int index = 0; index < players.length; index++) {
            Watcher watcher = Watcher.create(level, 20 + index);
            watcher.moveTo(offset(script, 20.0), 2.0, offset(script, 20.0));
            players[index] = watcher;
            level.entities.add(watcher);
        }
        mob.install();
        mob.events.clear();
        GoalSelector goals = mob.goals();
        BodyRotationControl body = new BodyRotationControl(mob);
        double x = 0.5;
        double y = 2.0;
        double z = 0.5;
        for (int tick = 0; tick < ticks; tick++) {
            change(script, mob, others, players);
            mob.tickCount++;
            mob.xo = x;
            mob.yo = y;
            mob.zo = z;
            mob.think();
            if (mob.getSpeed() != 0.0F) {
                if (mob.navigation.navigating) {
                    x += (mob.navigation.target.x - x) * 0.25;
                    y += (mob.navigation.target.y - y) * 0.25;
                    z += (mob.navigation.target.z - z) * 0.25;
                }
                x += offset(script, 0.3);
                z += offset(script, 0.3);
                mob.moveTo(x, y, z);
            }
            body.clientTick();
            List<String> running = new ArrayList<>();
            int index = 0;
            for (WrappedGoal goal : goals.getAvailableGoals()) {
                if (goal.isRunning()) {
                    running.add(LABELS[index]);
                }
                index++;
            }
            List<String> school = new ArrayList<>();
            school.add(mob.leaderId() + ":" + mob.size());
            for (HarnessCod other : others) {
                school.add(other.leaderId() + ":" + other.size());
            }
            MoveControl<?> move = mob.move();
            Vec3 delta = mob.getDeltaMovement();
            out.println(
                seed + " " + tick + " " + bits(mob.getYRot()) + " " + bits(mob.getXRot()) + " " + bits(mob.yHeadRot) + " " + bits(mob.yBodyRot) + " "
                    + bits(mob.getSpeed()) + " " + bits(mob.zza) + " " + bits(mob.xxa) + " " + mob.jumpingNow() + " " + mob.idle() + " "
                    + MobShell.bits(move.getSpeedModifier()) + " " + move.hasWanted() + " " + MobShell.bits(delta.x) + " " + MobShell.bits(delta.y) + " "
                    + MobShell.bits(delta.z) + " " + String.join(",", school) + " " + String.join(",", running) + " | " + String.join(";", mob.events)
            );
            mob.events.clear();
        }
    }
}
