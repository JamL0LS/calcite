import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.SharedConstants;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;

public class BlockSounds {
    static String describe(SoundType type) {
        return "[" + BuiltInRegistries.SOUND_EVENT.getId(type.getStepSound())
            + "," + Float.floatToRawIntBits(type.getVolume())
            + "," + Float.floatToRawIntBits(type.getPitch())
            + "," + (wooden(type) ? 1 : 0) + "]";
    }

    static boolean wooden(SoundType type) {
        return type == SoundType.WOOD || type == SoundType.NETHER_WOOD || type == SoundType.STEM || type == SoundType.CHERRY_WOOD || type == SoundType.BAMBOO_WOOD;
    }

    public static void main(String[] args) throws IOException {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        Map<String, Integer> typeIds = new HashMap<>();
        List<String> types = new ArrayList<>();
        StringBuilder states = new StringBuilder();
        for (int id = 0; id < Block.BLOCK_STATE_REGISTRY.size(); id++) {
            BlockState state = Block.BLOCK_STATE_REGISTRY.byId(id);
            String described = describe(state.getSoundType());
            Integer typeId = typeIds.get(described);
            if (typeId == null) {
                typeId = types.size();
                typeIds.put(described, typeId);
                types.add(described);
            }
            if (id > 0) {
                states.append(',');
            }
            states.append('[').append(typeId).append(',').append(BuiltInRegistries.BLOCK.getId(state.getBlock())).append(']');
        }
        try (BufferedWriter out = Files.newBufferedWriter(Path.of(args[0]), StandardCharsets.UTF_8)) {
            out.write("{\"types\":[");
            out.write(String.join(",", types));
            out.write("],\"states\":[");
            out.write(states.toString());
            out.write("]}");
        }
    }
}
