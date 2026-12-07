import java.io.PrintStream;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.ai.goal.CatLieOnBlockGoal;
import net.minecraft.world.entity.ai.goal.CatSitOnBlockGoal;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.player.Player;

public class CatGoalParity {
    static final String[] GOALS = {"sit", "lie", "stroll", "lookAtPlayer"};
    static final String[] TARGETS = {};
    static boolean blocked;

    static boolean sitSpot(BlockPos pos) {
        return !blocked && Math.floorMod(pos.getX() * 3 + pos.getZ() * 5 + pos.getY(), 13) == 0;
    }

    static boolean lieSpot(BlockPos pos) {
        return !blocked && Math.floorMod(pos.getX() * 5 + pos.getZ() * 3 + pos.getY() * 2, 17) == 0;
    }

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

    static void change(RandomSource script, HarnessCat mob, Watcher[] players) {
        switch (script.nextInt(24)) {
            case 0, 1 -> {
                Watcher watcher = players[script.nextInt(2)];
                watcher.moveTo(watcher.getX() + offset(script, 5.0), 0.0, watcher.getZ() + offset(script, 5.0));
            }
            case 2 -> mob.tame = script.nextInt(5) != 0;
            case 3 -> mob.setOrderedToSit(script.nextInt(6) == 0);
            case 4 -> mob.lying = script.nextInt(4) == 0;
            case 5 -> blocked = script.nextInt(5) == 0;
            case 6 -> mob.setNoActionTime(0);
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
        blocked = false;
        MobShell.Shell level = MobShell.level(true);
        HarnessCat mob = HarnessCat.create(level, seed + 1, 7, script);
        mob.tame = true;
        mob.goals().addGoal(7, new CatSitOnBlockGoal(mob, 0.8) {
            @Override
            protected boolean isValidTarget(LevelReader reader, BlockPos pos) {
                return sitSpot(pos);
            }
        });
        mob.goals().addGoal(5, new CatLieOnBlockGoal(mob, 1.1, 8) {
            @Override
            protected boolean isValidTarget(LevelReader reader, BlockPos pos) {
                return lieSpot(pos);
            }
        });
        mob.goals().addGoal(11, new WaterAvoidingRandomStrollGoal(mob, 0.8, 1.0000001E-5F));
        mob.goals().addGoal(12, new LookAtPlayerGoal(mob, Player.class, 10.0F));
        mob.setYRot(angle(script));
        mob.yHeadRot = angle(script);
        mob.yBodyRot = angle(script);
        Watcher[] players = new Watcher[2];
        for (int index = 0; index < players.length; index++) {
            Watcher watcher = Watcher.create(level, 20 + index);
            watcher.moveTo(offset(script, 16.0), 0.0, offset(script, 16.0));
            players[index] = watcher;
        }
        BodyRotationControl body = new BodyRotationControl(mob);
        double x = 0.5;
        double z = 0.5;
        for (int tick = 0; tick < ticks; tick++) {
            change(script, mob, players);
            if (mob.navigation.navigating && script.nextInt(6) == 0) {
                x = mob.navigation.target.x;
                z = mob.navigation.target.z;
                mob.moveTo(x, Math.max(mob.navigation.target.y, 0.0), z);
            }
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
            out.println(
                seed + " " + tick + " " + bits(mob.getYRot()) + " " + bits(mob.getXRot()) + " " + bits(mob.yHeadRot) + " " + bits(mob.yBodyRot) + " "
                    + bits(mob.getSpeed()) + " " + bits(mob.zza) + " " + bits(mob.xxa) + " " + mob.jumpingNow() + " " + mob.idle() + " "
                    + (target == null ? -1 : target.getId()) + " " + mob.sitting + " " + mob.lying + " " + String.join(",", running) + " | " + String.join(";", mob.events)
            );
            mob.events.clear();
        }
    }
}
