import java.lang.reflect.Field;
import java.lang.reflect.Method;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.animal.bee.Bee;
import net.minecraft.world.entity.animal.frog.Frog;
import net.minecraft.world.entity.animal.happyghast.HappyGhast;
import net.minecraft.world.entity.animal.turtle.Turtle;
import net.minecraft.world.entity.monster.Strider;
import net.minecraft.world.entity.monster.creaking.Creaking;
import net.minecraft.world.entity.monster.warden.Warden;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.pathfinder.NodeEvaluator;
import net.minecraft.world.level.pathfinder.PathFinder;

final class MobClasses {
    static final double FOLLOW_RANGE = 16.0;

    static PathNavigation navigation(String kind, Level level, BlockPos home) {
        Mob mob = switch (kind) {
            case "strider" -> PathShells.allocate(TestStrider.class);
            case "turtle" -> PathShells.allocate(TestTurtle.class);
            case "frog" -> PathShells.allocate(TestFrog.class);
            case "creaking" -> {
                TestCreaking creaking = PathShells.allocate(TestCreaking.class);
                creaking.home = home;
                yield creaking;
            }
            case "warden" -> PathShells.allocate(TestWarden.class);
            case "bee" -> PathShells.allocate(TestBee.class);
            case "baby_ghast" -> PathShells.allocate(TestHappyGhast.class);
            default -> null;
        };
        if (mob == null) {
            return null;
        }
        try {
            Method create = kind.equals("baby_ghast")
                ? HappyGhast.class.getDeclaredMethod("createBabyNavigation", Level.class)
                : Mob.class.getDeclaredMethod("createNavigation", Level.class);
            create.setAccessible(true);
            return (PathNavigation) create.invoke(mob, level);
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException(error);
        }
    }

    static PathFinder finder(PathNavigation navigation) {
        return (PathFinder) field(PathNavigation.class, "pathFinder", navigation);
    }

    static NodeEvaluator evaluator(PathNavigation navigation) {
        return (NodeEvaluator) field(PathNavigation.class, "nodeEvaluator", navigation);
    }

    static void travel(PathNavigation navigation, boolean travelling) {
        Object mob = field(PathNavigation.class, "mob", navigation);
        PathShells.set(mob, Turtle.class, "travelPos", travelling ? BlockPos.ZERO : null);
    }

    static Object field(Class<?> owner, String name, Object target) {
        try {
            Field field = owner.getDeclaredField(name);
            field.setAccessible(true);
            return field.get(target);
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException(error);
        }
    }

    static final class TestStrider extends Strider {
        TestStrider() {
            super(null, null);
        }

        @Override
        public double getAttributeValue(Holder<Attribute> attribute) {
            return MobClasses.FOLLOW_RANGE;
        }

        @Override
        public double getAttributeBaseValue(Holder<Attribute> attribute) {
            return MobClasses.FOLLOW_RANGE;
        }
    }

    static final class TestTurtle extends Turtle {
        TestTurtle() {
            super(null, null);
        }

        @Override
        public double getAttributeValue(Holder<Attribute> attribute) {
            return MobClasses.FOLLOW_RANGE;
        }

        @Override
        public double getAttributeBaseValue(Holder<Attribute> attribute) {
            return MobClasses.FOLLOW_RANGE;
        }
    }

    static final class TestFrog extends Frog {
        TestFrog() {
            super(null, null);
        }

        @Override
        public double getAttributeValue(Holder<Attribute> attribute) {
            return MobClasses.FOLLOW_RANGE;
        }

        @Override
        public double getAttributeBaseValue(Holder<Attribute> attribute) {
            return MobClasses.FOLLOW_RANGE;
        }
    }

    static final class TestCreaking extends Creaking {
        BlockPos home;

        TestCreaking() {
            super(null, null);
        }

        @Override
        public BlockPos getHomePos() {
            return this.home;
        }

        @Override
        public double getAttributeValue(Holder<Attribute> attribute) {
            return MobClasses.FOLLOW_RANGE;
        }

        @Override
        public double getAttributeBaseValue(Holder<Attribute> attribute) {
            return MobClasses.FOLLOW_RANGE;
        }
    }

    static final class TestWarden extends Warden {
        TestWarden() {
            super(null, null);
        }

        @Override
        public double getAttributeValue(Holder<Attribute> attribute) {
            return MobClasses.FOLLOW_RANGE;
        }

        @Override
        public double getAttributeBaseValue(Holder<Attribute> attribute) {
            return MobClasses.FOLLOW_RANGE;
        }
    }

    static final class TestBee extends Bee {
        TestBee() {
            super(null, null);
        }

        @Override
        public double getAttributeValue(Holder<Attribute> attribute) {
            return MobClasses.FOLLOW_RANGE;
        }

        @Override
        public double getAttributeBaseValue(Holder<Attribute> attribute) {
            return MobClasses.FOLLOW_RANGE;
        }
    }

    static final class TestHappyGhast extends HappyGhast {
        TestHappyGhast() {
            super(null, null);
        }

        @Override
        public double getAttributeValue(Holder<Attribute> attribute) {
            return MobClasses.FOLLOW_RANGE;
        }

        @Override
        public double getAttributeBaseValue(Holder<Attribute> attribute) {
            return MobClasses.FOLLOW_RANGE;
        }
    }
}
