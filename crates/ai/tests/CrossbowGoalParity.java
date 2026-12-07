import java.io.PrintStream;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RangedCrossbowAttackGoal;
import net.minecraft.world.entity.ai.goal.WrappedGoal;

public class CrossbowGoalParity {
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

    static void change(RandomSource script, HarnessPillager mob, Watcher[] players) {
        switch (script.nextInt(40)) {
            case 0, 1, 2 -> {
                Watcher watcher = players[script.nextInt(2)];
                watcher.moveTo(watcher.getX() + offset(script, 6.0), 0.0, watcher.getZ() + offset(script, 6.0));
            }
            case 3 -> mob.setTarget(script.nextInt(4) == 0 ? null : players[script.nextInt(2)]);
            case 4 -> players[script.nextInt(2)].alive = script.nextInt(4) != 0;
            case 5 -> mob.crossbow = script.nextInt(5) == 0 ? 0 : 1 + script.nextInt(2);
            case 6 -> {
                if (script.nextInt(3) == 0) {
                    mob.stopUsingItem();
                }
            }
            case 7 -> mob.setNoActionTime(0);
            default -> {
            }
        }
    }

    static void run(PrintStream out, long seed, int ticks) {
        RandomSource script = RandomSource.create(seed);
        MobShell.Shell level = MobShell.level(true);
        HarnessPillager mob = HarnessPillager.create(level, seed + 1, 7, script);
        level.log = mob.events;
        mob.crossbow = 1;
        mob.goals().addGoal(3, new RangedCrossbowAttackGoal<>(mob, 1.0, 8.0F));
        mob.goals().addGoal(10, new RandomLookAroundGoal(mob));
        mob.setYRot(angle(script));
        mob.yHeadRot = angle(script);
        mob.yBodyRot = angle(script);
        Watcher[] players = new Watcher[2];
        for (int index = 0; index < players.length; index++) {
            Watcher watcher = Watcher.create(level, 20 + index);
            watcher.moveTo(offset(script, 20.0), 0.0, offset(script, 20.0));
            players[index] = watcher;
        }
        mob.setTarget(players[0]);
        BodyRotationControl body = new BodyRotationControl(mob);
        for (int tick = 0; tick < ticks; tick++) {
            change(script, mob, players);
            level.time++;
            mob.tickCount++;
            mob.xo = mob.getX();
            mob.yo = 0.0;
            mob.zo = mob.getZ();
            mob.tickUse();
            mob.think();
            if (mob.zza != 0.0F) {
                mob.moveTo(mob.getX() + offset(script, 0.4), 0.0, mob.getZ() + offset(script, 0.4));
            }
            body.clientTick();
            LivingEntity target = mob.getTarget();
            StringBuilder running = new StringBuilder();
            for (WrappedGoal goal : mob.goals().getAvailableGoals()) {
                running.append(goal.isRunning() ? "1" : "0");
            }
            out.println(
                seed + " " + tick + " " + bits(mob.getYRot()) + " " + bits(mob.getXRot()) + " " + bits(mob.yHeadRot) + " " + bits(mob.yBodyRot) + " "
                    + bits(mob.getSpeed()) + " " + bits(mob.zza) + " " + bits(mob.xxa) + " " + mob.idle() + " "
                    + (target == null ? -1 : target.getId()) + " " + running + " | " + String.join(";", mob.events)
            );
            mob.events.clear();
        }
    }
}
