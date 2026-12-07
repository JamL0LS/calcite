import java.io.PrintStream;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Set;
import net.minecraft.SharedConstants;
import net.minecraft.core.Holder;
import net.minecraft.server.Bootstrap;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.animal.panda.Panda;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;

public class PandaGoalParity {
    static final String[] LABELS = {
        "float", "panic", "breed", "attack", "tempt", "avoidPlayer", "avoidMonster", "sit", "lieOnBack", "sneeze", "lookAtPlayer", "lookAround", "roll",
        "followParent", "stroll"
    };
    static final String[] TARGETS = {"hurtBy"};
    static final float ITEM_SIZE = 0.25F;

    static String bits(float value) {
        return Integer.toString(Float.floatToRawIntBits(value));
    }

    static float angle(RandomSource script) {
        return (script.nextFloat() - 0.5F) * 720.0F;
    }

    static double offset(RandomSource script, double spread) {
        return (script.nextDouble() - 0.5) * spread;
    }

    static ItemStack stack(Item item) {
        ItemStack stack = MobShell.allocate(ItemStack.class);
        MobShell.set(stack, ItemStack.class, "item", item.builtInRegistryHolder());
        MobShell.set(stack, ItemStack.class, "count", 1);
        return stack;
    }

    static ItemStack held(int kind) {
        return switch (kind) {
            case 0 -> ItemStack.EMPTY;
            case 1 -> stack(Items.BAMBOO);
            default -> stack(Items.STICK);
        };
    }

    static void bind(Holder.Reference<?> holder, Collection<?> tags) throws ReflectiveOperationException {
        Method bindTags = Holder.Reference.class.getDeclaredMethod("bindTags", Collection.class);
        bindTags.setAccessible(true);
        bindTags.invoke(holder, tags);
    }

    public static void main(String[] args) throws ReflectiveOperationException {
        PrintStream out = System.out;
        PrintStream err = System.err;
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        int ticks = Integer.parseInt(args[0]);
        try {
            bind(Items.BAMBOO.builtInRegistryHolder(), Set.of(ItemTags.PANDA_FOOD, ItemTags.PANDA_EATS_FROM_GROUND));
            for (int index = 1; index < args.length; index++) {
                run(out, Long.parseLong(args[index]), ticks);
            }
        } catch (Throwable error) {
            err.println("failure " + error);
            for (StackTraceElement frame : error.getStackTrace()) {
                err.println("  " + frame);
            }
            Throwable cause = error.getCause();
            if (cause != null) {
                err.println("cause " + cause);
                for (StackTraceElement frame : cause.getStackTrace()) {
                    err.println("  " + frame);
                }
            }
            throw error;
        }
    }

