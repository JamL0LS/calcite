import java.io.PrintStream;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.SharedConstants;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.server.Bootstrap;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RandomStandGoal;
import net.minecraft.world.entity.ai.goal.RunAroundLikeCrazyGoal;
import net.minecraft.world.entity.ai.goal.UseItemGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public class HorseGoalParity {
    static final String[] GOALS = {"drink", "drinkQuietly", "crazy", "stroll", "lookAtPlayer", "lookAround", "stand"};
    static boolean drink;
    static boolean drinkQuietly;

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
        Items.MILK_BUCKET.builtInRegistryHolder().bindComponents(DataComponentMap.EMPTY);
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

    static void change(RandomSource script, HarnessHorse mob, HarnessPig decoy, Watcher[] players) {
        switch (script.nextInt(24)) {
            case 0 -> mob.setTamed(script.nextInt(4) == 0);
            case 1, 2 -> {
                int kind = script.nextInt(3);
                mob.passenger = kind == 0 ? null : kind == 1 ? players[0] : decoy;
            }
            case 3 -> mob.mobControlled = script.nextInt(4) == 0;
            case 4 -> mob.setTemper(script.nextInt(101));
            case 5 -> mob.immobile = script.nextInt(3) == 0;
            case 6 -> mob.standSound = script.nextInt(2) == 0;
            case 7 -> drink = script.nextInt(3) == 0;
            case 8 -> drinkQuietly = script.nextInt(3) == 0;
            case 9 -> mob.using = false;
            case 10 -> {
                Watcher watcher = players[script.nextInt(2)];
                watcher.moveTo(watcher.getX() + offset(script, 5.0), 0.0, watcher.getZ() + offset(script, 5.0));
            }
            case 11 -> mob.setNoActionTime(0);
            default -> {
            }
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

    static void register(HarnessHorse mob) {
        GoalSelector goals = mob.goals();
        goals.addGoal(0, new UseItemGoal<>(mob, new ItemStack(Items.MILK_BUCKET), SoundEvents.WANDERING_TRADER_REAPPEARED, horse -> drink));
        goals.addGoal(0, new UseItemGoal<>(mob, new ItemStack(Items.MILK_BUCKET), null, horse -> drinkQuietly));
        goals.addGoal(1, new RunAroundLikeCrazyGoal(mob, 1.2));
        goals.addGoal(6, new WaterAvoidingRandomStrollGoal(mob, 0.7));
        goals.addGoal(7, new LookAtPlayerGoal(mob, Player.class, 6.0F));
        goals.addGoal(8, new RandomLookAroundGoal(mob));
        goals.addGoal(9, new RandomStandGoal(mob));
    }

    static void run(PrintStream out, long seed, int ticks) {
        RandomSource script = RandomSource.create(seed);
        drink = false;
        drinkQuietly = false;
        MobShell.Shell level = MobShell.level(true);
        HarnessHorse mob = HarnessHorse.create(level, seed + 1, 7, script);
        register(mob);
        mob.setYRot(angle(script));
        mob.yHeadRot = angle(script);
        mob.yBodyRot = angle(script);
        HarnessPig decoy = MobShell.mob(level, seed + 10, 40);
        decoy.moveTo(offset(script, 12.0), 0.0, offset(script, 12.0));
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
            change(script, mob, decoy, players);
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
            out.println(
                seed + " " + tick + " " + bits(mob.getYRot()) + " " + bits(mob.getXRot()) + " " + bits(mob.yHeadRot) + " " + bits(mob.yBodyRot) + " "
                    + bits(mob.getSpeed()) + " " + bits(mob.zza) + " " + bits(mob.xxa) + " " + mob.jumpingNow() + " " + mob.idle() + " " + mob.isTamed()
                    + " " + mob.getTemper() + " " + String.join(",", running(mob.goals())) + " | " + String.join(";", mob.events)
            );
            mob.events.clear();
        }
    }
}
