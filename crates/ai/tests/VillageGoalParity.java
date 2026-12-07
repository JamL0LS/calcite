import java.io.PrintStream;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.server.Bootstrap;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import net.minecraft.world.entity.ai.goal.GolemRandomStrollInVillageGoal;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.goal.LookAtPlayerGoal;
import net.minecraft.world.entity.ai.goal.MoveBackToVillageGoal;
import net.minecraft.world.entity.ai.goal.MoveThroughVillageGoal;
import net.minecraft.world.entity.ai.goal.OfferFlowerGoal;
import net.minecraft.world.entity.ai.goal.OpenDoorGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.StrollThroughVillageGoal;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.ai.goal.target.DefendVillageTargetGoal;
import net.minecraft.world.entity.player.Player;

public class VillageGoalParity {
    static final String[] GOLEM_GOALS = {"back", "stroll", "flower", "lookAtPlayer", "lookAround"};
    static final String[] WALKER_GOALS = {"through", "wander", "door", "lookAround"};
    static final String[] TARGETS = {"defend"};
    static final int VILLAGERS = 3;
    static final int POIS = 10;
    static final int[] REPUTATIONS = {0, -40, -100, -160};

    static boolean doors;

    static String bits(float value) {
        return Integer.toString(Float.floatToRawIntBits(value));
    }

    static float angle(RandomSource script) {
        return (script.nextFloat() - 0.5F) * 720.0F;
    }

    static double offset(RandomSource script, double spread) {
        return (script.nextDouble() - 0.5) * spread;
    }

    static int around(RandomSource script, int spread) {
        return script.nextInt(spread * 2 + 1) - spread;
    }

    public static void main(String[] args) {
        PrintStream out = System.out;
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        VillageShell.bindTags();
        boolean golem = args[0].equals("golem");
        int ticks = Integer.parseInt(args[1]);
        for (int index = 2; index < args.length; index++) {
            run(out, golem, Long.parseLong(args[index]), ticks);
        }
    }

    static BlockPos poiPos(RandomSource script) {
        return new BlockPos(around(script, 40), script.nextInt(3), around(script, 40));
    }

    static void addPoi(RandomSource script, VillageShell.Pois pois) {
        pois.add(poiPos(script), script.nextInt(3), script.nextInt(3) != 0);
    }

    static SectionPos center(RandomSource script) {
        return SectionPos.of(around(script, 3), 0, around(script, 3));
    }

