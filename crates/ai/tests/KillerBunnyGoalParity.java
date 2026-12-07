import java.io.PrintStream;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.Bootstrap;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.gamerules.GameRules;

public class KillerBunnyGoalParity {
    static final String[] LABELS = {
        "float", "climb", "panic", "breed", "tempt", "avoidPlayer", "avoidWolf", "avoidMonster", "raid", "stroll", "lookAtPlayer", "melee"
    };
    static final String[] TARGETS = {"hurtBy", "player", "wolf"};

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
            case 1 -> stack(Items.CARROT);
            case 2 -> stack(Items.CARROT_ON_A_STICK);
            default -> stack(Items.STICK);
        };
    }

    static ItemStack stack(Item item) {
        ItemStack stack = MobShell.allocate(ItemStack.class);
        MobShell.set(stack, ItemStack.class, "item", item.builtInRegistryHolder());
        MobShell.set(stack, ItemStack.class, "count", 1);
        return stack;
    }

    static void bind(Holder.Reference<?> holder, Collection<?> tags) throws ReflectiveOperationException {
        Method bindTags = Holder.Reference.class.getDeclaredMethod("bindTags", Collection.class);
        bindTags.setAccessible(true);
        bindTags.invoke(holder, tags);
    }

    static void bindTags() throws ReflectiveOperationException {
        bind(Blocks.FARMLAND.builtInRegistryHolder(), Set.of(BlockTags.SUPPORTS_CROPS));
        bind(Items.CARROT.builtInRegistryHolder(), Set.of(ItemTags.RABBIT_FOOD));
    }

    public static void main(String[] args) throws ReflectiveOperationException {
        PrintStream out = System.out;
        PrintStream err = System.err;
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        int ticks = Integer.parseInt(args[0]);
        try {
            bindTags();
            for (int index = 1; index < args.length; index++) {
                run(out, Long.parseLong(args[index]), ticks);
            }
        } catch (Throwable error) {
            err.println("failure " + error.getClass().getName());
            for (StackTraceElement frame : error.getStackTrace()) {
                err.println("  " + frame);
            }
            Throwable cause = error.getCause();
            if (cause != null) {
                err.println("cause " + cause.getClass().getName() + " " + cause.getMessage());
                for (StackTraceElement frame : cause.getStackTrace()) {
                    err.println("  " + frame);
                }
            }
            throw error;
        }
    }

    static void change(RandomSource script, MobShell.Shell level, HarnessRabbit mob, HarnessRabbit[] others, Watcher[] players) {
        switch (script.nextInt(20)) {
            case 0 -> mob.panic = script.nextInt(6) == 0;
            case 2 -> mob.floating = script.nextInt(6) == 0;
            case 3 -> mob.inLove = script.nextInt(4) == 0;
            case 4 -> others[script.nextInt(3)].inLove = script.nextBoolean();
            case 5 -> mob.setLastHurtByMob(players[script.nextInt(2)]);
            case 6 -> others[script.nextInt(3)].alive = script.nextInt(5) != 0;
            case 7, 13 -> {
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
            case 10 -> {
                Watcher watcher = players[script.nextInt(2)];
                watcher.creative = script.nextInt(3) == 0;
                watcher.getAbilities().invulnerable = watcher.creative;
            }
            case 11 -> mob.age = script.nextInt(3) == 0 ? -24000 : 0;
            case 12 -> {
                HarnessRabbit other = others[script.nextInt(3)];
                other.moveTo(other.getX() + offset(script, 3.0), 0.0, other.getZ() + offset(script, 3.0));
            }
            case 14 -> players[script.nextInt(2)].visibility = script.nextBoolean() ? 1.0 : 0.3;
            case 15 -> level.difficulty = script.nextInt(8) == 0 ? Difficulty.PEACEFUL : Difficulty.NORMAL;
            case 16 -> level.getGameRules().set(GameRules.UNIVERSAL_ANGER, script.nextInt(4) == 0, null);
            default -> {
            }
        }
    }

    static void run(PrintStream out, long seed, int ticks) {
        RandomSource script = RandomSource.create(seed);
        MobShell.Shell level = MobShell.level(true);
        level.garden = true;
        HarnessRabbit mob = HarnessRabbit.create(level, seed + 1, 7);
        mob.navigation.script = script;
        mob.ground = true;
        mob.setYRot(angle(script));
        mob.yHeadRot = angle(script);
        mob.yBodyRot = angle(script);
        mob.age = script.nextInt(3) == 0 ? -24000 : 0;
        if (script.nextInt(4) == 0) {
            mob.setHomeTo(new BlockPos(script.nextInt(5) - 2, 0, script.nextInt(5) - 2), 3 + script.nextInt(5));
        }
        HarnessRabbit[] others = new HarnessRabbit[3];
        for (int index = 0; index < others.length; index++) {
            HarnessRabbit other = HarnessRabbit.create(level, seed + 2 + index, 10 + index);
            other.moveTo(offset(script, 12.0), 0.0, offset(script, 12.0));
            other.age = index == 1 ? -100 : 0;
            others[index] = other;
        }
        Watcher[] players = new Watcher[2];
        for (int index = 0; index < players.length; index++) {
            Watcher watcher = Watcher.create(level, 20 + index);
            watcher.moveTo(offset(script, 20.0), 0.0, offset(script, 20.0));
            watcher.setYRot(angle(script));
            watcher.setXRot((script.nextFloat() - 0.5F) * 180.0F);
            players[index] = watcher;
            level.entities.add(watcher);
        }
        mob.install();
        mob.arm();
        mob.events.clear();
        GoalSelector goals = mob.goals();
        BodyRotationControl body = new BodyRotationControl(mob);
        double x = 0.5;
        double z = 0.5;
        int airborne = 0;
        for (int tick = 0; tick < ticks; tick++) {
            change(script, level, mob, others, players);
            level.time++;
            mob.tickCount++;
            mob.xo = x;
            mob.yo = 0.0;
            mob.zo = z;
            mob.think();
            if (mob.zza != 0.0F) {
                if (mob.navigation.navigating) {
                    x += (mob.navigation.target.x - x) * 0.25;
                    z += (mob.navigation.target.z - z) * 0.25;
                }
                x += offset(script, 0.3);
                z += offset(script, 0.3);
                mob.moveTo(x, 0.0, z);
            }
            if (airborne > 0) {
                airborne--;
                mob.ground = airborne == 0;
            } else if (mob.jumpingNow() && script.nextInt(3) != 0) {
                airborne = 1 + script.nextInt(6);
                mob.ground = false;
            }
            mob.countJump();
            body.clientTick();
            List<String> running = new ArrayList<>();
            int index = 0;
            for (WrappedGoal goal : goals.getAvailableGoals()) {
                if (goal.isRunning()) {
                    running.add(LABELS[index]);
                }
                index++;
            }
            index = 0;
            for (WrappedGoal goal : mob.targets().getAvailableGoals()) {
                if (goal.isRunning()) {
                    running.add(TARGETS[index]);
                }
                index++;
            }
            LivingEntity target = mob.getTarget();
            MoveControl<?> move = mob.move();
            out.println(
                seed + " " + tick + " " + bits(mob.getYRot()) + " " + bits(mob.getXRot()) + " " + bits(mob.yHeadRot) + " " + bits(mob.yBodyRot) + " "
                    + bits(mob.getSpeed()) + " " + bits(mob.zza) + " " + bits(mob.xxa) + " " + mob.jumpingNow() + " " + mob.idle() + " "
                    + MobShell.bits(move.getSpeedModifier()) + " " + move.hasWanted() + " " + mob.field("jumpTicks") + " " + mob.field("jumpDuration")
                    + " " + mob.field("jumpDelayTicks") + " " + mob.field("moreCarrotTicks") + " " + mob.field("wasOnGround") + " " + mob.canJump()
                    + " " + (target == null ? -1 : target.getId()) + " " + String.join(",", running) + " | " + String.join(";", mob.events)
            );
            mob.events.clear();
        }
    }
}
