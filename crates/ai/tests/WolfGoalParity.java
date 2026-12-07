import java.io.PrintStream;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityReference;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.gamerules.GameRules;

public class WolfGoalParity {
    static final String[] GOALS = {"float", "panic", "sit", "avoid", "leap", "melee", "follow", "breed", "stroll", "beg", "lookAtPlayer", "lookAround"};
    static final String[] TARGETS = {"ownerHurtBy", "ownerHurt", "hurtBy", "angry", "prey", "turtle", "skeleton", "reset"};
    static final double OWNER_SPREAD = 16.0;
    static final double OWNER_REACH_SQR = 132.25;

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
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        int ticks = Integer.parseInt(args[0]);
        for (int index = 1; index < args.length; index++) {
            run(out, Long.parseLong(args[index]), ticks);
        }
    }

    static void placeOwner(RandomSource script, HarnessWolf mob, Master master) {
        master.moveTo(mob.getX() + offset(script, OWNER_SPREAD), 0.0, mob.getZ() + offset(script, OWNER_SPREAD));
    }

    static void change(RandomSource script, MobShell.Shell level, HarnessWolf mob, Watcher[] players, Master master) {
        switch (script.nextInt(20)) {
            case 0, 1, 2 -> {
                Watcher watcher = players[script.nextInt(2)];
                watcher.moveTo(watcher.getX() + offset(script, 4.0), 0.0, watcher.getZ() + offset(script, 4.0));
            }
            case 3 -> players[script.nextInt(2)].spectator = script.nextInt(6) == 0;
            case 4 -> players[script.nextInt(2)].main = script.nextBoolean() ? stack(Items.BONE) : ItemStack.EMPTY;
            case 5 -> placeOwner(script, mob, master);
            case 6 -> {
                master.hurtBy = players[script.nextInt(2)];
                master.hurtByTime = mob.tickCount;
                master.retaliates = script.nextInt(4) != 0;
            }
            case 7 -> {
                master.hurt = players[script.nextInt(2)];
                master.hurtTime = mob.tickCount;
            }
            case 8 -> {
                mob.tame = script.nextInt(3) != 0;
                mob.owner = mob.tame ? master : null;
            }
            case 9 -> mob.setOrderedToSit(script.nextBoolean());
            case 10 -> mob.setLastHurtByMob(players[script.nextInt(2)]);
            case 11 -> level.getGameRules().set(GameRules.UNIVERSAL_ANGER, script.nextInt(4) == 0, null);
            case 12 -> {
                mob.angerEnd = script.nextBoolean() ? level.time + script.nextInt(200) : -1L;
                int target = script.nextInt(3);
                mob.setPersistentAngerTarget(target == 2 ? null : EntityReference.of((LivingEntity) players[target]));
            }
            case 13 -> mob.ground = script.nextInt(6) != 0;
            case 14 -> mob.water = script.nextInt(8) == 0;
            case 15 -> mob.leashed = script.nextInt(6) == 0;
            case 16 -> master.spectator = script.nextInt(8) == 0;
            case 17 -> level.difficulty = script.nextInt(8) == 0 ? Difficulty.PEACEFUL : Difficulty.NORMAL;
            default -> {
            }
        }
        if (mob.distanceToSqr(master) >= OWNER_REACH_SQR) {
            placeOwner(script, mob, master);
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
        HarnessWolf mob = HarnessWolf.create(level, seed + 1, 7, script);
        mob.ground = true;
        mob.tame = true;
        mob.setYRot(angle(script));
        mob.yHeadRot = angle(script);
        mob.yBodyRot = angle(script);
        Watcher[] players = new Watcher[2];
        for (int index = 0; index < players.length; index++) {
            Watcher watcher = Watcher.create(level, 20 + index);
            MobShell.set(watcher, Entity.class, "uuid", new UUID(0L, 20 + index));
            watcher.moveTo(offset(script, 24.0), 0.0, offset(script, 24.0));
            players[index] = watcher;
        }
        Master master = Master.create(level, 30);
        placeOwner(script, mob, master);
        mob.owner = master;
        BodyRotationControl body = new BodyRotationControl(mob);
        double x = 0.5;
        double z = 0.5;
        for (int tick = 0; tick < ticks; tick++) {
            change(script, level, mob, players, master);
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
                    + (target == null ? -1 : target.getId()) + " " + MobShell.bits(mob.getDeltaMovement().x) + " " + MobShell.bits(mob.getDeltaMovement().y) + " "
                    + MobShell.bits(mob.getDeltaMovement().z) + " " + String.join(",", running) + " | " + String.join(";", mob.events)
            );
            mob.events.clear();
        }
    }
}
