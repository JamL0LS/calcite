import java.io.BufferedOutputStream;
import java.io.PrintStream;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;
import net.minecraft.SharedConstants;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.Property;

public class BlockParity {
    static <T extends Comparable<T>> String value(BlockState state, Property<T> property) {
        return property.getName(state.getValue(property));
    }

    public static void main(String[] args) {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        PrintStream out = new PrintStream(new BufferedOutputStream(System.out, 1 << 16), false);
        out.println("states " + Block.BLOCK_STATE_REGISTRY.size());
        for (int id = 0; id < Block.BLOCK_STATE_REGISTRY.size(); id++) {
            BlockState state = Block.BLOCK_STATE_REGISTRY.byId(id);
            List<Property<?>> properties = new ArrayList<>(state.getProperties());
            properties.sort(Comparator.comparing(Property::getName));
            String described = properties.stream().map(property -> property.getName() + "=" + value(state, property)).collect(Collectors.joining(","));
            boolean isDefault = state == state.getBlock().defaultBlockState();
            out.println("state " + id + " " + BuiltInRegistries.BLOCK.getKey(state.getBlock()) + "[" + described + "] default=" + (isDefault ? 1 : 0));
            for (Property<?> property : properties) {
                out.println("cycle " + id + " " + property.getName() + " " + Block.getId(state.cycle(property)));
            }
        }
        out.flush();
    }
}
