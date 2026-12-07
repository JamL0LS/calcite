import java.io.PrintStream;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.ai.control.BodyRotationControl;

public class ControlParity {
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
        for (int index = 1; index < args.length; index++) {
            run(out, Long.parseLong(args[index]), ticks);
        }
    }

    static void run(PrintStream out, long seed, int ticks) {
        RandomSource script = RandomSource.create(seed);
        HarnessPig mob = MobShell.mob(MobShell.level(false), seed, 0);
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
            switch (script.nextInt(12)) {
                case 0 -> mob.look().setLookAt(
                    x + (script.nextDouble() - 0.5) * 16.0, mob.getEyeY() + (script.nextDouble() - 0.5) * 4.0, z + (script.nextDouble() - 0.5) * 16.0
                );
                case 1 -> mob.look().setLookAt(
                    x + (script.nextDouble() - 0.5) * 16.0,
                    mob.getEyeY() + (script.nextDouble() - 0.5) * 4.0,
                    z + (script.nextDouble() - 0.5) * 16.0,
                    script.nextFloat() * 30.0F,
                    script.nextFloat() * 90.0F
                );
                case 2, 3 -> mob.move().setWantedPosition(
                    x + (script.nextDouble() - 0.5) * 10.0, y + script.nextInt(3) - 1, z + (script.nextDouble() - 0.5) * 10.0, 0.5 + script.nextDouble()
                );
                case 4 -> mob.move().strafe(script.nextFloat() * 2.0F - 1.0F, script.nextFloat() * 2.0F - 1.0F);
                case 5 -> mob.navigation.navigating = script.nextBoolean();
                case 6 -> mob.ground = script.nextBoolean();
                case 7 -> mob.move().setWantedPosition(x, y, z, 1.0);
                case 8 -> mob.look().setLookAt(x, mob.getEyeY(), z);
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
            y = script.nextInt(5) * 0.25;
            mob.moveTo(x, y, z);
            body.clientTick();
            out.println(
                seed + " " + tick + " " + bits(mob.getYRot()) + " " + bits(mob.getXRot()) + " " + bits(mob.yHeadRot) + " " + bits(mob.yBodyRot) + " "
                    + bits(mob.getSpeed()) + " " + bits(mob.zza) + " " + bits(mob.xxa) + " " + mob.jumpingNow()
            );
        }
    }
}
