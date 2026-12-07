import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.DyeColor;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.AbstractBannerBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.saveddata.maps.MapBanner;
import net.minecraft.world.level.saveddata.maps.MapDecorationType;

public class MapRules {
    public static void main(String[] args) throws IOException {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        StringBuilder states = new StringBuilder();
        for (int id = 0; id < Block.BLOCK_STATE_REGISTRY.size(); id++) {
            BlockState state = Block.BLOCK_STATE_REGISTRY.byId(id);
            if (id > 0) {
                states.append(',');
            }
            states.append(state.getMapColor(EmptyBlockGetter.INSTANCE, BlockPos.ZERO).id);
        }
        StringBuilder decorations = new StringBuilder();
        for (MapDecorationType type : BuiltInRegistries.MAP_DECORATION_TYPE) {
            if (decorations.length() > 0) {
                decorations.append(',');
            }
            decorations.append('[').append(type.showOnItemFrame()).append(',').append(type.trackCount()).append(']');
        }
        StringBuilder banners = new StringBuilder();
        for (DyeColor color : DyeColor.values()) {
            Holder<MapDecorationType> type = new MapBanner(BlockPos.ZERO, color, Optional.empty()).getDecoration();
            if (banners.length() > 0) {
                banners.append(',');
            }
            banners.append("[\"").append(color.getSerializedName()).append("\",")
                .append(BuiltInRegistries.MAP_DECORATION_TYPE.getId(type.value())).append(']');
        }
        StringBuilder bannerBlocks = new StringBuilder();
        for (Block block : BuiltInRegistries.BLOCK) {
            if (block instanceof AbstractBannerBlock banner) {
                if (bannerBlocks.length() > 0) {
                    bannerBlocks.append(',');
                }
                bannerBlocks.append('[').append(BuiltInRegistries.BLOCK.getId(block)).append(',').append(banner.getColor().ordinal()).append(']');
            }
        }
        try (BufferedWriter out = Files.newBufferedWriter(Path.of(args[0]), StandardCharsets.UTF_8)) {
            out.write("{\"states\":[" + states + "]");
            out.write(",\"water\":" + MapColor.WATER.id);
            out.write(",\"decorations\":[" + decorations + "]");
            out.write(",\"banners\":[" + banners + "]");
            out.write(",\"banner_blocks\":[" + bannerBlocks + "]}");
        }
    }
}
