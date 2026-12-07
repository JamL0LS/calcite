import java.io.PrintStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.SharedConstants;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.server.Bootstrap;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.goal.OcelotAttackGoal;
import net.minecraft.world.entity.ai.goal.ZombieAttackGoal;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.KineticWeapon;
import net.minecraft.world.level.gamerules.GameRules;

public class ZombieGoalParity {
    static final String[] GOALS = {"turtleEgg", "lookAtPlayer", "lookAround", "spear", "attack", "village", "stroll"};
    static final String[] OCELOT_GOALS = {"turtleEgg", "lookAtPlayer", "lookAround", "spear", "village", "stroll", "attack"};
    static final String[] TARGETS = {"hurtBy", "player", "villager", "golem", "turtle"};

    static String bits(float value) {
        return Integer.toString(Float.floatToRawIntBits(value));
    }

    static float angle(RandomSource script) {
        return (script.nextFloat() - 0.5F) * 720.0F;
    }

    static double offset(RandomSource script, double spread) {
        return (script.nextDouble() - 0.5) * spread;
    }

    static ItemStack spear;

    public static void main(String[] args) {
        PrintStream out = System.out;
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        boolean armed = args[0].equals("spear");
        boolean ocelot = args[0].equals("ocelot");
        int ticks = Integer.parseInt(args[1]);
        Items.IRON_SPEAR.builtInRegistryHolder().bindComponents(DataComponentMap.EMPTY);
        spear = new ItemStack(Items.IRON_SPEAR);
        KineticWeapon.Condition damage = new KineticWeapon.Condition(30, 0.0F, 0.0F);
        spear.set(DataComponents.KINETIC_WEAPON, new KineticWeapon(10, 5, Optional.empty(), Optional.empty(), Optional.of(damage), 0.0F, 0.0F, Optional.empty(), Optional.empty()));
        for (int index = 2; index < args.length; index++) {
            run(out, Long.parseLong(args[index]), ticks, armed, ocelot);
        }
    }

    static void change(RandomSource script, MobShell.Shell level, HarnessZombie mob, Watcher[] players, boolean armed) {
        switch (script.nextInt(20)) {
            case 0, 1, 2 -> {
                Watcher watcher = players[script.nextInt(2)];
                watcher.moveTo(watcher.getX() + offset(script, 4.0), 0.0, watcher.getZ() + offset(script, 4.0));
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
            case 9 -> level.getGameRules().set(GameRules.UNIVERSAL_ANGER, script.nextInt(4) == 0, null);
            case 10 -> {
                if (armed) {
                    mob.mainHand = script.nextInt(5) == 0 ? ItemStack.EMPTY : spear;
                }
            }
            case 11 -> {
                if (armed) {
                    mob.using = false;
                }
            }
            case 12 -> {
                if (armed) {
                    mob.passenger = script.nextInt(3) == 0;
                }
            }
            case 13 -> {
                if (armed) {
                    mob.chargeSpeed = script.nextBoolean() ? 1.0F : 0.8F;
                }
            }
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

    static void run(PrintStream out, long seed, int ticks, boolean armed, boolean ocelot) {
        RandomSource script = RandomSource.create(seed);
        MobShell.Shell level = MobShell.level(true);
        HarnessZombie mob = HarnessZombie.create(level, seed + 1, 7, script);
        mob.ground = true;
        if (armed) {
            mob.mainHand = spear;
        }
        String[] labels = GOALS;
        if (ocelot) {
            mob.goals().removeAllGoals(goal -> goal instanceof ZombieAttackGoal);
            mob.goals().addGoal(3, new OcelotAttackGoal(mob));
            labels = OCELOT_GOALS;
        }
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
            change(script, level, mob, players, armed);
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
