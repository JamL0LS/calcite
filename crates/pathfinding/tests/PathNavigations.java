import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.ai.control.MoveControl;
import net.minecraft.world.entity.ai.navigation.AmphibiousPathNavigation;
import net.minecraft.world.entity.ai.navigation.FlyingPathNavigation;
import net.minecraft.world.entity.ai.navigation.GroundPathNavigation;
import net.minecraft.world.entity.ai.navigation.PathNavigation;
import net.minecraft.world.entity.ai.navigation.WallClimberNavigation;
import net.minecraft.world.entity.ai.navigation.WaterBoundPathNavigation;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.pathfinder.PathType;

final class PathNavigations {
    static final class Navigator {
        TestMob mob;
        PathNavigation navigation;
    }

    static Navigator create(PathShells.ShellLevel level, String[] words) {
        Navigator navigator = new Navigator();
        long seed = 0L;
        for (int i = 5; i < words.length; i++) {
            if (words[i].startsWith("seed=")) {
                seed = Long.parseLong(words[i].substring(5));
            }
        }
        boolean dolphin = words[2].equals("dolphin");
        navigator.mob = PathShells.mob(level, dolphin ? EntityTypes.DOLPHIN : EntityTypes.PIG, Float.parseFloat(words[3]), Float.parseFloat(words[4]), seed);
        TestMob mob = navigator.mob;
        for (int i = 5; i < words.length; i++) {
            String word = words[i];
            if (word.startsWith("step=")) {
                mob.step = Float.parseFloat(word.substring(5));
            } else if (word.startsWith("fall=")) {
                mob.fall = Integer.parseInt(word.substring(5));
            } else if (word.startsWith("malus.")) {
                String[] parts = word.substring(6).split("=");
                mob.setPathfindingMalus(PathType.valueOf(parts[0].toUpperCase()), Float.parseFloat(parts[1]));
            } else if (word.startsWith("follow=")) {
                mob.followRange = Double.parseDouble(word.substring(7));
            } else if (word.startsWith("speed=")) {
                mob.speed = Float.parseFloat(word.substring(6));
            } else {
                switch (word) {
                    case "ground" -> mob.ground = true;
                    case "water" -> mob.water = true;
                    case "floatable" -> mob.floatable = true;
                    case "lava_walker" -> mob.lavaWalker = true;
                    case "liquid" -> mob.liquid = true;
                    case "passenger" -> mob.passenger = true;
                    default -> {
                    }
                }
            }
        }
        navigator.navigation = switch (words[2]) {
            case "ground" -> new GroundPathNavigation(mob, level);
            case "climber" -> new WallClimberNavigation(mob, level);
            case "water", "dolphin" -> new WaterBoundPathNavigation(mob, level);
            case "flying" -> new FlyingPathNavigation(mob, level);
            case "amphibious" -> new AmphibiousPathNavigation(mob, level);
            default -> {
                PathNavigation classNavigation = MobClasses.navigation(words[2], level, null);
                if (classNavigation == null) {
                    throw new IllegalArgumentException("unknown navigation " + words[2]);
                }
                yield classNavigation;
            }
        };
        for (int i = 5; i < words.length; i++) {
            String word = words[i];
            switch (word) {
                case "open_doors" -> navigator.navigation.setCanOpenDoors(true);
                case "float" -> navigator.navigation.setCanFloat(true);
                case "fences" -> ((GroundPathNavigation) navigator.navigation).setCanWalkOverFences(true);
                case "avoid_sun" -> ((GroundPathNavigation) navigator.navigation).setAvoidSun(true);
                case "below_surface" -> ((GroundPathNavigation) navigator.navigation).setCanPathToTargetsBelowSurface(true);
                default -> {
                    if (word.startsWith("required=")) {
                        navigator.navigation.setRequiredPathLength(Float.parseFloat(word.substring(9)));
                    }
                }
            }
        }
        return navigator;
    }

    static void printPath(String label, Navigator navigator) {
        Path path = navigator.navigation.getPath();
        PathParity.print(label, path);
        if (path != null) {
            PathParity.out.println(label + " index=" + path.getNextNodeIndex());
        }
    }

    static String bits(double value) {
        return Long.toString(Double.doubleToRawLongBits(value));
    }

