import java.io.BufferedOutputStream;
import java.io.PrintStream;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.SharedConstants;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.HolderSet;
import net.minecraft.core.LayeredRegistryAccess;
import net.minecraft.core.Registry;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponentInitializers;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.Identifier;
import net.minecraft.resources.RegistryDataLoader;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.RegistryLayer;
import net.minecraft.server.ReloadableServerRegistries;
import net.minecraft.server.packs.PackType;
import net.minecraft.server.packs.repository.ServerPacksSource;
import net.minecraft.server.packs.resources.MultiPackResourceManager;
import net.minecraft.tags.EnchantmentTags;
import net.minecraft.tags.TagLoader;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.EnchantmentInstance;
import net.minecraft.world.level.levelgen.LegacyRandomSource;

public class EnchantingParity {
    static final String[] ITEMS = {
        "minecraft:book",
        "minecraft:diamond_pickaxe",
        "minecraft:golden_sword",
        "minecraft:wooden_axe",
        "minecraft:netherite_shovel",
        "minecraft:iron_chestplate",
        "minecraft:leather_boots",
        "minecraft:chainmail_leggings",
        "minecraft:turtle_helmet",
        "minecraft:golden_helmet",
        "minecraft:bow",
        "minecraft:crossbow",
        "minecraft:trident",
        "minecraft:mace",
        "minecraft:iron_spear",
        "minecraft:fishing_rod",
        "minecraft:shears",
        "minecraft:carrot_on_a_stick",
        "minecraft:stick",
        "minecraft:enchanted_book",
    };
    static final long[] SEEDS = {0L, 1L, 2L, 3L, 42L, -7L, 123_456_789L, -987_654_321L, 2_147_483_647L, -2_147_483_648L};
    static final int SELECTION_SEEDS = 40;
    static final int SLOTS = 3;
    static final int MAX_BOOKCASES = 17;
    static final int MAX_COST = 45;
    static final int[] HIGH_COSTS = {60, 100, 1000};
    static final int NEXT_BOUND = 1000;

    public static void main(String[] args) throws Exception {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        PrintStream out = new PrintStream(new BufferedOutputStream(System.out, 1 << 16), false);
        MultiPackResourceManager resources = new MultiPackResourceManager(PackType.SERVER_DATA, List.of(ServerPacksSource.createVanillaPackSource().fullResources()));
        LayeredRegistryAccess<RegistryLayer> layers = RegistryLayer.createRegistryAccess();
        List<Registry.PendingTags<?>> staticTags = TagLoader.loadTagsForExistingRegistries(resources, layers.getLayer(RegistryLayer.STATIC));
        List<HolderLookup.RegistryLookup<?>> lookups = TagLoader.buildUpdatedLookups(layers.getAccessForLoading(RegistryLayer.WORLD), staticTags);
        RegistryAccess.Frozen world = RegistryDataLoader.load(resources, lookups, RegistryDataLoader.WORLD_REGISTRIES, Runnable::run).join();
        staticTags.forEach(Registry.PendingTags::apply);
        layers = layers.replaceFrom(RegistryLayer.WORLD, world);
        ReloadableServerRegistries.LoadResult loaded = ReloadableServerRegistries.reload(layers, List.of(), resources, Runnable::run).join();
        HolderLookup.Provider lookup = loaded.lookupWithUpdatedTags();
        BuiltInRegistries.DATA_COMPONENT_INITIALIZERS.build(lookup).forEach(DataComponentInitializers.PendingComponents::apply);
        HolderSet.Named<Enchantment> table = lookup.lookupOrThrow(Registries.ENCHANTMENT).getOrThrow(EnchantmentTags.IN_ENCHANTING_TABLE);
        for (String name : ITEMS) {
            ItemStack stack = new ItemStack(BuiltInRegistries.ITEM.getValue(Identifier.parse(name)));
            for (long seed : SEEDS) {
                for (int slot = 0; slot < SLOTS; slot++) {
                    for (int bookcases = 0; bookcases <= MAX_BOOKCASES; bookcases++) {
                        RandomSource random = new LegacyRandomSource(seed);
                        int cost = EnchantmentHelper.getEnchantmentCost(random, slot, bookcases, stack);
                        out.println("cost " + name + " " + seed + " " + slot + " " + bookcases + " = " + cost + " " + random.nextInt(NEXT_BOUND));
                    }
                }
            }
            List<Long> seeds = new ArrayList<>();
            for (long seed = 0; seed < SELECTION_SEEDS; seed++) {
                seeds.add(seed * 7_919L - 100_000L);
            }
            for (long seed : SEEDS) {
                seeds.add(seed);
            }
            List<Integer> costs = new ArrayList<>();
            for (int cost = 1; cost <= MAX_COST; cost++) {
                costs.add(cost);
            }
            for (int cost : HIGH_COSTS) {
                costs.add(cost);
            }
            for (long seed : seeds) {
                for (int cost : costs) {
                    RandomSource random = new LegacyRandomSource(seed);
                    List<EnchantmentInstance> chosen = EnchantmentHelper.selectEnchantment(random, stack, cost, table.stream());
                    List<String> shown = new ArrayList<>();
                    for (EnchantmentInstance instance : chosen) {
                        Holder<Enchantment> enchantment = instance.enchantment();
                        shown.add(enchantment.unwrapKey().orElseThrow().identifier() + ":" + instance.level());
                    }
                    out.println("select " + name + " " + seed + " " + cost + " = " + String.join(",", shown) + " " + random.nextInt(NEXT_BOUND));
                }
            }
        }
        out.flush();
    }
}
