import it.unimi.dsi.fastutil.doubles.DoubleList;
import java.io.BufferedWriter;
import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.SharedConstants;
import net.minecraft.core.Direction;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.lighting.LightEngine;
import net.minecraft.world.phys.shapes.DiscreteVoxelShape;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class LightProperties {
    static final int USES_SHAPE = 1;
    static final int CAN_OCCLUDE = 2;
    static final int PROPAGATES_SKYLIGHT_DOWN = 4;
    static Field discrete;

    static String key(VoxelShape shape) throws ReflectiveOperationException {
        if (shape == Shapes.block()) {
            return "block";
        }
        if (shape.isEmpty()) {
            if (shape != Shapes.empty()) {
                throw new IllegalStateException("an empty face shape is not Shapes.empty()");
            }
            return "empty";
        }
        StringBuilder out = new StringBuilder();
        for (Direction.Axis axis : Direction.Axis.VALUES) {
            DoubleList coords = shape.getCoords(axis);
            out.append(coords.getClass().getName()).append(':');
            for (int i = 0; i < coords.size(); i++) {
                out.append(Double.doubleToRawLongBits(coords.getDouble(i))).append(',');
            }
            out.append('|');
        }
        DiscreteVoxelShape cells = (DiscreteVoxelShape) discrete.get(shape);
        out.append(cells.getXSize()).append('x').append(cells.getYSize()).append('x').append(cells.getZSize()).append(':');
        for (int x = 0; x < cells.getXSize(); x++) {
            for (int y = 0; y < cells.getYSize(); y++) {
                for (int z = 0; z < cells.getZSize(); z++) {
                    out.append(cells.isFull(x, y, z) ? '1' : '0');
                }
            }
        }
        return out.toString();
    }

    static final class AxisFaces {
        final Map<String, Integer> ids = new HashMap<>();
        final List<VoxelShape> shapes = new ArrayList<>();

        AxisFaces() throws ReflectiveOperationException {
            id(Shapes.empty());
            id(Shapes.block());
        }

        int id(VoxelShape shape) throws ReflectiveOperationException {
            String key = key(shape);
            Integer id = ids.get(key);
            if (id == null) {
                id = shapes.size();
                ids.put(key, id);
                shapes.add(shape);
            }
            return id;
        }

        String matrix() {
            StringBuilder out = new StringBuilder("[");
            int words = (shapes.size() + 63) / 64;
            for (int first = 0; first < shapes.size(); first++) {
                long[] row = new long[words];
                for (int second = 0; second < shapes.size(); second++) {
                    if (Shapes.faceShapeOccludes(shapes.get(first), shapes.get(second))) {
                        row[second / 64] |= 1L << (second % 64);
                    }
                }
                for (int word = 0; word < words; word++) {
                    if (first > 0 || word > 0) {
                        out.append(',');
                    }
                    out.append(row[word]);
                }
            }
            return out.append(']').toString();
        }
    }

    public static void main(String[] args) throws IOException, ReflectiveOperationException {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        discrete = VoxelShape.class.getDeclaredField("shape");
        discrete.setAccessible(true);
        Direction[] directions = Direction.values();
        AxisFaces[] axes = {new AxisFaces(), new AxisFaces(), new AxisFaces()};
        Map<String, Integer> shapeIds = new HashMap<>();
        List<String> shapes = new ArrayList<>();
        shapeIds.put("[0,0,0,0,0,0]", 0);
        shapes.add("[0,0,0,0,0,0]");
        StringBuilder states = new StringBuilder();
        for (int id = 0; id < Block.BLOCK_STATE_REGISTRY.size(); id++) {
            BlockState state = Block.BLOCK_STATE_REGISTRY.byId(id);
            int flags = (state.useShapeForLightOcclusion() ? USES_SHAPE : 0) | (state.canOcclude() ? CAN_OCCLUDE : 0)
                | (state.propagatesSkylightDown() ? PROPAGATES_SKYLIGHT_DOWN : 0);
            StringBuilder faces = new StringBuilder("[");
            for (Direction direction : directions) {
                VoxelShape face = LightEngine.getOcclusionShape(state, direction);
                if (direction.ordinal() > 0) {
                    faces.append(',');
                }
                faces.append(axes[direction.getAxis().ordinal()].id(face));
            }
            String described = faces.append(']').toString();
            Integer shapeId = shapeIds.get(described);
            if (shapeId == null) {
                shapeId = shapes.size();
                shapeIds.put(described, shapeId);
                shapes.add(described);
            }
            if (id > 0) {
                states.append(',');
            }
            states.append('[').append(state.getLightEmission())
                .append(',').append(state.getLightDampening())
                .append(',').append(flags)
                .append(',').append(shapeId)
                .append(']');
        }
        try (BufferedWriter out = Files.newBufferedWriter(Path.of(args[0]), StandardCharsets.UTF_8)) {
            out.write("{\"states\":[");
            out.write(states.toString());
            out.write("],\"shapes\":[");
            out.write(String.join(",", shapes));
            out.write("],\"axes\":[");
            for (int axis = 0; axis < axes.length; axis++) {
                if (axis > 0) {
                    out.write(',');
                }
                out.write("{\"count\":" + axes[axis].shapes.size() + ",\"occludes\":" + axes[axis].matrix() + "}");
            }
            out.write("]}");
        }
    }
}
