import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Supplier;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderGetter;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.IdMap;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.WorldGenRegion;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.ServerPacksSource;
import net.minecraft.server.packs.resources.MultiPackResourceManager;
import net.minecraft.tags.TagLoader;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LevelHeightAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.biome.BiomeManager;
import net.minecraft.world.level.biome.Biomes;
import net.minecraft.world.level.biome.MultiNoiseBiomeSource;
import net.minecraft.world.level.biome.MultiNoiseBiomeSourceParameterList;
import net.minecraft.world.level.biome.MultiNoiseBiomeSourceParameterLists;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.chunk.PalettedContainerFactory;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.Strategy;
import net.minecraft.world.level.chunk.UpgradeData;
import net.minecraft.world.level.chunk.status.ChunkStatus;
import net.minecraft.world.level.levelgen.Aquifer;
import net.minecraft.world.level.levelgen.Beardifier;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.NoiseChunk;
import net.minecraft.world.level.levelgen.NoiseGeneratorSettings;
import net.minecraft.world.level.levelgen.NoiseSettings;
import net.minecraft.world.level.levelgen.RandomState;
import net.minecraft.world.level.levelgen.WorldGenerationContext;
import net.minecraft.world.level.levelgen.blending.Blender;
import net.minecraft.world.level.levelgen.densityfunction.DensityVolume;
import net.minecraft.world.level.levelgen.material.rule.MaterialRule;

final class LightTerrain {
    static PalettedContainerFactory containers;
    static HolderLookup.Provider lookup;
    static Method doCreateBiomes;
    static Method doFill;
    static Method generateCarvers;
    static Field fluidPicker;
    static NoiseBasedChunkGenerator overworld;
    static NoiseGeneratorSettings overworldSettings;
    static final Map<Long, RandomState> states = new HashMap<>();

    static void setUp() throws ReflectiveOperationException {
        doCreateBiomes = ChunkGenerator.class.getDeclaredMethod("doCreateBiomes", Blender.class, RandomState.class, ChunkAccess.class);
        doCreateBiomes.setAccessible(true);
        doFill = NoiseBasedChunkGenerator.class.getDeclaredMethod("doFill", NoiseChunk.class, ChunkAccess.class);
        doFill.setAccessible(true);
        generateCarvers = NoiseBasedChunkGenerator.class.getDeclaredMethod(
            "generateCarvers", ChunkAccess.class, Blender.class, NoiseChunk.class, RandomState.class, BiomeManager.class, WorldGenRegion.class, MaterialRule.class
        );
        generateCarvers.setAccessible(true);
        fluidPicker = NoiseBasedChunkGenerator.class.getDeclaredField("globalFluidPicker");
        fluidPicker.setAccessible(true);
        MultiPackResourceManager resources = new MultiPackResourceManager(PackType.SERVER_DATA, List.of(ServerPacksSource.createVanillaPackSource().fullResources()));
        TagLoader.loadTagsForExistingRegistries(resources, new RegistryAccess.ImmutableRegistryAccess(List.<Registry<?>>of(BuiltInRegistries.BLOCK))).forEach(Registry.PendingTags::apply);
        lookup = VanillaRegistries.createWorldLookup();
        HolderLookup.RegistryLookup<Biome> biomes = lookup.lookupOrThrow(Registries.BIOME);
        containers = new PalettedContainerFactory(
            Strategy.createForBlockStates(Block.BLOCK_STATE_REGISTRY), Blocks.AIR.defaultBlockState(), null,
            Strategy.createForBiomes(biomeIds(biomes)), biomes.getOrThrow(Biomes.PLAINS), null
        );
        HolderGetter<NoiseGeneratorSettings> settings = lookup.lookupOrThrow(Registries.NOISE_SETTINGS);
        Holder<NoiseGeneratorSettings> overworldHolder = settings.getOrThrow(ResourceKey.create(Registries.NOISE_SETTINGS, Identifier.withDefaultNamespace("overworld")));
        overworldSettings = overworldHolder.value();
        HolderGetter<MultiNoiseBiomeSourceParameterList> presets = lookup.lookupOrThrow(Registries.MULTI_NOISE_BIOME_SOURCE_PARAMETER_LIST);
        overworld = new NoiseBasedChunkGenerator(MultiNoiseBiomeSource.createFromPreset(presets.getOrThrow(MultiNoiseBiomeSourceParameterLists.OVERWORLD)), overworldHolder);
    }

