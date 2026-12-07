import java.io.PrintStream;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.ai.goal.LlamaFollowCaravanGoal;
import net.minecraft.world.entity.ai.goal.RandomLookAroundGoal;
import net.minecraft.world.entity.ai.goal.WaterAvoidingRandomStrollGoal;
import net.minecraft.world.entity.ai.goal.WrappedGoal;
import net.minecraft.world.entity.animal.equine.Llama;

public class LlamaGoalParity {
    static final String[] GOALS = {"caravan", "stroll", "lookAround"};
    static final int OTHERS = 5;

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
        PrintStream err = System.err;
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        int ticks = Integer.parseInt(args[0]);
        try {
            for (int index = 1; index < args.length; index++) {
                run(out, Long.parseLong(args[index]), ticks);
            }
        } catch (Throwable error) {
            err.println("failure " + error.getClass().getName() + " " + error.getMessage());
            for (StackTraceElement frame : error.getStackTrace()) {
                err.println("  " + frame);
            }
            throw error;
        }
    }

    static void change(RandomSource script, HarnessLlama mob, HarnessLlama[] llamas) {
        switch (script.nextInt(16)) {
            case 0, 1 -> {
                HarnessLlama llama = llamas[script.nextInt(OTHERS)];
                llama.moveTo(llama.getX() + offset(script, 8.0), 0.0, llama.getZ() + offset(script, 8.0));
            }
            case 2 -> llamas[script.nextInt(OTHERS)].leashed = script.nextInt(3) == 0;
            case 3 -> {
                HarnessLlama llama = llamas[script.nextInt(OTHERS)];
                int head = script.nextInt(OTHERS + 1);
                llama.leaveCaravan();
                Llama joined = head == OTHERS ? mob : llamas[head];
                if (joined != llama) {
                    llama.joinCaravan(joined);
                }
            }
            case 4 -> llamas[script.nextInt(OTHERS)].leaveCaravan();
            case 5 -> llamas[script.nextInt(OTHERS)].alive = script.nextInt(6) != 0;
            case 6 -> mob.leashed = script.nextInt(5) == 0;
            case 7 -> mob.fenced = script.nextBoolean();
            case 8 -> {
                HarnessLlama llama = llamas[script.nextInt(OTHERS)];
                llama.moveTo(llama.getX() + offset(script, 60.0), 0.0, llama.getZ() + offset(script, 60.0));
            }
            default -> {
            }
        }
    }

    static List<String> running(GoalSelector selector) {
        List<String> running = new ArrayList<>();
        int index = 0;
        for (WrappedGoal goal : selector.getAvailableGoals()) {
            if (goal.isRunning()) {
                running.add(GOALS[index]);
            }
            index++;
        }
        return running;
    }

    static int id(Llama llama) {
        return llama == null ? -1 : llama.getId();
    }

    static void run(PrintStream out, long seed, int ticks) {
        RandomSource script = RandomSource.create(seed);
        MobShell.Shell level = MobShell.level(true);
        HarnessLlama mob = HarnessLlama.create(level, seed + 1, 7, script);
        GoalSelector goals = mob.goals();
        goals.addGoal(2, new LlamaFollowCaravanGoal(mob, 2.1F));
        goals.addGoal(7, new WaterAvoidingRandomStrollGoal(mob, 0.7));
        goals.addGoal(9, new RandomLookAroundGoal(mob));
        mob.setYRot(angle(script));
        mob.yHeadRot = angle(script);
        mob.yBodyRot = angle(script);
        HarnessLlama[] llamas = new HarnessLlama[OTHERS];
        for (int index = 0; index < OTHERS; index++) {
            HarnessLlama llama = HarnessLlama.create(level, seed + 10 + index, 30 + index, script);
            llama.moveTo(offset(script, 20.0), 0.0, offset(script, 20.0));
            llamas[index] = llama;
        }
        BodyRotationControl body = new BodyRotationControl(mob);
        double x = 0.5;
        double z = 0.5;
        for (int tick = 0; tick < ticks; tick++) {
            change(script, mob, llamas);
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
            StringBuilder caravans = new StringBuilder();
            for (HarnessLlama llama : llamas) {
                caravans.append(id(llama.getCaravanHead())).append(llama.hasCaravanTail() ? "t" : "").append(",");
            }
            out.println(
                seed + " " + tick + " " + bits(mob.getYRot()) + " " + bits(mob.getXRot()) + " " + bits(mob.yHeadRot) + " " + bits(mob.yBodyRot) + " "
                    + bits(mob.getSpeed()) + " " + bits(mob.zza) + " " + bits(mob.xxa) + " " + mob.jumpingNow() + " " + id(mob.getCaravanHead())
                    + (mob.hasCaravanTail() ? "t" : "") + " " + caravans + " " + String.join(",", running(goals)) + " | " + String.join(";", mob.events)
            );
            mob.events.clear();
        }
    }
}
