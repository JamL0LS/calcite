import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.SharedConstants;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.entity.ai.village.poi.PoiType;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.npc.villager.VillagerProfession;
import net.minecraft.world.entity.npc.villager.VillagerType;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;

public class VillagerData {
    public static void main(String[] args) throws Exception {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        JsonObject root = new JsonObject();
        JsonArray pois = new JsonArray();
        for (int id = 0; id < BuiltInRegistries.POINT_OF_INTEREST_TYPE.size(); id++) {
            PoiType type = BuiltInRegistries.POINT_OF_INTEREST_TYPE.byId(id);
            JsonObject entry = new JsonObject();
            entry.addProperty("name", BuiltInRegistries.POINT_OF_INTEREST_TYPE.getKey(type).toString());
            entry.addProperty("max_tickets", type.maxTickets());
            entry.addProperty("valid_range", type.validRange());
            JsonArray states = new JsonArray();
            for (int state = 0; state < Block.BLOCK_STATE_REGISTRY.size(); state++) {
                BlockState blockState = Block.BLOCK_STATE_REGISTRY.byId(state);
                if (type.is(blockState)) {
                    states.add(state);
                }
            }
            entry.add("states", states);
            pois.add(entry);
        }
        root.add("poi_types", pois);
        JsonArray professions = new JsonArray();
        for (int id = 0; id < BuiltInRegistries.VILLAGER_PROFESSION.size(); id++) {
            VillagerProfession profession = BuiltInRegistries.VILLAGER_PROFESSION.byId(id);
            JsonObject entry = new JsonObject();
            entry.addProperty("name", BuiltInRegistries.VILLAGER_PROFESSION.getKey(profession).toString());
            JsonArray held = new JsonArray();
            JsonArray acquirable = new JsonArray();
            for (int poi = 0; poi < BuiltInRegistries.POINT_OF_INTEREST_TYPE.size(); poi++) {
                Holder<PoiType> holder = BuiltInRegistries.POINT_OF_INTEREST_TYPE.get(poi).orElseThrow();
                if (profession.heldJobSite().test(holder)) {
                    held.add(poi);
                }
                if (profession.acquirableJobSite() != VillagerProfession.ALL_ACQUIRABLE_JOBS && profession.acquirableJobSite().test(holder)) {
                    acquirable.add(poi);
                }
            }
            entry.add("held_job_site", held);
            entry.add("acquirable_job_site", acquirable);
            entry.addProperty("acquires_any_job_site", profession.acquirableJobSite() == VillagerProfession.ALL_ACQUIRABLE_JOBS);
            JsonArray requested = new JsonArray();
            for (Item item : profession.requestedItems()) {
                requested.add(BuiltInRegistries.ITEM.getId(item));
            }
            entry.add("requested_items", requested);
            JsonArray secondary = new JsonArray();
            for (Block block : profession.secondaryPoi()) {
                secondary.add(BuiltInRegistries.BLOCK.getId(block));
            }
            entry.add("secondary_poi", secondary);
            entry.addProperty("work_sound", profession.workSound() == null ? -1 : BuiltInRegistries.SOUND_EVENT.getId(profession.workSound()));
            JsonArray trades = new JsonArray();
            for (int level = 1; level <= 5; level++) {
                var key = profession.getTrades(level);
                trades.add(key == null ? "" : key.identifier().toString());
            }
            entry.add("trade_sets", trades);
            professions.add(entry);
        }
        root.add("professions", professions);
        java.lang.reflect.Field byBiome = VillagerType.class.getDeclaredField("BY_BIOME");
        byBiome.setAccessible(true);
        java.util.Map<?, ?> biomes = (java.util.Map<?, ?>) byBiome.get(null);
        java.util.TreeMap<String, String> sorted = new java.util.TreeMap<>();
        biomes.forEach((biome, type) -> sorted.put(((ResourceKey<?>) biome).identifier().toString(), ((ResourceKey<?>) type).identifier().toString()));
        JsonObject types = new JsonObject();
        sorted.forEach(types::addProperty);
        root.add("villager_type_by_biome", types);
        Files.writeString(Path.of(args[0]), root.toString());
    }
}
