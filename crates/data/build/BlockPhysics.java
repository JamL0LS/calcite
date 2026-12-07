import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public class BlockPhysics {
    static final int FLUID = 1;
    static final int FULL_UP_FACE = 2;
    static final int LARGE_COLLISION = 4;
    static final int LIQUID_BLOCK = 8;
    static final int DYNAMIC_SHAPE = 16;
    static final int AIR = 32;
    static final int CUBE = 64;
    static final int FENCE_GATE = 128;
    static final int WATER_SPEED = 256;

    public static void main(String[] args) throws IOException {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        StringBuilder states = new StringBuilder();
        for (int id = 0; id < Block.BLOCK_STATE_REGISTRY.size(); id++) {
            BlockState state = Block.BLOCK_STATE_REGISTRY.byId(id);
            VoxelShape shape = state.getCollisionShape(EmptyBlockGetter.INSTANCE, BlockPos.ZERO, CollisionContext.empty());
            int flags = 0;
            if (!state.getFluidState().isEmpty()) {
                flags |= FLUID;
            }
            if (Block.isFaceFull(shape, Direction.UP)) {
                flags |= FULL_UP_FACE;
            }
            if (state.hasLargeCollisionShape()) {
                flags |= LARGE_COLLISION;
            }
            if (state.getBlock() instanceof LiquidBlock) {
                flags |= LIQUID_BLOCK;
            }
            if (state.getBlock().hasDynamicShape()) {
                flags |= DYNAMIC_SHAPE;
            }
            if (state.isAir()) {
                flags |= AIR;
            }
            if (shape == Shapes.block()) {
                flags |= CUBE;
            }
            if (state.getBlock() instanceof FenceGateBlock) {
                flags |= FENCE_GATE;
            }
            if (state.is(Blocks.WATER) || state.is(Blocks.BUBBLE_COLUMN)) {
                flags |= WATER_SPEED;
            }
            if (id > 0) {
                states.append(',');
            }
            Block block = state.getBlock();
            states.append('[').append(flags)
                .append(',').append(BuiltInRegistries.BLOCK.getId(block))
                .append(',').append(Float.floatToRawIntBits(block.getFriction()))
                .append(',').append(Float.floatToRawIntBits(block.getSpeedFactor()))
                .append(',').append(Float.floatToRawIntBits(block.getJumpFactor()))
                .append(']');
        }
        try (BufferedWriter out = Files.newBufferedWriter(Path.of(args[0]), StandardCharsets.UTF_8)) {
            out.write("{\"states\":[");
            out.write(states.toString());
            out.write("]}");
        }
    }
}
