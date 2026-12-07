import java.io.PrintStream;
import java.util.EnumSet;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.GoalSelector;

public class GoalParity {
    static RandomSource random;
    static PrintStream out = System.out;
    static int tick;

    static class Scripted extends Goal {
        final String name;
        final boolean interruptable;
        final boolean everyTick;

        Scripted(String name, EnumSet<Goal.Flag> flags, boolean interruptable, boolean everyTick) {
            this.name = name;
            this.interruptable = interruptable;
            this.everyTick = everyTick;
            this.setFlags(flags);
        }

        void say(String event) {
            out.println(tick + " " + this.name + " " + event);
        }

        @Override
        public boolean canUse() {
            boolean result = random.nextInt(4) == 0;
            this.say("canUse " + result);
            return result;
        }

        @Override
        public boolean canContinueToUse() {
            boolean result = random.nextInt(5) != 0;
            this.say("canContinueToUse " + result);
            return result;
        }

        @Override
        public boolean isInterruptable() {
            return this.interruptable;
        }

        @Override
        public boolean requiresUpdateEveryTick() {
            return this.everyTick;
        }

        @Override
        public void start() {
            this.say("start");
        }

        @Override
        public void stop() {
            this.say("stop");
        }

        @Override
        public void tick() {
            this.say("tick");
        }
    }

    public static void main(String[] args) {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        long seed = Long.parseLong(args[0]);
        int ticks = Integer.parseInt(args[1]);
        random = RandomSource.create(seed);
        GoalSelector selector = new GoalSelector();
        Goal.Flag[] all = Goal.Flag.values();
        int goals = 3 + random.nextInt(6);
        for (int index = 0; index < goals; index++) {
            EnumSet<Goal.Flag> flags = EnumSet.noneOf(Goal.Flag.class);
            for (Goal.Flag flag : all) {
                if (random.nextInt(3) == 0) {
                    flags.add(flag);
                }
            }
            int priority = random.nextInt(5);
            boolean interruptable = random.nextInt(4) != 0;
            boolean everyTick = random.nextInt(3) == 0;
            out.println("goal " + index + " priority " + priority + " flags " + flags + " interruptable " + interruptable + " everyTick " + everyTick);
            selector.addGoal(priority, new Scripted("g" + index, flags, interruptable, everyTick));
        }
        for (tick = 0; tick < ticks; tick++) {
            if (random.nextInt(25) == 0) {
                Goal.Flag flag = all[random.nextInt(all.length)];
                boolean enabled = random.nextBoolean();
                out.println(tick + " control " + flag + " " + enabled);
                selector.setControlFlag(flag, enabled);
            }
            if (tick % 2 == 0) {
                selector.tick();
            } else {
                selector.tickRunningGoals(false);
            }
        }
    }
}
