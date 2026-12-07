import java.io.BufferedOutputStream;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.PrintStream;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.SharedConstants;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.ServerPacksSource;
import net.minecraft.server.packs.resources.MultiPackResourceManager;
import net.minecraft.tags.TagLoader;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.BlockCollisions;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;
import net.minecraft.world.level.block.piston.PistonMovingBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.BooleanOp;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.CubePointRange;
import net.minecraft.world.phys.shapes.CubeVoxelShape;
import net.minecraft.world.phys.shapes.DiscreteVoxelShape;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class PhysicsParity {
    static PrintStream out;
    static PhysicsShells.ShellLevel level;
    static Map<String, Entity> bodies = new HashMap<>();
    static Field shapeField;
    static final Direction.Axis[] AXES = {Direction.Axis.X, Direction.Axis.Y, Direction.Axis.Z};
    static final Map<String, BooleanOp> OPS = Map.ofEntries(
        Map.entry("or", BooleanOp.OR), Map.entry("and", BooleanOp.AND), Map.entry("only_first", BooleanOp.ONLY_FIRST),
        Map.entry("only_second", BooleanOp.ONLY_SECOND), Map.entry("not_same", BooleanOp.NOT_SAME), Map.entry("first", BooleanOp.FIRST),
        Map.entry("second", BooleanOp.SECOND), Map.entry("caused_by", BooleanOp.CAUSED_BY), Map.entry("causes", BooleanOp.CAUSES)
    );

    static String hex(double value) {
        return Long.toHexString(Double.doubleToRawLongBits(value));
    }

    static String vec(Vec3 value) {
        return hex(value.x) + "," + hex(value.y) + "," + hex(value.z);
    }

    static double number(String text) {
        return Double.parseDouble(text);
    }

    static BlockState state(String text) throws Exception {
        return BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK, text, false).blockState();
    }

    static String describe(VoxelShape shape) throws Exception {
        DiscreteVoxelShape grid = (DiscreteVoxelShape) shapeField.get(shape);
        StringBuilder text = new StringBuilder(shape instanceof CubeVoxelShape ? "cube" : "array");
        text.append(" e=").append(shape.isEmpty());
        for (int axis = 0; axis < 3; axis++) {
            var coords = shape.getCoords(AXES[axis]);
            text.append(' ').append("xyz".charAt(axis)).append(coords instanceof CubePointRange ? "r" : "").append('=');
            for (int i = 0; i < coords.size(); i++) {
                text.append(i > 0 ? "," : "").append(hex(coords.getDouble(i)));
            }
            text.append(" n=").append(grid.getSize(AXES[axis])).append(',').append(grid.firstFull(AXES[axis])).append(',').append(grid.lastFull(AXES[axis]));
        }
        text.append(" full=");
        for (int x = 0; x < grid.getXSize(); x++) {
            for (int y = 0; y < grid.getYSize(); y++) {
                for (int z = 0; z < grid.getZSize(); z++) {
                    text.append(grid.isFull(x, y, z) ? '1' : '0');
                }
            }
        }
        text.append(" boxes=");
        boolean first = true;
        for (AABB box : shape.toAabbs()) {
            text.append(first ? "" : ";").append(hex(box.minX)).append(',').append(hex(box.minY)).append(',').append(hex(box.minZ))
                .append(',').append(hex(box.maxX)).append(',').append(hex(box.maxY)).append(',').append(hex(box.maxZ));
            first = false;
        }
        if (!shape.isEmpty()) {
            AABB bounds = shape.bounds();
            text.append(" bounds=").append(hex(bounds.minX)).append(',').append(hex(bounds.minY)).append(',').append(hex(bounds.minZ))
                .append(',').append(hex(bounds.maxX)).append(',').append(hex(bounds.maxY)).append(',').append(hex(bounds.maxZ));
        }
        return text.toString();
    }

    static VoxelShape shape(String text) throws Exception {
        String[] moved = text.split("\\+");
        String base = moved[0];
        VoxelShape shape;
        if (base.startsWith("box:")) {
            String[] parts = base.substring(4).split(",");
            shape = Shapes.box(number(parts[0]), number(parts[1]), number(parts[2]), number(parts[3]), number(parts[4]), number(parts[5]));
        } else if (base.startsWith("create:")) {
            String[] parts = base.substring(7).split(",");
            shape = Shapes.create(number(parts[0]), number(parts[1]), number(parts[2]), number(parts[3]), number(parts[4]), number(parts[5]));
        } else if (base.startsWith("outline:")) {
            shape = state(base.substring(8)).getShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
        } else if (base.equals("block")) {
            shape = Shapes.block();
        } else if (base.equals("empty")) {
            shape = Shapes.empty();
        } else {
            shape = state(base).getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO);
        }
        for (int i = 1; i < moved.length; i++) {
            String[] parts = moved[i].split(",");
            shape = shape.move(number(parts[0]), number(parts[1]), number(parts[2]));
        }
        return shape;
    }

    static AABB box(String[] words, int from) {
        return new AABB(number(words[from]), number(words[from + 1]), number(words[from + 2]), number(words[from + 3]), number(words[from + 4]), number(words[from + 5]));
    }

    static BlockPos pos(String[] words, int from) {
        return new BlockPos(Integer.parseInt(words[from]), Integer.parseInt(words[from + 1]), Integer.parseInt(words[from + 2]));
    }

    static ItemStack item(String name) {
        ItemStack stack = PhysicsShells.allocate(ItemStack.class);
        PhysicsShells.set(stack, ItemStack.class, "item", BuiltInRegistries.ITEM.getValue(Identifier.parse(name)).builtInRegistryHolder());
        PhysicsShells.set(stack, ItemStack.class, "count", 1);
        return stack;
    }

    static CollisionContext context(String name) {
        String[] parts = name.split(":");
        switch (parts[0]) {
            case "empty":
                return CollisionContext.empty();
            case "fluids":
                return CollisionContext.emptyWithFluidCollisions();
            case "position":
                return CollisionContext.positionContext(number(parts[1]));
            default:
                Entity entity = bodies.get(parts[0]);
                boolean placement = false;
                boolean fluids = false;
                for (int i = 1; i < parts.length; i++) {
                    placement |= parts[i].equals("placement");
                    fluids |= parts[i].equals("fluids");
                }
                ItemStack held = entity instanceof PhysicsShells.Body body ? body.held : ItemStack.EMPTY;
                return new PhysicsShells.Context(entity.isDescending(), placement, entity.getY(), held, fluids, entity);
        }
    }

    static void body(String[] words) {
        Entity entity;
        String kind = words[2];
        if (kind.equals("falling")) {
            PhysicsShells.Falling falling = PhysicsShells.allocate(PhysicsShells.Falling.class);
            falling.shell = level;
            PhysicsShells.type(falling, EntityTypes.FALLING_BLOCK);
            entity = falling;
        } else {
            PhysicsShells.Body body = PhysicsShells.allocate(PhysicsShells.Body.class);
            body.shell = level;
            body.held = ItemStack.EMPTY;
            body.feet = ItemStack.EMPTY;
            PhysicsShells.type(body, kind.equals("player") ? EntityTypes.PLAYER : EntityTypes.PIG);
            for (int i = 3; i < words.length; i++) {
                String[] option = words[i].split("=");
                switch (option[0]) {
                    case "descending" -> body.descending = true;
                    case "ground" -> body.ground = true;
                    case "lava" -> body.lava = true;
                    case "boots" -> body.feet = item("minecraft:leather_boots");
                    case "held" -> body.held = item(option[1]);
                    case "step" -> body.step = Float.parseFloat(option[1]);
                    default -> { }
                }
            }
            entity = body;
        }
        for (int i = 3; i < words.length; i++) {
            String[] option = words[i].split("=");
            if (option[0].equals("fall")) {
                entity.fallDistance = number(option[1]);
            }
        }
        PhysicsShells.place(entity, level, new AABB(0.0, 0.0, 0.0, 0.6, 1.8, 0.6));
        bodies.put(words[1], entity);
    }

    static void run(String line, int number) throws Exception {
        String[] words = line.trim().split("\\s+");
        String label = number + " " + words[0];
        switch (words[0]) {
            case "reset" -> {
                level = PhysicsShells.level();
                bodies.clear();
            }
            case "set" -> level.put(pos(words, 1), state(words[4]));
            case "fill" -> {
                BlockPos from = pos(words, 1);
                BlockPos to = pos(words, 4);
                BlockState state = state(words[7]);
                for (BlockPos at : BlockPos.betweenClosed(from, to)) {
                    level.put(at, state);
                }
            }
            case "unload" -> level.unloaded.add(net.minecraft.world.level.ChunkPos.pack(Integer.parseInt(words[1]), Integer.parseInt(words[2])));
            case "piston" -> {
                BlockPos at = pos(words, 1);
                BlockState moving = Blocks.MOVING_PISTON.defaultBlockState();
                level.put(at, moving);
                PistonMovingBlockEntity entity = new PistonMovingBlockEntity(at, moving, state(words[4]), Direction.byName(words[5]), words[6].equals("1"), words[7].equals("1"));
                float progress = Float.parseFloat(words[8]);
                PhysicsShells.set(entity, PistonMovingBlockEntity.class, "progress", progress);
                PhysicsShells.set(entity, PistonMovingBlockEntity.class, "progressO", progress);
                level.entities.put(at, entity);
            }
            case "noclip" -> {
                Field field = PistonMovingBlockEntity.class.getDeclaredField("NOCLIP");
                field.setAccessible(true);
                @SuppressWarnings("unchecked")
                ThreadLocal<Direction> noClip = (ThreadLocal<Direction>) field.get(null);
                noClip.set(words[1].equals("none") ? null : Direction.byName(words[1]));
            }
            case "shulker" -> {
                BlockPos at = pos(words, 1);
                ShulkerBoxBlockEntity entity = new ShulkerBoxBlockEntity(at, level.getBlockState(at));
                PhysicsShells.set(entity, ShulkerBoxBlockEntity.class, "progressOld", Float.parseFloat(words[4]));
                PhysicsShells.set(entity, ShulkerBoxBlockEntity.class, "progress", Float.parseFloat(words[5]));
                level.entities.put(at, entity);
            }
            case "body" -> body(words);
            case "collisions" -> {
                CollisionContext context = context(words[1]);
                List<String> found = new ArrayList<>();
                BlockCollisions<String> collisions = new BlockCollisions<>(level, context, box(words, 2), false, (at, shape) -> {
                    try {
                        return at.getX() + "," + at.getY() + "," + at.getZ() + " " + describe(shape);
                    } catch (Exception error) {
                        throw new IllegalStateException(error);
                    }
                });
                while (collisions.hasNext()) {
                    found.add(collisions.next());
                }
                out.println(label + " " + found.size());
                for (String entry : found) {
                    out.println(label + " " + entry);
                }
            }
            case "support" -> {
                CollisionContext context = context(words[1]);
                AABB area = box(words, 2);
                Vec3 position = new Vec3(number(words[8]), number(words[9]), number(words[10]));
                BlockPos best = null;
                double bestDistance = Double.MAX_VALUE;
                BlockCollisions<BlockPos> collisions = new BlockCollisions<>(level, context, area, false, (at, shape) -> at.immutable());
                while (collisions.hasNext()) {
                    BlockPos at = collisions.next();
                    double distance = at.distToCenterSqr(position);
                    if (distance < bestDistance || distance == bestDistance && (best == null || best.compareTo(at) < 0)) {
                        best = at;
                        bestDistance = distance;
                    }
                }
                out.println(label + " " + (best == null ? "none" : best.getX() + "," + best.getY() + "," + best.getZ()));
            }
            case "collide" -> {
                Entity entity = bodies.get(words[1]);
                PhysicsShells.place(entity, level, box(words, 2));
                Vec3 result = PhysicsShells.collide(entity, new Vec3(number(words[8]), number(words[9]), number(words[10])));
                out.println(label + " " + vec(result));
            }
            case "clip" -> {
                CollisionContext context = context(words[1]);
                ClipContext.Block block = ClipContext.Block.valueOf(words[2].toUpperCase());
                ClipContext.Fluid fluid = ClipContext.Fluid.valueOf(words[3].toUpperCase());
                Vec3 from = new Vec3(number(words[4]), number(words[5]), number(words[6]));
                Vec3 to = new Vec3(number(words[7]), number(words[8]), number(words[9]));
                BlockHitResult hit = level.clip(new ClipContext(from, to, block, fluid, context));
                out.println(label + " " + hit.getType() + " " + vec(hit.getLocation()) + " " + hit.getDirection().getName() + " "
                    + hit.getBlockPos().getX() + "," + hit.getBlockPos().getY() + "," + hit.getBlockPos().getZ() + " " + hit.isInside());
            }
            case "walk" -> {
                Vec3 from = new Vec3(number(words[1]), number(words[2]), number(words[3]));
                Vec3 to = new Vec3(number(words[4]), number(words[5]), number(words[6]));
                int limit = Integer.parseInt(words[13]);
                StringBuilder visits = new StringBuilder();
                int[] count = {0};
                boolean done = net.minecraft.world.level.BlockGetter.forEachBlockIntersectedBetween(from, to, box(words, 7), (pos, iteration) -> {
                    visits.append(' ').append(pos.getX()).append(',').append(pos.getY()).append(',').append(pos.getZ()).append('@').append(iteration);
                    return ++count[0] < limit;
                });
                out.println(label + " " + done + visits);
            }
            case "along" -> {
                List<AABB> parts = new ArrayList<>();
                for (int index = 10; index + 5 < words.length; index += 6) {
                    parts.add(box(words, index));
                }
                out.println(label + " " + box(words, 1).collidedAlongVector(new Vec3(number(words[7]), number(words[8]), number(words[9])), parts));
            }
            case "shape" -> out.println(label + " " + describe(shape(words[1])));
            case "join" -> {
                BooleanOp op = OPS.get(words[3]);
                out.println(label + " raw " + describe(Shapes.joinUnoptimized(shape(words[1]), shape(words[2]), op)));
                out.println(label + " optimized " + describe(Shapes.join(shape(words[1]), shape(words[2]), op)));
            }
            case "nonempty" -> out.println(label + " " + Shapes.joinIsNotEmpty(shape(words[1]), shape(words[2]), OPS.get(words[3])));
            case "collideshape" -> {
                VoxelShape shape = shape(words[1]);
                Direction.Axis axis = Direction.Axis.byName(words[2]);
                out.println(label + " " + hex(shape.collide(axis, box(words, 3), number(words[9]))));
            }
            case "clipshape" -> {
                VoxelShape shape = shape(words[1]);
                Vec3 from = new Vec3(number(words[2]), number(words[3]), number(words[4]));
                Vec3 to = new Vec3(number(words[5]), number(words[6]), number(words[7]));
                BlockHitResult hit = shape.clip(from, to, pos(words, 8));
                out.println(label + " " + (hit == null ? "none" : vec(hit.getLocation()) + " " + hit.getDirection().getName() + " " + hit.isInside()));
            }
            case "closest" -> {
                VoxelShape shape = shape(words[1]);
                out.println(label + " " + shape.closestPointTo(new Vec3(number(words[2]), number(words[3]), number(words[4]))).map(PhysicsParity::vec).orElse("none"));
            }
            case "offset" -> out.println(label + " " + vec(state(words[1]).getOffset(pos(words, 2))));
            case "shapes" -> {
                CollisionContext context = context(words[1]);
                BlockState state = level.getBlockState(pos(words, 2));
                BlockPos at = pos(words, 2);
                out.println(label + " collision " + describe(state.getCollisionShape(level, at, context)));
                out.println(label + " outline " + describe(state.getShape(level, at, context)));
                out.println(label + " visual " + describe(state.getVisualShape(level, at, context)));
                out.println(label + " interaction " + describe(state.getInteractionShape(level, at)));
                out.println(label + " plain " + describe(state.getCollisionShape(level, at)));
            }
            case "allstates" -> {
                CollisionContext context = context(words[1]);
                BlockPos at = pos(words, 2);
                for (int id = 0; id < net.minecraft.world.level.block.Block.BLOCK_STATE_REGISTRY.size(); id++) {
                    BlockState state = net.minecraft.world.level.block.Block.BLOCK_STATE_REGISTRY.byId(id);
                    level.put(at, state);
                    String text = describe(state.getCollisionShape(level, at, context)) + describe(state.getShape(level, at, context))
                        + describe(state.getVisualShape(level, at, context)) + describe(state.getInteractionShape(level, at))
                        + describe(state.getCollisionShape(level, at));
                    out.println(label + " " + id + " " + text.hashCode());
                }
                level.put(at, Blocks.AIR.defaultBlockState());
            }
            default -> throw new IllegalArgumentException("unknown command " + words[0]);
        }
    }

    public static void main(String[] args) throws Exception {
        try {
            start();
        } catch (Throwable error) {
            for (Throwable cause = error; cause != null; cause = cause.getCause()) {
                System.err.println("failed: " + cause.getClass());
                for (StackTraceElement frame : cause.getStackTrace()) {
                    System.err.println("    " + frame);
                }
            }
            System.exit(1);
        }
    }

    static void start() throws Exception {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        MultiPackResourceManager resources = new MultiPackResourceManager(PackType.SERVER_DATA, List.of(ServerPacksSource.createVanillaPackSource().fullResources()));
        TagLoader.loadTagsForExistingRegistries(resources, new RegistryAccess.ImmutableRegistryAccess(List.<Registry<?>>of(BuiltInRegistries.BLOCK, BuiltInRegistries.FLUID, BuiltInRegistries.ENTITY_TYPE))).forEach(Registry.PendingTags::apply);
        shapeField = VoxelShape.class.getDeclaredField("shape");
        shapeField.setAccessible(true);
        out = new PrintStream(new BufferedOutputStream(System.out), false, StandardCharsets.UTF_8);
        BufferedReader input = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));
        level = PhysicsShells.level();
        String line;
        int number = 0;
        while ((line = input.readLine()) != null) {
            number++;
            if (line.isBlank() || line.startsWith("#")) {
                continue;
            }
            try {
                run(line, number);
            } catch (Throwable error) {
                System.err.println("line " + number + ": " + error.getClass());
                for (StackTraceElement frame : error.getStackTrace()) {
                    System.err.println("    " + frame);
                }
                throw new IllegalStateException("line " + number + " failed");
            }
        }
        out.flush();
    }
}
