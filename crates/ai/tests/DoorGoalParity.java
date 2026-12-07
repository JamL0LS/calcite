import java.io.PrintStream;
import java.util.List;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.server.Bootstrap;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.level.gamerules.GameRules;
import net.minecraft.world.level.pathfinder.Node;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.phys.Vec3;

public class DoorGoalParity {
    public static void main(String[] args) {
        PrintStream out = System.out;
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        int ticks = Integer.parseInt(args[0]);
        for (int index = 1; index < args.length; index++) {
            run(out, Long.parseLong(args[index]), ticks);
        }
    }

    static int around(RandomSource script, int spread) {
        return script.nextInt(spread * 2 + 1) - spread;
    }

    static void change(RandomSource script, MobShell.Shell level, HarnessZombie mob) {
        switch (script.nextInt(40)) {
            case 0 -> mob.horizontalCollision = script.nextInt(4) != 0;
            case 1 -> {
                int x = around(script, 2);
                int z = around(script, 2);
                level.door = new BlockPos(x, 1, z);
                level.doorOpen = script.nextInt(5) == 0;
            }
            case 2 -> level.difficulty = script.nextInt(5) == 0 ? Difficulty.NORMAL : Difficulty.HARD;
            case 3 -> {
                mob.navigation.navigating = script.nextInt(4) != 0;
                int x = around(script, 1);
                int z = around(script, 1);
                mob.navigation.followed = new Path(List.of(new Node(x, 0, z)), new BlockPos(x, 0, z), true);
                mob.navigation.target = new Vec3(x, 0.0, z);
            }
            case 4 -> {
                double x = 0.5 + (script.nextDouble() - 0.5) * 1.5;
                double z = 0.5 + (script.nextDouble() - 0.5) * 1.5;
                mob.moveTo(x, 0.0, z);
            }
            case 5 -> level.getGameRules().set(GameRules.MOB_GRIEFING, script.nextInt(6) != 0, null);
            case 6 -> mob.swingingNow = script.nextBoolean();
            default -> {
            }
        }
    }

    static void run(PrintStream out, long seed, int ticks) {
        RandomSource script = RandomSource.create(seed);
        MobShell.Shell level = MobShell.level(true);
        HarnessZombie mob = HarnessZombie.create(level, seed + 1, 7, script);
        level.log = mob.events;
        level.difficulty = Difficulty.HARD;
        MobShell.set(mob, Mob.class, "goalSelector", new GoalSelector());
        MobShell.set(mob, Mob.class, "targetSelector", new GoalSelector());
        mob.breakDoors();
        for (int tick = 0; tick < ticks; tick++) {
            change(script, level, mob);
            level.time++;
            mob.tickCount++;
            mob.think();
            boolean running = mob.goals().getAvailableGoals().stream().anyMatch(WrappedGoal::isRunning);
            out.println(seed + " " + tick + " " + running + " | " + String.join(";", mob.events));
            mob.events.clear();
        }
    }
}
