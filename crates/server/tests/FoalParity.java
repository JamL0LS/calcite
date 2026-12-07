import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import net.minecraft.world.entity.animal.equine.Donkey;
import net.minecraft.world.entity.animal.equine.Horse;

public class FoalParity extends TickShell {
    static final int SEEDS = 400;
    static final double[][] STATS = {{15.0, 30.0, 22.5, 40.0}, {0.4, 1.0, 0.7, 1.2}, {0.1125, 0.3375, 0.225, 0.05}};

    public static void main(String[] args) throws Exception {
        try {
            run();
        } catch (Throwable error) {
            for (Throwable cause = error; cause != null; cause = cause.getCause()) {
                out.println("failure " + cause);
                for (StackTraceElement element : cause.getStackTrace()) {
                    out.println("failure   at " + element);
                }
            }
            throw error;
        }
    }

    static void stats(AbstractHorse horse, int pick) {
        horse.getAttribute(Attributes.MAX_HEALTH).setBaseValue(STATS[0][pick]);
        horse.getAttribute(Attributes.JUMP_STRENGTH).setBaseValue(STATS[1][pick]);
        horse.getAttribute(Attributes.MOVEMENT_SPEED).setBaseValue(STATS[2][pick]);
    }

    static String describe(AgeableMob baby) throws Exception {
        java.lang.reflect.Method getter = Horse.class.getDeclaredMethod("getTypeVariant");
        getter.setAccessible(true);
        String variant = baby instanceof Horse horse ? String.valueOf(getter.invoke(horse)) : "none";
        AbstractHorse foal = (AbstractHorse) baby;
        return foal.getType().builtInRegistryHolder().key().identifier() + " " + variant
            + " " + Double.doubleToRawLongBits(foal.getAttributeBaseValue(Attributes.MAX_HEALTH))
            + " " + Double.doubleToRawLongBits(foal.getAttributeBaseValue(Attributes.JUMP_STRENGTH))
            + " " + Double.doubleToRawLongBits(foal.getAttributeBaseValue(Attributes.MOVEMENT_SPEED));
    }

    static void run() throws Exception {
        setUp();
        ShellLevel level = level("overworld", "minecraft:plains", 63);
        for (int seed = 0; seed < SEEDS; seed++) {
            Horse mother = new Horse(EntityTypes.HORSE, level);
            Horse father = new Horse(EntityTypes.HORSE, level);
            java.lang.reflect.Method setter = Horse.class.getDeclaredMethod("setTypeVariant", int.class);
            setter.setAccessible(true);
            setter.invoke(mother, seed % 7 | (seed % 5) << 8);
            setter.invoke(father, (seed * 3 + 1) % 7 | ((seed / 5) % 5) << 8);
            stats(mother, seed % 4);
            stats(father, (seed / 4) % 4);
            mother.getRandom().setSeed(seed);
            out.println(seed + " " + describe(mother.getBreedOffspring(level, father)));
            Donkey donkey = new Donkey(EntityTypes.DONKEY, level);
            Donkey jack = new Donkey(EntityTypes.DONKEY, level);
            stats(donkey, (seed / 16) % 4);
            stats(jack, seed % 4);
            donkey.getRandom().setSeed(seed);
            out.println(seed + " " + describe(donkey.getBreedOffspring(level, father)));
            donkey.getRandom().setSeed(seed);
            out.println(seed + " " + describe(donkey.getBreedOffspring(level, jack)));
            mother.getRandom().setSeed(seed);
            out.println(seed + " " + describe(mother.getBreedOffspring(level, jack)));
        }
    }
}
