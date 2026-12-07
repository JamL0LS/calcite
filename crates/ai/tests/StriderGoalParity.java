import java.io.PrintStream;
import java.lang.reflect.Constructor;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.server.Bootstrap;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import net.minecraft.world.entity.ai.goal.BreedGoal;
import net.minecraft.world.entity.ai.goal.FollowParentGoal;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.PanicGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.RandomStrollGoal;
import net.minecraft.world.entity.ai.goal.TemptGoal;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.monster.Strider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.LevelReader;

public class StriderGoalParity {
    static final String[] LABELS = {"panic", "breed", "tempt", "goToLava", "followParent", "stroll", "lookAtPlayer", "lookAround", "lookAtStrider"};

    static String bits(float value) {
        return Integer.toString(Float.floatToRawIntBits(value));
    }

    static float angle(RandomSource script) {
        return (script.nextFloat() - 0.5F) * 720.0F;
    }

    static double offset(RandomSource script, double spread) {
        return (script.nextDouble() - 0.5) * spread;
    }

    static ItemStack item(int kind) {
        return switch (kind) {
            case 0 -> ItemStack.EMPTY;
            case 1 -> stack(Items.WARPED_FUNGUS);
            case 2 -> stack(Items.WARPED_FUNGUS_ON_A_STICK);
            default -> stack(Items.STICK);
        };
    }

    static ItemStack stack(Item item) {
        ItemStack stack = MobShell.allocate(ItemStack.class);
        MobShell.set(stack, ItemStack.class, "item", item.builtInRegistryHolder());
        MobShell.set(stack, ItemStack.class, "count", 1);
        return stack;
    }

    public static void main(String[] args) throws ReflectiveOperationException {
        PrintStream out = System.out;
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        int ticks = Integer.parseInt(args[0]);
        for (int index = 1; index < args.length; index++) {
            run(out, Long.parseLong(args[index]), ticks);
        }
    }

    static void change(RandomSource script, HarnessStrider mob, HarnessStrider[] kin, Watcher[] players) {
        switch (script.nextInt(16)) {
            case 0 -> mob.panic = script.nextBoolean();
            case 1 -> mob.lava = script.nextInt(3) == 0;
            case 2 -> mob.floating = script.nextInt(4) == 0;
            case 3 -> mob.inLove = script.nextBoolean();
            case 4 -> kin[script.nextInt(3)].inLove = script.nextBoolean();
            case 5 -> kin[script.nextInt(3)].panicking = script.nextBoolean();
            case 6 -> kin[script.nextInt(3)].alive = script.nextInt(5) != 0;
            case 7 -> {
                Watcher watcher = players[script.nextInt(2)];
                watcher.moveTo(watcher.getX() + offset(script, 4.0), 0.0, watcher.getZ() + offset(script, 4.0));
                watcher.setYRot(watcher.getYRot() + (script.nextFloat() - 0.5F) * 20.0F);
                watcher.setXRot(watcher.getXRot() + (script.nextFloat() - 0.5F) * 20.0F);
            }
            case 8 -> {
                Watcher watcher = players[script.nextInt(2)];
                watcher.main = item(script.nextInt(4));
                watcher.off = item(script.nextInt(4));
            }
            case 9 -> players[script.nextInt(2)].spectator = script.nextInt(4) == 0;
            case 10 -> players[script.nextInt(2)].visibility = script.nextBoolean() ? 1.0 : 0.3;
            case 11 -> mob.age = script.nextInt(3) == 0 ? -24000 : 0;
            case 12 -> {
                HarnessStrider other = kin[script.nextInt(3)];
                other.moveTo(other.getX() + offset(script, 3.0), 0.0, other.getZ() + offset(script, 3.0));
            }
            case 13 -> mob.setNoActionTime(0);
            default -> {
            }
        }
    }

