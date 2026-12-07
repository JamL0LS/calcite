import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.lang.reflect.Field;
import java.lang.reflect.Modifier;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Map;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.SpawnPlacementType;
import net.minecraft.world.entity.SpawnPlacementTypes;
import net.minecraft.world.entity.SpawnPlacements;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.FluidState;

public class SpawnRules {
    static final BlockPos ORIGIN = BlockPos.ZERO;

    static class Lone implements BlockGetter {
        BlockState state;

        @Override
        public BlockEntity getBlockEntity(final BlockPos pos) {
            return null;
        }

        @Override
        public BlockState getBlockState(final BlockPos pos) {
            return pos.equals(ORIGIN) ? state : Blocks.AIR.defaultBlockState();
        }

        @Override
        public FluidState getFluidState(final BlockPos pos) {
            return getBlockState(pos).getFluidState();
        }

        @Override
        public int getHeight() {
            return 384;
        }

        @Override
        public int getMinY() {
            return -64;
        }
    }

    static String placementName(SpawnPlacementType placement) throws Exception {
        for (Field field : SpawnPlacementTypes.class.getDeclaredFields()) {
            if (Modifier.isStatic(field.getModifiers()) && field.get(null) == placement) {
                return field.getName().toLowerCase();
            }
        }
        throw new IllegalStateException("an unknown spawn placement type " + placement);
    }

    static String validSpawn(Block block, Lone getter) {
        boolean matchesDefault = true;
        boolean stateFree = true;
        JsonArray firstPassing = null;
        for (BlockState state : block.getStateDefinition().getPossibleStates()) {
            getter.state = state;
            boolean defaultRule = state.isFaceSturdy(getter, ORIGIN, Direction.UP) && state.getLightEmission() < 14;
            JsonArray passing = new JsonArray();
            for (EntityType<?> type : BuiltInRegistries.ENTITY_TYPE) {
                boolean valid = state.isValidSpawn(getter, ORIGIN, type);
                if (valid != defaultRule) {
                    matchesDefault = false;
                }
                if (valid) {
                    passing.add(BuiltInRegistries.ENTITY_TYPE.getKey(type).toString());
                }
            }
            if (firstPassing == null) {
                firstPassing = passing;
            } else if (!firstPassing.equals(passing)) {
                stateFree = false;
            }
        }
        if (matchesDefault) {
            return "default";
        }
        if (!stateFree) {
            throw new IllegalStateException(BuiltInRegistries.BLOCK.getKey(block) + " has a spawn rule that is neither the default nor the same for every state");
        }
        return firstPassing.toString();
    }

    public static void main(String[] args) throws Exception {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        JsonObject root = new JsonObject();
        JsonArray categories = new JsonArray();
        for (MobCategory category : MobCategory.values()) {
            JsonObject entry = new JsonObject();
            entry.addProperty("name", category.getName());
            entry.addProperty("max", category.getMaxInstancesPerChunk());
            entry.addProperty("friendly", category.isFriendly());
            entry.addProperty("persistent", category.isPersistent());
            entry.addProperty("despawn_distance", category.getDespawnDistance());
            entry.addProperty("no_despawn_distance", category.getNoDespawnDistance());
            categories.add(entry);
        }
        root.add("categories", categories);
        Field dataField = SpawnPlacements.class.getDeclaredField("DATA_BY_TYPE");
        dataField.setAccessible(true);
        Map<?, ?> data = (Map<?, ?>) dataField.get(null);
        Field scaleField = EntityType.class.getDeclaredField("spawnDimensionsScale");
        scaleField.setAccessible(true);
        Field immuneField = EntityType.class.getDeclaredField("immuneTo");
        immuneField.setAccessible(true);
        JsonArray types = new JsonArray();
        for (EntityType<?> type : BuiltInRegistries.ENTITY_TYPE) {
            JsonObject entry = new JsonObject();
            entry.addProperty("id", BuiltInRegistries.ENTITY_TYPE.getKey(type).toString());
            entry.addProperty("far_from_player", type.canSpawnFarFromPlayer());
            entry.addProperty("scale", Integer.toString(Float.floatToRawIntBits(scaleField.getFloat(type))));
            entry.addProperty("immune_to", ((net.minecraft.tags.TagKey<?>) immuneField.get(type)).location().toString());
            entry.addProperty("registered", data.containsKey(type));
            entry.addProperty("placement", placementName(SpawnPlacements.getPlacementType(type)));
            entry.addProperty("heightmap", SpawnPlacements.getHeightmapType(type).getSerializationKey());
            types.add(entry);
        }
        root.add("types", types);
        JsonArray blocks = new JsonArray();
        Lone getter = new Lone();
        for (Block block : BuiltInRegistries.BLOCK) {
            blocks.add(validSpawn(block, getter));
        }
        root.add("valid_spawn", blocks);
        JsonArray fortress = new JsonArray();
        for (net.minecraft.util.random.Weighted<net.minecraft.world.level.biome.MobSpawnSettings.SpawnerData> weighted
            : net.minecraft.world.level.levelgen.structure.structures.NetherFortressStructure.FORTRESS_ENEMIES.unwrap()) {
            JsonObject entry = new JsonObject();
            entry.addProperty("type", BuiltInRegistries.ENTITY_TYPE.getKey(weighted.value().type()).toString());
            if (weighted.value().count() instanceof net.minecraft.util.valueproviders.ConstantInt constant) {
                entry.addProperty("count", constant.value());
            } else if (weighted.value().count() instanceof net.minecraft.util.valueproviders.UniformInt uniform) {
                JsonObject count = new JsonObject();
                count.addProperty("type", "minecraft:uniform");
                count.addProperty("min_inclusive", uniform.minInclusive());
                count.addProperty("max_inclusive", uniform.maxInclusive());
                entry.add("count", count);
            } else {
                throw new IllegalStateException("a fortress enemy has an unknown count provider");
            }
            entry.addProperty("weight", weighted.weight());
            fortress.add(entry);
        }
        root.add("fortress_enemies", fortress);
        Files.writeString(Path.of(args[0]), root.toString());
    }
}
