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
import net.minecraft.world.entity.ai.goal.PathfindToRaidGoal;
import net.minecraft.world.entity.ai.goal.target.NearestAttackableWitchTargetGoal;
import net.minecraft.world.entity.ai.goal.target.NearestHealableRaiderTargetGoal;
import net.minecraft.world.entity.raid.Raid;
import net.minecraft.world.entity.raid.Raider;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.player.Player;

public class WitchGoalParity {
    static final String[] GOALS = {"raid", "stroll", "lookAtPlayer", "lookAround"};
    static final String[] TARGETS = {"heal", "attack"};
    static final int RAIDERS = 3;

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

    static void change(RandomSource script, MobShell.Shell level, HarnessWitch mob, Raid raid, HarnessWitch[] raiders, Watcher[] players) {
        switch (script.nextInt(20)) {
            case 0, 1 -> {
                HarnessWitch raider = raiders[script.nextInt(RAIDERS)];
                raider.moveTo(raider.getX() + offset(script, 6.0), 0.0, raider.getZ() + offset(script, 6.0));
            }
            case 2 -> raiders[script.nextInt(RAIDERS)].alive = script.nextInt(5) != 0;
            case 3, 4 -> {
                Watcher watcher = players[script.nextInt(2)];
                watcher.moveTo(watcher.getX() + offset(script, 5.0), 0.0, watcher.getZ() + offset(script, 5.0));
            }
            case 5 -> HarnessWitch.active(raid, script.nextInt(4) != 0);
            case 6 -> HarnessWitch.over(raid, script.nextInt(6) == 0);
            case 7 -> mob.setCurrentRaid(script.nextInt(5) == 0 ? null : raid);
            case 8 -> level.village = script.nextInt(4) == 0;
            case 9 -> mob.setTarget(null);
            case 10 -> mob.setNoActionTime(0);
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
        HarnessWitch mob = HarnessWitch.create(level, seed + 1, 7, script);
        NearestHealableRaiderTargetGoal<Raider> heal = new NearestHealableRaiderTargetGoal<>(mob, Raider.class, true, null);
        NearestAttackableWitchTargetGoal<Player> attack = new NearestAttackableWitchTargetGoal<>(mob, Player.class, 10, true, false, null);
        mob.goals().addGoal(4, new PathfindToRaidGoal<>(mob));
        mob.goals().addGoal(5, new WaterAvoidingRandomStrollGoal(mob, 1.0));
        mob.goals().addGoal(6, new LookAtPlayerGoal(mob, Player.class, 8.0F));
        mob.goals().addGoal(6, new RandomLookAroundGoal(mob));
        mob.targets().addGoal(2, heal);
        mob.targets().addGoal(3, attack);
        mob.setYRot(angle(script));
        mob.yHeadRot = angle(script);
        mob.yBodyRot = angle(script);
        Raid raid = HarnessWitch.raid((int) Math.floor(offset(script, 60.0)), (int) Math.floor(offset(script, 60.0)));
        HarnessWitch.active(raid, true);
        mob.setCurrentRaid(raid);
        HarnessWitch[] raiders = new HarnessWitch[RAIDERS];
        for (int index = 0; index < RAIDERS; index++) {
            raiders[index] = HarnessWitch.create(level, seed + 10 + index, 30 + index, script);
            raiders[index].moveTo(offset(script, 20.0), 0.0, offset(script, 20.0));
            raiders[index].setCurrentRaid(raid);
        }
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
            change(script, level, mob, raid, raiders, players);
            heal.decrementCooldown();
            attack.setCanAttack(heal.getCooldown() <= 0);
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
                    + (target == null ? -1 : target.getId()) + " " + heal.getCooldown() + " " + String.join(",", running) + " | " + String.join(";", mob.events)
            );
            mob.events.clear();
        }
    }
}