    static PanicGoal panic(HarnessStrider harness) {
        return new PanicGoal(harness, 1.65) {
            @Override
            protected boolean shouldPanic() {
                return harness.panic;
            }

            @Override
            protected BlockPos lookForWater(LevelReader level, Entity entity, int distance) {
                return null;
            }
        };
    }

    static Goal goToLava(HarnessStrider mob) throws ReflectiveOperationException {
        Class<?> type = Class.forName("net.minecraft.world.entity.monster.Strider$StriderGoToLavaGoal");
        Constructor<?> constructor = type.getDeclaredConstructor(Strider.class, double.class);
        constructor.setAccessible(true);
        return (Goal) constructor.newInstance(mob, 1.0);
    }

    static void run(PrintStream out, long seed, int ticks) throws ReflectiveOperationException {
        RandomSource script = RandomSource.create(seed);
        MobShell.Shell level = MobShell.level(true);
        level.lava = true;
        HarnessStrider mob = HarnessStrider.create(level, seed + 1, 7);
        mob.navigation.script = script;
        mob.ground = true;
        mob.setYRot(angle(script));
        mob.yHeadRot = angle(script);
        mob.yBodyRot = angle(script);
        mob.age = script.nextInt(3) == 0 ? -24000 : 0;
        if (script.nextInt(4) == 0) {
            mob.setHomeTo(new BlockPos(script.nextInt(5) - 2, 0, script.nextInt(5) - 2), 3 + script.nextInt(5));
        }
        HarnessStrider[] kin = new HarnessStrider[3];
        for (int index = 0; index < kin.length; index++) {
            HarnessStrider other = HarnessStrider.create(level, seed + 2 + index, 10 + index);
            other.moveTo(offset(script, 12.0), 0.0, offset(script, 12.0));
            other.age = index == 1 ? -100 : 0;
            kin[index] = other;
        }
        Watcher[] players = new Watcher[2];
        for (int index = 0; index < players.length; index++) {
            Watcher watcher = Watcher.create(level, 20 + index);
            watcher.moveTo(offset(script, 20.0), 0.0, offset(script, 20.0));
            watcher.setYRot(angle(script));
            watcher.setXRot((script.nextFloat() - 0.5F) * 180.0F);
            players[index] = watcher;
        }
        GoalSelector goals = mob.goals();
        goals.addGoal(1, panic(mob));
        goals.addGoal(2, new BreedGoal(mob, 1.0));
        goals.addGoal(3, new TemptGoal(mob, 1.4, stack -> stack.is(Items.WARPED_FUNGUS) || stack.is(Items.WARPED_FUNGUS_ON_A_STICK), false));
        goals.addGoal(4, goToLava(mob));
        goals.addGoal(5, new FollowParentGoal(mob, 1.0));
        goals.addGoal(7, new RandomStrollGoal(mob, 1.0, 60));
        goals.addGoal(8, new LookAtPlayerGoal(mob, Player.class, 8.0F));
        goals.addGoal(8, new RandomLookAroundGoal(mob));
        goals.addGoal(9, new LookAtPlayerGoal(mob, Strider.class, 8.0F));
        BodyRotationControl body = new BodyRotationControl(mob);
        double x = 0.5;
        double z = 0.5;
        for (int tick = 0; tick < ticks; tick++) {
            change(script, mob, kin, players);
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
            List<String> running = new ArrayList<>();
            int index = 0;
            for (WrappedGoal goal : goals.getAvailableGoals()) {
                if (goal.isRunning()) {
                    running.add(LABELS[index]);
                }
                index++;
            }
            out.println(
                seed + " " + tick + " " + bits(mob.getYRot()) + " " + bits(mob.getXRot()) + " " + bits(mob.yHeadRot) + " " + bits(mob.yBodyRot) + " "
                    + bits(mob.getSpeed()) + " " + bits(mob.zza) + " " + bits(mob.xxa) + " " + mob.jumpingNow() + " " + mob.idle() + " "
                    + String.join(",", running) + " | " + String.join(";", mob.events)
            );
            mob.events.clear();
        }
    }
}
