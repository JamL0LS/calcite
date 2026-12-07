import java.io.PrintStream;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.SharedConstants;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.server.Bootstrap;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.goal.InteractGoal;
import net.minecraft.world.entity.ai.goal.MoveTowardsTargetGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;

public class SnowGolemGoalParity {
    static final String[] GOALS = {"ranged", "stroll", "lookAtPlayer", "lookAround"};
    static final String[] SHARED_GOALS = {"towards", "interact", "stroll", "interactRarely", "lookAround"};
    static final String[] TARGETS = {"enemy"};
    static final int MONSTERS = 3;
    static final int DECOYS = 2;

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
        boolean shared = args[0].equals("shared");
        int ticks = Integer.parseInt(args[1]);
        Items.SNOWBALL.builtInRegistryHolder().bindComponents(DataComponentMap.EMPTY);
        try {
            for (int index = 2; index < args.length; index++) {
                run(out, Long.parseLong(args[index]), ticks, shared);
            }
        } catch (Throwable error) {
            err.println("failure " + error.getClass().getName() + " " + error.getMessage());
            for (StackTraceElement frame : error.getStackTrace()) {
                err.println("  " + frame);
            }
            throw error;
        }
    }

    static void change(RandomSource script, HarnessSnowGolem mob, HarnessMonster[] monsters, HarnessPig[] decoys, Watcher[] players) {
        switch (script.nextInt(20)) {
            case 0, 1, 2 -> {
                HarnessMonster monster = monsters[script.nextInt(MONSTERS)];
                monster.moveTo(monster.getX() + offset(script, 6.0), 0.0, monster.getZ() + offset(script, 6.0));
            }
            case 3 -> monsters[script.nextInt(MONSTERS)].setHealth(script.nextInt(5) == 0 ? 0.0F : HarnessMonster.MAX_HEALTH);
            case 4 -> monsters[script.nextInt(MONSTERS)].setInvisible(script.nextInt(4) == 0);
            case 5 -> monsters[script.nextInt(MONSTERS)].setShiftKeyDown(script.nextInt(4) == 0);
            case 6 -> {
                Watcher watcher = players[script.nextInt(2)];
                watcher.moveTo(watcher.getX() + offset(script, 5.0), 0.0, watcher.getZ() + offset(script, 5.0));
            }
            case 7 -> {
                HarnessPig decoy = decoys[script.nextInt(DECOYS)];
                decoy.moveTo(decoy.getX() + offset(script, 6.0), 0.0, decoy.getZ() + offset(script, 6.0));
            }
            case 8 -> mob.setTarget(null);
            case 9 -> mob.setNoActionTime(0);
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

    static void share(HarnessSnowGolem mob) {
        GoalSelector goals = mob.goals();
        goals.removeAllGoals(goal -> true);
        goals.addGoal(1, new MoveTowardsTargetGoal(mob, 0.9, 8.0F));
        goals.addGoal(2, new InteractGoal(mob, Player.class, 5.0F, 0.3F));
        goals.addGoal(3, new WaterAvoidingRandomStrollGoal(mob, 1.0, 1.0000001E-5F));
        goals.addGoal(4, new InteractGoal(mob, Player.class, 9.0F));
        goals.addGoal(5, new RandomLookAroundGoal(mob));
    }

    static void run(PrintStream out, long seed, int ticks, boolean shared) {
        RandomSource script = RandomSource.create(seed);
        MobShell.Shell level = MobShell.level(true);
        HarnessSnowGolem mob = HarnessSnowGolem.create(level, seed + 1, 7, script);
        String[] labels = GOALS;
        if (shared) {
            share(mob);
            labels = SHARED_GOALS;
        }
        mob.setYRot(angle(script));
        mob.yHeadRot = angle(script);
        mob.yBodyRot = angle(script);
        HarnessMonster[] monsters = new HarnessMonster[MONSTERS];
        for (int index = 0; index < MONSTERS; index++) {
            monsters[index] = HarnessMonster.create(level, 30 + index, offset(script, 24.0), offset(script, 24.0));
        }
        HarnessPig[] decoys = new HarnessPig[DECOYS];
        for (int index = 0; index < DECOYS; index++) {
            HarnessPig decoy = MobShell.mob(level, seed + 10 + index, 40 + index);
            decoy.moveTo(offset(script, 12.0), 0.0, offset(script, 12.0));
            decoys[index] = decoy;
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
            change(script, mob, monsters, decoys, players);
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
            List<String> running = running(mob.goals(), labels);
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