    static void change(RandomSource script, MobShell.Shell level, HarnessIronGolem mob, HarnessVillager[] villagers, Watcher[] players) {
        VillageShell.Pois pois = level.pois;
        switch (script.nextInt(30)) {
            case 0 -> {
                HarnessVillager villager = villagers[script.nextInt(VILLAGERS)];
                villager.moveTo(villager.getX() + offset(script, 8.0), 0.0, villager.getZ() + offset(script, 8.0));
            }
            case 1 -> villagers[script.nextInt(VILLAGERS)].wantsGolem = script.nextBoolean();
            case 2 -> villagers[script.nextInt(VILLAGERS)].reputation.put(20 + script.nextInt(2), REPUTATIONS[script.nextInt(REPUTATIONS.length)]);
            case 3 -> villagers[script.nextInt(VILLAGERS)].alive = script.nextInt(6) != 0;
            case 4, 5 -> {
                Watcher watcher = players[script.nextInt(2)];
                watcher.moveTo(watcher.getX() + offset(script, 8.0), 0.0, watcher.getZ() + offset(script, 8.0));
            }
            case 6 -> {
                Watcher watcher = players[script.nextInt(2)];
                watcher.creative = script.nextInt(5) == 0;
                watcher.getAbilities().invulnerable = watcher.creative;
            }
            case 7 -> level.dark = script.nextInt(3) == 0;
            case 8 -> pois.centers.set(script.nextInt(pois.centers.size()), center(script));
            case 9 -> {
                pois.records.remove(script.nextInt(pois.records.size()));
                addPoi(script, pois);
            }
            case 10 -> mob.setTarget(null);
            case 11 -> mob.moveTo(mob.getX() + offset(script, 24.0), 0.0, mob.getZ() + offset(script, 24.0));
            case 12 -> mob.horizontalCollision = script.nextInt(3) != 0;
            case 13 -> {
                BlockPos at = mob.blockPosition();
                level.door = new BlockPos(at.getX() + around(script, 2), 1, at.getZ() + around(script, 2));
                level.doorOpen = script.nextInt(4) == 0;
            }
            case 14 -> doors = script.nextBoolean();
            case 15 -> mob.setNoActionTime(0);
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

    static void register(boolean golem, long seed, HarnessIronGolem mob) {
        if (golem) {
            mob.goals().addGoal(2, new MoveBackToVillageGoal(mob, 0.6, false));
            mob.goals().addGoal(4, new GolemRandomStrollInVillageGoal(mob, 0.6));
            mob.goals().addGoal(5, new OfferFlowerGoal(mob));
            mob.goals().addGoal(7, new LookAtPlayerGoal(mob, Player.class, 6.0F));
            mob.goals().addGoal(8, new RandomLookAroundGoal(mob));
            mob.targets().addGoal(1, new DefendVillageTargetGoal(mob));
            return;
        }
        mob.goals().addGoal(1, new MoveThroughVillageGoal(mob, 1.0, true, 4, () -> doors));
        mob.goals().addGoal(2, new StrollThroughVillageGoal(mob, 30));
        mob.goals().addGoal(3, new OpenDoorGoal(mob, seed % 2 == 0));
        mob.goals().addGoal(8, new RandomLookAroundGoal(mob));
    }

    static void run(PrintStream out, boolean golem, long seed, int ticks) {
        RandomSource script = RandomSource.create(seed);
        MobShell.Shell level = MobShell.level(true);
        MobShell.set(level, net.minecraft.world.level.Level.class, "random", RandomSource.create(seed + 2));
        level.pois = VillageShell.Pois.create();
        doors = false;
        HarnessIronGolem mob = HarnessIronGolem.create(level, seed + 1, 7, script);
        mob.navigation = VillageShell.Navigation.create(level, mob, mob.events, script);
        MobShell.set(mob, Mob.class, "navigation", mob.navigation);
        level.log = mob.events;
        register(golem, seed, mob);
        String[] goals = golem ? GOLEM_GOALS : WALKER_GOALS;
        mob.setYRot(angle(script));
        mob.yHeadRot = angle(script);
        mob.yBodyRot = angle(script);
        for (int index = 0; index < 2; index++) {
            level.pois.centers.add(center(script));
        }
        for (int index = 0; index < POIS; index++) {
            addPoi(script, level.pois);
        }
        HarnessVillager[] villagers = new HarnessVillager[VILLAGERS];
        for (int index = 0; index < VILLAGERS; index++) {
            villagers[index] = HarnessVillager.create(level, 30 + index, offset(script, 8.0), offset(script, 8.0));
            villagers[index].wantsGolem = script.nextBoolean();
        }
        Watcher[] players = new Watcher[2];
        for (int index = 0; index < players.length; index++) {
            Watcher watcher = Watcher.create(level, 20 + index);
            watcher.moveTo(offset(script, 16.0), 0.0, offset(script, 16.0));
            players[index] = watcher;
        }
        BodyRotationControl body = new BodyRotationControl(mob);
        for (int tick = 0; tick < ticks; tick++) {
            change(script, level, mob, villagers, players);
            level.time++;
            mob.tickCount++;
            mob.xo = mob.getX();
            mob.yo = 0.0;
            mob.zo = mob.getZ();
            mob.think();
            if (mob.zza != 0.0F) {
                mob.moveTo(mob.getX() + offset(script, 0.6), 0.0, mob.getZ() + offset(script, 0.6));
            }
            body.clientTick();
            LivingEntity target = mob.getTarget();
            List<String> running = running(mob.goals(), goals);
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