    static void change(
        RandomSource script, MobShell.Shell level, HarnessPanda mob, HarnessPanda[] others, Watcher[] players, HarnessMonster[] monsters,
        HarnessPanda.Morsel item
    ) {
        switch (script.nextInt(32)) {
            case 0 -> mob.panic = script.nextInt(6) == 0;
            case 1 -> mob.floating = script.nextInt(8) == 0;
            case 2 -> mob.inLove = script.nextInt(4) == 0;
            case 3 -> others[script.nextInt(3)].inLove = script.nextBoolean();
            case 4 -> {
                if (script.nextInt(3) == 0) {
                    int index = script.nextInt(4);
                    mob.setLastHurtByMob(index < 2 ? players[index] : monsters[index - 2]);
                } else {
                    mob.hurtBy = null;
                }
            }
            case 5 -> others[script.nextInt(3)].alive = script.nextInt(5) != 0;
            case 6, 7 -> {
                Watcher watcher = players[script.nextInt(2)];
                watcher.moveTo(watcher.getX() + offset(script, 4.0), 0.0, watcher.getZ() + offset(script, 4.0));
                watcher.setYRot(watcher.getYRot() + (script.nextFloat() - 0.5F) * 20.0F);
                watcher.setXRot(watcher.getXRot() + (script.nextFloat() - 0.5F) * 20.0F);
            }
            case 8 -> {
                Watcher watcher = players[script.nextInt(2)];
                watcher.main = held(script.nextInt(3));
                watcher.off = held(script.nextInt(3));
            }
            case 9 -> players[script.nextInt(2)].spectator = script.nextInt(6) == 0;
            case 10 -> {
                Watcher watcher = players[script.nextInt(2)];
                watcher.creative = script.nextInt(5) == 0;
                watcher.getAbilities().invulnerable = watcher.creative;
            }
            case 11 -> mob.age = script.nextInt(3) == 0 ? -24000 : 0;
            case 12 -> {
                HarnessPanda other = others[script.nextInt(3)];
                other.moveTo(other.getX() + offset(script, 3.0), 0.0, other.getZ() + offset(script, 3.0));
            }
            case 13 -> players[script.nextInt(2)].visibility = script.nextBoolean() ? 1.0 : 0.3;
            case 14 -> level.difficulty = script.nextInt(8) == 0 ? Difficulty.PEACEFUL : Difficulty.NORMAL;
            case 15 -> {
                HarnessMonster monster = monsters[script.nextInt(2)];
                boolean near = script.nextInt(3) == 0;
                Entity base = near ? mob : monster;
                double spread = near ? 10.0 : 2.0;
                monster.moveTo(base.getX() + offset(script, spread), 0.0, base.getZ() + offset(script, spread));
            }
            case 16 -> mob.rouse();
            case 17 -> monsters[script.nextInt(2)].setHealth(script.nextInt(4) != 0 ? HarnessMonster.MAX_HEALTH : 0.0F);
            case 18 -> level.thunder = script.nextInt(6) == 0;
            case 19 -> {
                Panda.Gene gene = Panda.Gene.byId(script.nextInt(7));
                mob.setMainGene(gene);
                mob.setHiddenGene(gene);
            }
            case 20 -> mob.mouth = script.nextInt(3) == 0 ? stack(Items.BAMBOO) : ItemStack.EMPTY;
            case 21 -> {
                MobShell.set(item, ItemEntity.class, "pickupDelay", script.nextInt(3) != 0 ? 0 : 10);
                MobShell.place(item, mob.getX() + offset(script, 10.0), 0.0, mob.getZ() + offset(script, 10.0), ITEM_SIZE, ITEM_SIZE);
            }
            case 22 -> mob.eat(script.nextInt(4) == 0);
            case 23 -> {
                if (mob.getTarget() != null) {
                    mob.gotBamboo();
                }
            }
            case 24 -> mob.setOnBack(false);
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
        level.grove = true;
        MobShell.set(level, Level.class, "random", RandomSource.create(seed + 3));
        HarnessPanda mob = HarnessPanda.create(level, seed + 1, 7, script);
        mob.setYRot(angle(script));
        mob.yHeadRot = angle(script);
        mob.yBodyRot = angle(script);
        mob.age = script.nextInt(3) == 0 ? -24000 : 0;
        Panda.Gene gene = Panda.Gene.byId(script.nextInt(7));
        mob.setMainGene(gene);
        mob.setHiddenGene(gene);
        HarnessPanda[] others = new HarnessPanda[3];
        for (int index = 0; index < others.length; index++) {
            HarnessPanda other = HarnessPanda.create(level, seed + 4 + index, 10 + index, script);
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
        HarnessMonster[] monsters = new HarnessMonster[2];
        for (int index = 0; index < monsters.length; index++) {
            double x = offset(script, 20.0);
            double z = offset(script, 20.0);
            monsters[index] = HarnessMonster.create(level, 30 + index, x, z);
        }
        HarnessPanda.Morsel item = MobShell.allocate(HarnessPanda.Morsel.class);
        item.stack = stack(Items.BAMBOO);
        MobShell.set(item, Entity.class, "level", level);
        MobShell.set(item, Entity.class, "id", 40);
        MobShell.set(item, ItemEntity.class, "pickupDelay", 10);
        MobShell.place(item, offset(script, 10.0), 0.0, offset(script, 10.0), ITEM_SIZE, ITEM_SIZE);
        level.entities.add(item);
        mob.install();
        mob.events.clear();
        BodyRotationControl body = new BodyRotationControl(mob);
        double x = 0.5;
        double z = 0.5;
        for (int tick = 0; tick < ticks; tick++) {
            change(script, level, mob, others, players, monsters, item);
            level.time++;
            mob.tickCount++;
            mob.xo = x;
            mob.yo = 0.0;
            mob.zo = z;
            mob.think();
            mob.after();
            if (mob.zza != 0.0F) {
                if (mob.navigation.navigating) {
                    x += (mob.navigation.target.x - x) * 0.25;
                    z += (mob.navigation.target.z - z) * 0.25;
                }
                x += offset(script, 0.3);
                z += offset(script, 0.3);
                mob.moveTo(x, 0.0, z);
            }
            body.clientTick();
            List<String> running = running(mob.goals(), LABELS);
            running.addAll(running(mob.targets(), TARGETS));
            LivingEntity target = mob.getTarget();
            MoveControl<?> move = mob.move();
            out.println(
                seed + " " + tick + " " + bits(mob.getYRot()) + " " + bits(mob.getXRot()) + " " + bits(mob.yHeadRot) + " " + bits(mob.yBodyRot) + " "
                    + bits(mob.getSpeed()) + " " + bits(mob.zza) + " " + bits(mob.xxa) + " " + mob.jumpingNow() + " " + mob.idle() + " "
                    + MobShell.bits(move.getSpeedModifier()) + " " + move.hasWanted() + " " + mob.flags() + " " + mob.getUnhappyCounter() + " "
                    + mob.getSneezeCounter() + " " + mob.rollCounter + " " + mob.isEating() + " " + !mob.mouth.isEmpty() + " "
                    + (target == null ? -1 : target.getId()) + " " + mob.lookAt() + " " + String.join(",", running) + " | "
                    + String.join(";", mob.events)
            );
            mob.events.clear();
        }
    }
}
