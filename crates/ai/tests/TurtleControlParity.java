import java.io.PrintStream;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.server.Bootstrap;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import net.minecraft.world.phys.Vec3;

public class TurtleControlParity {
    static String bits(float value) {
        return Integer.toString(Float.floatToRawIntBits(value));
    }

    static float angle(RandomSource script) {
        return (script.nextFloat() - 0.5F) * 720.0F;
    }

    public static void main(String[] args) {
        PrintStream out = System.out;
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        int ticks = Integer.parseInt(args[0]);
        try {
            for (int index = 1; index < args.length; index++) {
                run(out, Long.parseLong(args[index]), ticks);
            }
        } catch (Throwable error) {
            System.err.println("failure " + error.getClass().getName() + " " + error.getMessage());
            for (StackTraceElement frame : error.getStackTrace()) {
                System.err.println("  " + frame);
            }
            throw error;
        }
    }

    static void run(PrintStream out, long seed, int ticks) {
        RandomSource script = RandomSource.create(seed);
        HarnessTurtle mob = HarnessTurtle.create(MobShell.level(false), seed);
        BodyRotationControl body = new BodyRotationControl(mob);
        mob.setYRot(angle(script));
        mob.yHeadRot = angle(script);
        mob.yBodyRot = angle(script);
        double x = 0.5;
        double y = 0.0;
        double z = 0.5;
        for (int tick = 0; tick < ticks; tick++) {
            mob.xo = x;
            mob.yo = y;
            mob.zo = z;
            switch (script.nextInt(14)) {
                case 0 -> mob.look().setLookAt(
                    x + (script.nextDouble() - 0.5) * 16.0, mob.getEyeY() + (script.nextDouble() - 0.5) * 4.0, z + (script.nextDouble() - 0.5) * 16.0
                );
                case 1, 2, 3 -> mob.move().setWantedPosition(
                    x + (script.nextDouble() - 0.5) * 10.0, y + (script.nextDouble() - 0.5) * 6.0, z + (script.nextDouble() - 0.5) * 10.0, 0.5 + script.nextDouble()
                );
                case 4 -> mob.navigation.navigating = script.nextInt(4) != 0;
                case 5 -> mob.ground = script.nextBoolean();
                case 6 -> mob.water = script.nextInt(3) != 0;
                case 7 -> mob.setHomePos(new BlockPos(script.nextInt(49) - 24, script.nextInt(9) - 4, script.nextInt(49) - 24));
                case 8 -> mob.baby(script.nextInt(3) == 0);
                case 9 -> mob.setDeltaMovement(Vec3.ZERO);
                case 10 -> mob.move().setWait();
                case 11 -> mob.setSpeed(script.nextFloat());
                case 12 -> mob.move().setWantedPosition(x, y, z, 1.0);
                default -> {
                }
            }
            mob.move().tick();
            mob.look().tick();
            mob.jump().tick();
            if (script.nextInt(3) != 0) {
                x += (script.nextDouble() - 0.5) * 0.4;
                z += (script.nextDouble() - 0.5) * 0.4;
            }
            y += (script.nextDouble() - 0.5) * 0.3;
            mob.moveTo(x, y, z);
            body.clientTick();
            Vec3 delta = mob.getDeltaMovement();
            out.println(
                seed + " " + tick + " " + bits(mob.getYRot()) + " " + bits(mob.getXRot()) + " " + bits(mob.yHeadRot) + " " + bits(mob.yBodyRot) + " "
                    + bits(mob.getSpeed()) + " " + bits(mob.zza) + " " + bits(mob.xxa) + " " + mob.jumpingNow() + " " + mob.move().hasWanted() + " "
                    + MobShell.bits(delta.x) + " " + MobShell.bits(delta.y) + " " + MobShell.bits(delta.z)
            );
        }
    }
}