    static void printTick(String name, int step, Navigator navigator) {
        PathNavigation navigation = navigator.navigation;
        Path path = navigation.getPath();
        long index = path == null ? -1 : path.getNextNodeIndex();
        long nodes = path == null ? -1 : path.getNodeCount();
        MoveControl<?> control = navigator.mob.getMoveControl();
        PathParity.out.println("tick " + name + " " + step + " done=" + navigation.isDone() + " index=" + index + " nodes=" + nodes
            + " wanted=" + bits(control.getWantedX()) + "," + bits(control.getWantedY()) + "," + bits(control.getWantedZ()) + ","
            + bits(control.getSpeedModifier()) + " stuck=" + navigation.isStuck() + " waypoint=" + Float.floatToRawIntBits(navigation.getMaxDistanceToWaypoint()));
    }

    static BlockPos block(String[] words) {
        return new BlockPos(Integer.parseInt(words[2]), Integer.parseInt(words[3]), Integer.parseInt(words[4]));
    }

    static boolean run(PathShells.ShellLevel level, Map<String, Navigator> navigators, String[] words) {
        switch (words[0]) {
            case "navmob" -> {
                navigators.put(words[1], create(level, words));
                return true;
            }
            case "time" -> {
                level.gameTime = Long.parseLong(words[1]);
                return true;
            }
            default -> {
            }
        }
        Navigator navigator = navigators.get(words[1]);
        if (navigator == null) {
            return false;
        }
        PathNavigation navigation = navigator.navigation;
        String label = "navpath " + words[1];
        switch (words[0]) {
            case "at" -> navigator.mob.moveTo(Double.parseDouble(words[2]), Double.parseDouble(words[3]), Double.parseDouble(words[4]));
            case "flags" -> {
                for (int i = 2; i < words.length; i++) {
                    String[] parts = words[i].split("=");
                    boolean value = parts[1].equals("1");
                    switch (parts[0]) {
                        case "ground" -> navigator.mob.ground = value;
                        case "water" -> navigator.mob.water = value;
                        case "floatable" -> navigator.mob.floatable = value;
                        case "liquid" -> navigator.mob.liquid = value;
                        case "passenger" -> navigator.mob.passenger = value;
                        default -> throw new IllegalArgumentException("unknown flag " + parts[0]);
                    }
                }
            }
            case "moveto" -> {
                boolean moved = navigation.moveTo(
                    Double.parseDouble(words[2]), Double.parseDouble(words[3]), Double.parseDouble(words[4]), Integer.parseInt(words[5]), Double.parseDouble(words[6])
                );
                PathParity.out.println("moveto " + words[1] + "=" + moved);
                printPath(label, navigator);
            }
            case "movetoentity" -> {
                TestMob target = PathShells.mob(level, EntityTypes.PIG, 0.6F, 1.8F, 0L);
                target.moveTo(Integer.parseInt(words[2]) + 0.5, Integer.parseInt(words[3]), Integer.parseInt(words[4]) + 0.5);
                boolean moved = navigation.moveTo(target, Double.parseDouble(words[5]));
                PathParity.out.println("movetoentity " + words[1] + "=" + moved);
                printPath(label, navigator);
            }
            case "movetoany" -> {
                Set<BlockPos> targets = new LinkedHashSet<>();
                for (int i = 4; i < words.length; i++) {
                    targets.add(PathParity.position(words[i]));
                }
                Path path = navigation.createPath(targets, Integer.parseInt(words[2]));
                boolean moved = navigation.moveTo(path, Double.parseDouble(words[3]));
                PathParity.out.println("movetoany " + words[1] + "=" + moved);
                printPath(label, navigator);
            }
            case "tick" -> {
                int count = Integer.parseInt(words[2]);
                for (int step = 0; step < count; step++) {
                    navigation.tick();
                    printTick(words[1], step, navigator);
                }
            }
            case "recompute" -> {
                navigation.recomputePath();
                printPath(label, navigator);
            }
            case "stop" -> navigation.stop();
            case "travel" -> MobClasses.travel(navigation, words[2].equals("1"));
            case "cancut" -> {
                StringBuilder line = new StringBuilder("cancut " + words[1]);
                for (PathType type : PathType.values()) {
                    line.append(' ').append(navigation.canCutCorner(type) ? '1' : '0');
                }
                PathParity.out.println(line);
            }
            case "stable" -> PathParity.out.println(
                "stable " + words[1] + " " + words[2] + "," + words[3] + "," + words[4] + "=" + navigation.isStableDestination(block(words))
            );
            case "shouldrecompute" -> PathParity.out.println(
                "shouldrecompute " + words[1] + " " + words[2] + "," + words[3] + "," + words[4] + "=" + navigation.shouldRecomputePath(block(words))
            );
            case "navpath" -> printPath(label, navigator);
            default -> {
                return false;
            }
        }
        return true;
    }
}