    static ProtoChunk empty(ChunkPos pos, LevelHeightAccessor heights) {
        return new ProtoChunk(pos, UpgradeData.EMPTY, heights, containers, null);
    }

    static ProtoChunk generate(long seed, int chunkX, int chunkZ) throws ReflectiveOperationException {
        RandomState state = states.computeIfAbsent(seed, s -> RandomState.create(lookup.lookupOrThrow(Registries.NOISE), s, overworldSettings));
        ProtoChunk[] chunks = new ProtoChunk[9];
        for (int i = 0; i < 9; i++) {
            chunks[i] = empty(new ChunkPos(chunkX + i % 3 - 1, chunkZ + i / 3 - 1), LevelHeightAccessor.create(-64, 384));
            doCreateBiomes.invoke(overworld, Blender.empty(), state, chunks[i]);
            chunks[i].setPersistedStatus(ChunkStatus.BIOMES);
        }
        ProtoChunk center = chunks[4];
        NoiseSettings noise = overworldSettings.noiseSettings().clampToHeightAccessor(center.getHeightAccessorForGeneration());
        ChunkPos pos = center.getPos();
        DensityVolume volume = new DensityVolume(16, noise.height(), 16, pos.getMinBlockX(), noise.minY(), pos.getMinBlockZ());
        @SuppressWarnings("unchecked")
        Aquifer.FluidPicker picker = ((Supplier<Aquifer.FluidPicker>) fluidPicker.get(overworld)).get();
        try (NoiseChunk noiseChunk = new NoiseChunk(state, Beardifier.EMPTY, overworldSettings, picker, Blender.empty(), volume)) {
            doFill.invoke(overworld, noiseChunk, center);
            Set<Holder<Biome>> possible = new HashSet<>();
            for (ProtoChunk chunk : chunks) {
                chunk.collectBiomesInPalette(possible);
            }
            WorldGenerationContext context = new WorldGenerationContext(overworld, center.getHeightAccessorForGeneration());
            MaterialRule rule = overworldSettings.materialRule().value();
            state.surfaceSystem().buildSurface(state, biomeManager(seed, chunks), context, center, noiseChunk, rule, possible);
            generateCarvers.invoke(overworld, center, Blender.empty(), noiseChunk, state, biomeManager(seed, chunks), null, rule);
        }
        return center;
    }

    static BiomeManager biomeManager(long seed, ProtoChunk[] chunks) {
        ChunkPos pos = chunks[4].getPos();
        return new BiomeManager((quartX, quartY, quartZ) -> {
            int dx = (quartX >> 2) - pos.x() + 1;
            int dz = (quartZ >> 2) - pos.z() + 1;
            if (dx < 0 || dx > 2 || dz < 0 || dz > 2) {
                throw new IllegalStateException("the biome at quart " + quartX + "," + quartZ + " is outside the region");
            }
            return chunks[dz * 3 + dx].getNoiseBiome(quartX, quartY, quartZ);
        }, BiomeManager.obfuscateSeed(seed));
    }

    static IdMap<Holder<Biome>> biomeIds(HolderLookup.RegistryLookup<Biome> biomes) {
        List<Holder<Biome>> holders = new ArrayList<>(biomes.listElements().toList());
        Map<ResourceKey<Biome>, Integer> ids = new HashMap<>();
        for (int i = 0; i < holders.size(); i++) {
            ids.put(holders.get(i).unwrapKey().orElseThrow(), i);
        }
        return new IdMap<>() {
            public int getId(Holder<Biome> holder) {
                return ids.getOrDefault(holder.unwrapKey().orElseThrow(), -1);
            }

            public Holder<Biome> byId(int id) {
                return id >= 0 && id < holders.size() ? holders.get(id) : null;
            }

            public int size() {
                return holders.size();
            }

            public Iterator<Holder<Biome>> iterator() {
                return holders.iterator();
            }
        };
    }
}
