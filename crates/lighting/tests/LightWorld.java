import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.DataLayer;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.level.chunk.LightChunk;
import net.minecraft.world.level.chunk.LightChunkGetter;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.lighting.LevelLightEngine;
import net.minecraft.world.level.material.FluidState;
import net.minecraft.world.level.material.Fluids;

final class LightWorld implements LightChunkGetter {
    record Saved(int y, byte[] block, byte[] sky) {}

    final int minY;
    final int height;
    final boolean sky;
    final LevelHeightAccessor heights;
    final BlockGetter level;
    final Map<Long, ProtoChunk> loaded = new HashMap<>();
    final Map<Long, ProtoChunk> all = new LinkedHashMap<>();
    final Map<Long, List<Saved>> saved = new HashMap<>();
    final Set<Long> blockUpdates = new HashSet<>();
    final Set<Long> skyUpdates = new HashSet<>();
    final LevelLightEngine engine;

    LightWorld(int minY, int height, boolean sky) {
        this.minY = minY;
        this.height = height;
        this.sky = sky;
        this.heights = LevelHeightAccessor.create(minY, height);
        this.level = new BlockGetter() {
            public BlockEntity getBlockEntity(BlockPos pos) {
                return null;
            }

            public BlockState getBlockState(BlockPos pos) {
                return Blocks.AIR.defaultBlockState();
            }

            public FluidState getFluidState(BlockPos pos) {
                return Fluids.EMPTY.defaultFluidState();
            }

            public int getHeight() {
                return height;
            }

            public int getMinY() {
                return minY;
            }
        };
        this.engine = new LevelLightEngine(this, true, sky);
    }

    public LightChunk getChunkForLighting(int x, int z) {
        return loaded.get(ChunkPos.pack(x, z));
    }

    public void onLightUpdate(LightLayer layer, SectionPos pos) {
        (layer == LightLayer.BLOCK ? blockUpdates : skyUpdates).add(pos.asLong());
    }

    public BlockGetter getLevel() {
        return level;
    }

    void put(int x, int z, ProtoChunk chunk) {
        loaded.put(ChunkPos.pack(x, z), chunk);
        all.put(ChunkPos.pack(x, z), chunk);
    }

    ProtoChunk chunk(int x, int z) {
        ProtoChunk chunk = loaded.get(ChunkPos.pack(x, z));
        if (chunk == null) {
            throw new IllegalStateException("chunk " + x + "," + z + " is not loaded");
        }
        return chunk;
    }

    void set(int x, int y, int z, BlockState state) {
        chunk(x >> 4, z >> 4).setBlockState(new BlockPos(x, y, z), state);
    }

    void initializeSections(ProtoChunk chunk) {
        ChunkPos pos = chunk.getPos();
        LevelChunkSection[] sections = chunk.getSections();
        for (int index = 0; index < chunk.getSectionsCount(); index++) {
            if (!sections[index].hasOnlyAir()) {
                engine.updateSectionStatus(SectionPos.of(pos, heights.getSectionYFromSectionIndex(index)), false);
            }
        }
    }

    void unload(int x, int z) {
        ChunkPos pos = new ChunkPos(x, z);
        List<Saved> sections = new ArrayList<>();
        for (int y = engine.getMinLightSection(); y < engine.getMaxLightSection(); y++) {
            DataLayer block = engine.getLayerListener(LightLayer.BLOCK).getDataLayerData(SectionPos.of(pos, y));
            DataLayer skyLayer = engine.getLayerListener(LightLayer.SKY).getDataLayerData(SectionPos.of(pos, y));
            byte[] blockBytes = block != null && !block.isEmpty() ? block.copy().getData() : null;
            byte[] skyBytes = skyLayer != null && !skyLayer.isEmpty() ? skyLayer.copy().getData() : null;
            if (blockBytes != null || skyBytes != null) {
                sections.add(new Saved(y, blockBytes, skyBytes));
            }
        }
        saved.put(pos.pack(), sections);
        loaded.remove(pos.pack());
        engine.retainData(pos, false);
        engine.setLightEnabled(pos, false);
        for (int y = engine.getMinLightSection(); y < engine.getMaxLightSection(); y++) {
            engine.queueSectionData(LightLayer.BLOCK, SectionPos.of(pos, y), null);
            engine.queueSectionData(LightLayer.SKY, SectionPos.of(pos, y), null);
        }
        for (int y = heights.getMinSectionY(); y <= heights.getMaxSectionY(); y++) {
            engine.updateSectionStatus(SectionPos.of(pos, y), true);
        }
    }

    void load(int x, int z) {
        ChunkPos pos = new ChunkPos(x, z);
        loaded.put(pos.pack(), all.get(pos.pack()));
        boolean any = false;
        for (Saved section : saved.remove(pos.pack())) {
            boolean hasSky = sky && section.sky() != null;
            if (section.block() != null || hasSky) {
                if (!any) {
                    engine.retainData(pos, true);
                    any = true;
                }
                if (section.block() != null) {
                    engine.queueSectionData(LightLayer.BLOCK, SectionPos.of(pos, section.y()), new DataLayer(section.block()));
                }
                if (hasSky) {
                    engine.queueSectionData(LightLayer.SKY, SectionPos.of(pos, section.y()), new DataLayer(section.sky()));
                }
            }
        }
    }
}
