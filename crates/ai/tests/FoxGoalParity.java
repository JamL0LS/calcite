import java.io.PrintStream;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.SharedConstants;
import net.minecraft.core.SectionPos;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.server.Bootstrap;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.Vec3;

public class FoxGoalParity {
    static final String[] LABELS = {
        "float", "climb", "faceplant", "panic", "breed", "avoidPlayer", "avoidWolf", "avoidBear", "stalk", "pounce", "shelter", "melee", "sleep",
        "followParent", "village", "berries", "leap", "stroll", "items", "lookAtPlayer", "perch"
    };
    static final String[] TARGETS = {"defend", "land", "turtle", "fish"};
    static final double REST = -0.0784;
    static final double JUMP = 0.42;
    static final double GRAVITY = 0.08;
    static final double AIR_DRAG = 0.98;
    static final double DRAG = 0.91;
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

    public static void main(String[] args) {
        PrintStream out = System.out;
        PrintStream err = System.err;
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        int ticks = Integer.parseInt(args[0]);
        try {
            Items.SWEET_BERRIES.builtInRegistryHolder().bindComponents(DataComponentMap.EMPTY);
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
        RandomSource script, MobShell.Shell level, HarnessFox mob, HarnessFox[] others, Watcher[] players, HarnessFox.Hen[] hens, ItemEntity item
    ) {
        switch (script.nextInt(32)) {
            case 0 -> mob.panic = script.nextInt(6) == 0;
            case 1 -> mob.floating = script.nextInt(8) == 0;
            case 2 -> mob.inLove = script.nextInt(4) == 0;
            case 3 -> others[script.nextInt(3)].inLove = script.nextBoolean();
            case 4 -> {
                if (script.nextInt(3) == 0) {
                    mob.setLastHurtByMob(players[script.nextInt(2)]);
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
            case 8 -> players[script.nextInt(2)].spectator = script.nextInt(6) == 0;
            case 9 -> {
                Watcher watcher = players[script.nextInt(2)];
                watcher.creative = script.nextInt(5) == 0;
                watcher.getAbilities().invulnerable = watcher.creative;
            }
            case 10 -> mob.age = script.nextInt(3) == 0 ? -24000 : 0;
            case 11 -> {
                HarnessFox other = others[script.nextInt(3)];
                other.moveTo(other.getX() + offset(script, 3.0), 0.0, other.getZ() + offset(script, 3.0));
            }
            case 12 -> players[script.nextInt(2)].visibility = script.nextBoolean() ? 1.0 : 0.3;
            case 13 -> level.difficulty = script.nextInt(8) == 0 ? Difficulty.PEACEFUL : Difficulty.NORMAL;
            case 14, 15 -> {
                HarnessFox.Hen hen = hens[script.nextInt(2)];
                boolean far = script.nextInt(4) == 0;
                Entity base = far ? mob : hen;
                double spread = far ? 24.0 : 2.0;
                hen.moveTo(base.getX() + offset(script, spread), 0.0, base.getZ() + offset(script, spread));
            }
            case 16 -> mob.rouse();
            case 17 -> hens[script.nextInt(2)].alive = script.nextInt(3) == 0;
            case 18 -> level.thunder = script.nextInt(10) == 0;
            case 19 -> level.dark = script.nextInt(3) == 0;
            case 20 -> mob.mouth = script.nextInt(3) == 0 ? stack(Items.STICK) : ItemStack.EMPTY;
            case 21 -> {
                MobShell.set(item, ItemEntity.class, "pickupDelay", script.nextInt(3) != 0 ? 0 : 10);
                MobShell.place(item, mob.getX() + offset(script, 12.0), 0.0, mob.getZ() + offset(script, 12.0), ITEM_SIZE, ITEM_SIZE);
            }
            case 22 -> level.placed.clear();
            case 23 -> players[script.nextInt(2)].discrete = script.nextInt(3) == 0;
            case 24 -> {
                LivingEntity culprit = switch (script.nextInt(3)) {
                    case 0 -> hens[0];
                    case 1 -> hens[1];
                    default -> players[1];
                };
                boolean hurt = script.nextBoolean();
                players[0].tickCount = (int) level.time;
                players[0].setLastHurtByMob(culprit);
                if (hurt) {
                    culprit.setLastHurtMob(players[0]);
                }
            }
            case 25 -> level.pois.centers.set(0, SectionPos.of(script.nextInt(5) - 2, 0, script.nextInt(5) - 2));
            case 26 -> mob.trust(script.nextInt(4) != 0 ? players[0] : null);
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
        level.den = true;
        level.keepsBlocks = true;
        level.pois = VillageShell.Pois.create();
        level.getGameRules().set(GameRules.BLOCK_DROPS, false, null);
        MobShell.set(level, Level.class, "random", RandomSource.create(seed + 3));
        HarnessFox mob = HarnessFox.create(level, seed + 1, 7, script);
        mob.ground = true;
        mob.setDeltaMovement(new Vec3(0.0, REST, 0.0));
        mob.setYRot(angle(script));
        mob.yHeadRot = angle(script);
        mob.yBodyRot = angle(script);
        mob.age = script.nextInt(3) == 0 ? -24000 : 0;
        boolean trusting = script.nextBoolean();
        level.pois.centers.add(SectionPos.of(script.nextInt(5) - 2, 0, script.nextInt(5) - 2));
        HarnessFox[] others = new HarnessFox[3];
        for (int index = 0; index < others.length; index++) {
            HarnessFox other = HarnessFox.create(level, seed + 4 + index, 10 + index, script);
            other.moveTo(offset(script, 12.0), 0.0, offset(script, 12.0));
            other.age = index == 1 ? -100 : 0;
            others[index] = other;
        }
        Watcher[] players = new Watcher[2];
        for (int index = 0; index < players.length; index++) {
            Watcher watcher = Watcher.create(level, 20 + index);
            MobShell.set(watcher, Entity.class, "uuid", new java.util.UUID(0L, 20 + index));
            watcher.moveTo(offset(script, 20.0), 0.0, offset(script, 20.0));
            watcher.setYRot(angle(script));
            watcher.setXRot((script.nextFloat() - 0.5F) * 180.0F);
            players[index] = watcher;
            level.entities.add(watcher);
        }
        HarnessFox.Hen[] hens = new HarnessFox.Hen[2];
        for (int index = 0; index < hens.length; index++) {
            HarnessFox.Hen hen = HarnessFox.Hen.create(level, 30 + index);
            hen.moveTo(offset(script, 30.0), 0.0, offset(script, 30.0));
            hens[index] = hen;
        }
        ItemEntity item = MobShell.allocate(ItemEntity.class);
        MobShell.set(item, Entity.class, "level", level);
        MobShell.set(item, Entity.class, "id", 40);
        MobShell.set(item, ItemEntity.class, "pickupDelay", 10);
        MobShell.place(item, offset(script, 12.0), 0.0, offset(script, 12.0), ITEM_SIZE, ITEM_SIZE);
        level.entities.add(item);
        mob.trust(trusting ? players[0] : null);
        mob.install();
        mob.events.clear();
        BodyRotationControl body = new BodyRotationControl(mob);
        double x = 0.5;
        double y = 0.0;
        double z = 0.5;
        for (int tick = 0; tick < ticks; tick++) {
            change(script, level, mob, others, players, hens, item);
            level.time++;
            mob.tickCount++;
            mob.xo = x;
            mob.yo = y;
            mob.zo = z;
            mob.before();
            mob.think();
            mob.after(level.thunder);
            Vec3 delta = mob.getDeltaMovement();
            if (mob.jumpingNow() && mob.ground && delta.y <= 0.0) {
                delta = new Vec3(delta.x, JUMP, delta.z);
            }
            if (!mob.ground || delta.y > 0.0) {
                x += delta.x;
                y += delta.y;
                z += delta.z;
                if (y <= 0.0) {
                    y = 0.0;
                    mob.ground = true;
                    delta = new Vec3(0.0, REST, 0.0);
                } else {
                    mob.ground = false;
                    delta = new Vec3(delta.x * DRAG, (delta.y - GRAVITY) * AIR_DRAG, delta.z * DRAG);
                }
            } else if (mob.zza != 0.0F) {
                if (mob.navigation.navigating) {
                    x += (mob.navigation.target.x - x) * 0.25;
                    z += (mob.navigation.target.z - z) * 0.25;
                }
                x += offset(script, 0.3);
                z += offset(script, 0.3);
            }
            mob.setDeltaMovement(delta);
            mob.moveTo(x, y, z);
            body.clientTick();
            List<String> running = running(mob.goals(), LABELS);
            running.addAll(running(mob.targets(), TARGETS));
            LivingEntity target = mob.getTarget();
            MoveControl<?> move = mob.move();
            out.println(
                seed + " " + tick + " " + bits(mob.getYRot()) + " " + bits(mob.getXRot()) + " " + bits(mob.yHeadRot) + " " + bits(mob.yBodyRot) + " "
                    + bits(mob.getSpeed()) + " " + bits(mob.zza) + " " + bits(mob.xxa) + " " + mob.jumpingNow() + " " + mob.idle() + " "
                    + MobShell.bits(move.getSpeedModifier()) + " " + move.hasWanted() + " " + mob.flags() + " " + bits(mob.crouch()) + " "
                    + MobShell.bits(delta.x) + " " + MobShell.bits(delta.y) + " " + MobShell.bits(delta.z) + " " + MobShell.bits(x) + " "
                    + MobShell.bits(y) + " " + MobShell.bits(z) + " " + mob.ground + " " + (target == null ? -1 : target.getId()) + " "
                    + String.join(",", running) + " | " + String.join(";", mob.events)
            );
            mob.events.clear();
        }
    }
}
