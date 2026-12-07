import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.control.Control;
import net.minecraft.world.entity.ai.control.MoveControl;

public class RotationParity {
    static class Probe extends MoveControl<Mob> {
        Probe() {
            super(null);
        }

        float lerp(float from, float to, float max) {
            return this.rotlerp(from, to, max);
        }
    }

    static float angle(RandomSource random) {
        return switch (random.nextInt(6)) {
            case 0 -> 0.0F;
            case 1 -> -0.0F;
            case 2 -> (random.nextFloat() - 0.5F) * 720.0F;
            case 3 -> (random.nextFloat() - 0.5F) * 100000.0F;
            case 4 -> random.nextInt(9) * 45.0F - 180.0F;
            default -> (random.nextFloat() - 0.5F) * 360.0F;
        };
    }

    static String bits(float value) {
        return Integer.toString(Float.floatToRawIntBits(value));
    }

    public static void main(String[] args) {
        RandomSource random = RandomSource.create(Long.parseLong(args[0]));
        int count = Integer.parseInt(args[1]);
        Control control = new Control() {
        };
        Probe probe = new Probe();
        for (int index = 0; index < count; index++) {
            float from = angle(random);
            float to = angle(random);
            float max = random.nextInt(4) == 0 ? 0.0F : random.nextFloat() * 120.0F;
            String inputs = bits(from) + " " + bits(to) + " " + bits(max);
            System.out.println("difference " + inputs + "=" + bits(Mth.degreesDifference(from, to)));
            System.out.println("towards " + inputs + "=" + bits(control.rotateTowards(from, to, max)));
            System.out.println("necessary " + inputs + "=" + bits(Mth.rotateIfNecessary(from, to, max)));
            System.out.println("rotlerp " + inputs + "=" + bits(probe.lerp(from, to, max)));
        }
    }
}
