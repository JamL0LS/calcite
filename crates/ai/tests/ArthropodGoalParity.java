import java.io.PrintStream;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.server.Bootstrap;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.phys.Vec3;

public class ArthropodGoalParity {
    static final String[] SILVERFISH_GOALS = {"float", "powderSnow", "wakeFriends", "attack", "merge"};
    static final String[] SILVERFISH_TARGETS = {"hurtBy", "player"};
    static final String[] SPIDER_GOALS = {"float", "avoid", "leap", "attack", "stroll", "lookAtPlayer", "lookAround"};
    static final String[] SPIDER_TARGETS = {"hurtBy", "player", "golem"};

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
            String[] run = args[index].split(":");
            long seed = Long.parseLong(run[1]);
            if (run[0].equals("silverfish")) {
                silverfish(out, seed, ticks);
            } else {
                spider(out, seed, ticks);
            }
        }
    }

    static boolean common(RandomSource script, int roll, MobShell.Shell level, Watcher[] players) {
        switch (roll) {
            case 0, 1, 2 -> {
                Watcher watcher = players[script.nextInt(2)];
                watcher.moveTo(watcher.getX() + offset(script, 4.0), 0.0, watcher.getZ() + offset(script, 4.0));
            }
            case 3 -> players[script.nextInt(2)].spectator = script.nextInt(6) == 0;
            case 4 -> players[script.nextInt(2)].visibility = script.nextBoolean() ? 1.0 : 0.3;
            case 5 -> players[script.nextInt(2)].alive = script.nextInt(6) != 0;
            case 7 -> {
                Watcher watcher = players[script.nextInt(2)];
                watcher.creative = script.nextInt(5) == 0;
                watcher.getAbilities().invulnerable = watcher.creative;
            }
            case 8 -> level.difficulty = script.nextInt(8) == 0 ? Difficulty.PEACEFUL : Difficulty.NORMAL;
            default -> {
                return false;
            }
        }
        return true;
    }

    static Watcher[] players(RandomSource script, MobShell.Shell level, double spread) {
        Watcher[] players = new Watcher[2];
        for (int index = 0; index < players.length; index++) {
            Watcher watcher = Watcher.create(level, 20 + index);
            watcher.moveTo(offset(script, spread), 0.0, offset(script, spread));
            players[index] = watcher;
        }
        return players;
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

    static void silverfish(PrintStream out, long seed, int ticks) {
        RandomSource script = RandomSource.create(seed);
        MobShell.Shell level = MobShell.level(true);
        level.keepsBlocks = true;
        HarnessSilverfish mob = HarnessSilverfish.create(level, seed + 1, 7, script);
        level.log = mob.events;
        mob.ground = true;
        mob.setYRot(angle(script));
        mob.yHeadRot = angle(script);
        mob.yBodyRot = angle(script);
        Watcher[] players = players(script, level, 24.0);
        BodyRotationControl body = new BodyRotationControl(mob);
        double x = 0.5;
        double z = 0.5;
        for (int tick = 0; tick < ticks; tick++) {
            int roll = script.nextInt(20);
            if (!common(script, roll, level, players)) {
                switch (roll) {
                    case 6 -> {
                        mob.hurtBy = players[script.nextInt(2)];
                        mob.hurtByTime = mob.tickCount;
                        mob.notifyHurt();
                    }
                    case 9 -> level.getGameRules().set(GameRules.MOB_GRIEFING, script.nextInt(3) != 0, null);
                    case 10, 11 -> {
                        BlockPos pos = BlockPos.containing(mob.getX() + offset(script, 16.0), script.nextInt(3) - 1, mob.getZ() + offset(script, 16.0));
                        level.placed.put(pos.asLong(), Blocks.INFESTED_STONE.defaultBlockState());
                    }
                    case 12 -> mob.notifyHurt();
                    default -> {
                    }
                }
            }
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
            print(out, seed, tick, mob, running(mob.goals(), SILVERFISH_GOALS), running(mob.targets(), SILVERFISH_TARGETS), mob.events, "");
        }
    }

    static void spider(PrintStream out, long seed, int ticks) {
        RandomSource script = RandomSource.create(seed);
        MobShell.Shell level = MobShell.level(true);
        HarnessSpider mob = HarnessSpider.create(level, seed + 1, 7, script);
        level.log = mob.events;
        mob.ground = true;
        mob.setYRot(angle(script));
        mob.yHeadRot = angle(script);
        mob.yBodyRot = angle(script);
        Watcher[] players = players(script, level, 12.0);
        BodyRotationControl body = new BodyRotationControl(mob);
        double x = 0.5;
        double z = 0.5;
        for (int tick = 0; tick < ticks; tick++) {
            int roll = script.nextInt(20);
            if (!common(script, roll, level, players)) {
                switch (roll) {
                    case 6 -> {
                        mob.hurtBy = players[script.nextInt(2)];
                        mob.hurtByTime = mob.tickCount;
                    }
                    case 9 -> mob.light = script.nextFloat();
                    case 10 -> mob.vehicle = script.nextInt(4) == 0;
                    case 11 -> mob.ground = script.nextInt(3) != 0;
                    case 12 -> mob.setDeltaMovement(offset(script, 1.0), offset(script, 1.0), offset(script, 1.0));
                    default -> {
                    }
                }
            }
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
            Vec3 delta = mob.getDeltaMovement();
            String motion = " " + MobShell.bits(delta.x) + " " + MobShell.bits(delta.y) + " " + MobShell.bits(delta.z);
            print(out, seed, tick, mob, running(mob.goals(), SPIDER_GOALS), running(mob.targets(), SPIDER_TARGETS), mob.events, motion);
        }
    }

    static void print(PrintStream out, long seed, int tick, Mob mob, List<String> goals, List<String> targets, List<String> events, String extra) {
        LivingEntity target = mob.getTarget();
        goals.addAll(targets);
        out.println(
            seed + " " + tick + " " + bits(mob.getYRot()) + " " + bits(mob.getXRot()) + " " + bits(mob.yHeadRot) + " " + bits(mob.yBodyRot) + " "
                + bits(mob.getSpeed()) + " " + bits(mob.zza) + " " + bits(mob.xxa) + " " + ((Jumper) mob).jumpingNow() + " " + ((Jumper) mob).idle() + " "
                + (target == null ? -1 : target.getId()) + extra + " " + String.join(",", goals) + " | " + String.join(";", events)
        );
        events.clear();
    }

    interface Jumper {
        boolean jumpingNow();

        int idle();
    }
}
