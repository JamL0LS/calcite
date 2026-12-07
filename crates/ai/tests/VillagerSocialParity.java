import com.google.common.collect.ImmutableList;
import com.mojang.datafixers.util.Pair;
import it.unimi.dsi.fastutil.objects.Object2BooleanOpenHashMap;
import java.io.PrintStream;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.Holder;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.dedicated.DedicatedServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.util.debug.LevelDebugSynchronizers;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.AgeableMob;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.behavior.Behavior;
import net.minecraft.world.entity.ai.behavior.BehaviorControl;
import net.minecraft.world.entity.ai.behavior.EntityTracker;
import net.minecraft.world.entity.ai.behavior.GateBehavior;
import net.minecraft.world.entity.ai.behavior.GiveGiftToHero;
import net.minecraft.world.entity.ai.behavior.InteractWith;
import net.minecraft.world.entity.ai.behavior.LookAndFollowTradingPlayerSink;
import net.minecraft.world.entity.ai.behavior.PlayTagWithOtherKids;
import net.minecraft.world.entity.ai.behavior.PositionTracker;
import net.minecraft.world.entity.ai.behavior.ReactToBell;
import net.minecraft.world.entity.ai.behavior.RingBell;
import net.minecraft.world.entity.ai.behavior.SetLookAndInteract;
import net.minecraft.world.entity.ai.behavior.ShowTradesToPlayer;
import net.minecraft.world.entity.ai.behavior.SocializeAtBell;
import net.minecraft.world.entity.ai.behavior.TradeWithVillager;
import net.minecraft.world.entity.ai.behavior.VillagerGoalPackages;
import net.minecraft.world.entity.ai.behavior.VillagerMakeLove;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.entity.ai.memory.NearestVisibleLivingEntities;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.animal.feline.Cat;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.schedule.Activity;
import net.minecraft.world.food.VillagerFood;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.trading.ItemCost;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;

public class VillagerSocialParity {
    static final int NEIGHBOURS = 3;
    static final int PLAYERS = 2;
    static final int CAT = 40;
    static final int CHILD = 50;
    static final int[] SEEN = {20, 21, 22, 30, 31, CAT};
    static final int[][] CALM_HOMES = {{0, 4}, {3, -2}, {-4, 1}};
    static Item[] ITEMS;

    public static void main(String[] args) {
        PrintStream out = System.out;
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        VillageShell.bindTags();
        Townie.bootstrap();
        ITEMS = new Item[] {Items.AIR, Items.WHEAT_SEEDS, Items.BONE_MEAL, Items.BREAD, Items.CARROT, Items.WHEAT, Items.EMERALD};
        for (Item item : ITEMS) {
            DataComponentMap.Builder components = DataComponentMap.builder().set(DataComponents.MAX_STACK_SIZE, item == Items.WHEAT_SEEDS ? 16 : 64);
            if (item == Items.BREAD) {
                components.set(DataComponents.VILLAGER_FOOD, new VillagerFood(4));
            } else if (item == Items.CARROT) {
                components.set(DataComponents.VILLAGER_FOOD, new VillagerFood(1));
            }
            item.builtInRegistryHolder().bindComponents(components.build());
        }
        Holder<?> home = VillageShell.kind(0);
        out.println("kind 0 " + home.hashCode() + " " + VillageShell.kind(0).value().maxTickets() + " " + VillageShell.kind(0).value().validRange());
        int ticks = Integer.parseInt(args[0]);
        try {
            for (int index = 1; index < args.length; index++) {
                run(out, Long.parseLong(args[index]), ticks);
            }
        } catch (Throwable error) {
            for (Throwable cause = error; cause != null; cause = cause.getCause()) {
                out.println("failure " + cause);
                for (StackTraceElement element : cause.getStackTrace()) {
                    out.println("failure   " + element);
                }
            }
            System.exit(1);
        }
    }

    @SuppressWarnings("unchecked")
    static <T> T get(Object target, Class<?> owner, String name) {
        try {
            Field field = owner.getDeclaredField(name);
            field.setAccessible(true);
            return (T) field.get(target);
        } catch (ReflectiveOperationException error) {
            throw new IllegalStateException(error);
        }
    }

    static int around(RandomSource script, int spread) {
        return script.nextInt(spread * 2 + 1) - spread;
    }

    static MobShell.Shell level(long seed) {
        MobShell.Shell level = MobShell.level(true);
        MobShell.set(level, Level.class, "random", RandomSource.create(seed + 2));
        MobShell.set(level, Level.class, "dimension", Level.OVERWORLD);
        MobShell.set(level, Level.class, "registryAccess", RegistryAccess.fromRegistryOfRegistries(BuiltInRegistries.REGISTRY));
        level.pois = VillageShell.Pois.create();
        level.bells = new HashMap<>();
        DedicatedServer server = MobShell.allocate(DedicatedServer.class);
        Map<ResourceKey<Level>, ServerLevel> levels = new HashMap<>();
        levels.put(Level.OVERWORLD, level);
        MobShell.set(server, MinecraftServer.class, "levels", levels);
        MobShell.set(level, ServerLevel.class, "server", server);
        LevelDebugSynchronizers debug = MobShell.allocate(LevelDebugSynchronizers.class);
        MobShell.set(debug, LevelDebugSynchronizers.class, "sleeping", true);
        MobShell.set(level, ServerLevel.class, "debugSynchronizers", debug);
        return level;
    }

    static void reseed(RandomSource script, BehaviorControl<?> gate) throws ReflectiveOperationException {
        BehaviorParity.reseed(script, (GateBehavior<?>) gate);
    }

    static BehaviorControl<? super Townie> look(String name) throws ReflectiveOperationException {
        Method method = VillagerGoalPackages.class.getDeclaredMethod(name);
        method.setAccessible(true);
        return ((Pair<Integer, BehaviorControl<LivingEntity>>) method.invoke(null)).getSecond();
    }

    static List<BehaviorControl<? super Townie>> behaviors(RandomSource script) throws ReflectiveOperationException {
        BehaviorControl<? super Townie> full = look("getFullLookBehavior");
        reseed(script, full);
        BehaviorControl<? super Townie> minimal = look("getMinimalLookBehavior");
        reseed(script, minimal);
        return List.of(
            SetLookAndInteract.create(EntityTypes.PLAYER, 4),
            InteractWith.<Townie, AgeableMob>of(EntityTypes.VILLAGER, 8, AgeableMob::canBreed, AgeableMob::canBreed, MemoryModuleType.BREED_TARGET, 0.5F, 2),
            InteractWith.of(EntityTypes.VILLAGER, 8, MemoryModuleType.INTERACTION_TARGET, 0.5F, 2),
            InteractWith.of(EntityTypes.CAT, 8, MemoryModuleType.INTERACTION_TARGET, 0.5F, 2),
            SocializeAtBell.create(),
            RingBell.create(),
            ReactToBell.create(),
            PlayTagWithOtherKids.create(),
            new TradeWithVillager(),
            new ShowTradesToPlayer(400, 1600),
            new LookAndFollowTradingPlayerSink(0.5F),
            new VillagerMakeLove(),
            new GiveGiftToHero(100),
            full,
            minimal
        );
    }

    static Townie townie(MobShell.Shell level, int id, long seed, List<String> log, List<MemoryModuleType<?>> memories) {
        Townie townie = Townie.create(level, id, seed, log, memories);
        MobShell.set(townie, AbstractVillager.class, "inventory", new SimpleContainer(8));
        MobShell.set(townie, Entity.class, "eyeHeight", 1.62F);
        MobShell.set(townie, Entity.class, "levelCallback", net.minecraft.world.level.entity.EntityInLevelCallback.NULL);
        MobShell.set(townie, Entity.class, "passengers", ImmutableList.of());
        MobShell.set(townie, Villager.class, "foodLevel", 12);
        return townie;
    }

    static NearestVisibleLivingEntities visible(List<LivingEntity> nearby, Set<Integer> sight) {
        NearestVisibleLivingEntities visible = MobShell.allocate(NearestVisibleLivingEntities.class);
        Object2BooleanOpenHashMap<LivingEntity> cache = new Object2BooleanOpenHashMap<>(nearby.size());
        Predicate<LivingEntity> test = entity -> sight.contains(entity.getId());
        Predicate<LivingEntity> lineOfSight = entity -> cache.computeIfAbsent(entity, test);
        MobShell.set(visible, NearestVisibleLivingEntities.class, "nearbyEntities", nearby);
        MobShell.set(visible, NearestVisibleLivingEntities.class, "lineOfSightTest", lineOfSight);
        return visible;
    }

    static String tracker(PositionTracker tracker) {
        if (tracker instanceof EntityTracker entity) {
            boolean eye = get(entity, EntityTracker.class, "trackEyeHeight");
            return "e" + entity.getEntity().getId() + (eye ? "^" : "");
        }
        BlockPos pos = tracker.currentBlockPosition();
        return pos.getX() + "," + pos.getY() + "," + pos.getZ();
    }

    static String walk(Optional<WalkTarget> walk) {
        return walk.map(found -> tracker(found.getTarget()) + "@" + Float.floatToIntBits(found.getSpeedModifier()) + "/" + found.getCloseEnoughDist()).orElse("-");
    }

    static String entity(Optional<? extends Entity> entity) {
        return entity.map(found -> Integer.toString(found.getId())).orElse("-");
    }

    static String memories(Brain<?> brain) {
        return walk(brain.getMemory(MemoryModuleType.WALK_TARGET)) + " " + brain.getMemory(MemoryModuleType.LOOK_TARGET).map(VillagerSocialParity::tracker).orElse("-") + " "
            + entity(brain.getMemory(MemoryModuleType.INTERACTION_TARGET)) + " " + entity(brain.getMemory(MemoryModuleType.BREED_TARGET));
    }

    static String inventory(SimpleContainer inventory) {
        StringBuilder line = new StringBuilder();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            line.append(stack.isEmpty() ? "-" : BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath() + "x" + stack.getCount()).append(slot == 7 ? "" : ",");
        }
        return line.toString();
    }

    static String events(List<String> log) {
        List<String> events = new ArrayList<>(log);
        Collections.sort(events);
        log.clear();
        return String.join(";", events);
    }

    static void run(PrintStream out, long seed, int ticks) throws ReflectiveOperationException {
        RandomSource script = RandomSource.create(seed);
        MobShell.Shell level = level(seed);
        List<String> log = new ArrayList<>();
        level.log = log;
        Townie body = townie(level, 7, seed + 10, log, List.of(
            MemoryModuleType.WALK_TARGET, MemoryModuleType.LOOK_TARGET, MemoryModuleType.INTERACTION_TARGET, MemoryModuleType.BREED_TARGET,
            MemoryModuleType.NEAREST_VISIBLE_LIVING_ENTITIES, MemoryModuleType.VISIBLE_VILLAGER_BABIES, MemoryModuleType.NEAREST_VISIBLE_PLAYER,
            MemoryModuleType.MEETING_POINT, MemoryModuleType.HEARD_BELL_TIME
        ));
        Brain<Villager> brain = body.getBrain();
        brain.addActivity(Activity.IDLE, ImmutableList.of(), Set.of(), Set.of());
        brain.addActivity(Activity.HIDE, ImmutableList.of(), Set.of(Pair.of(MemoryModuleType.HEARD_BELL_TIME, MemoryStatus.VALUE_PRESENT)), Set.of());
        brain.setDefaultActivity(Activity.IDLE);
        brain.useDefaultActivity();
        body.offers = new MerchantOffers();
        Map<Integer, LivingEntity> byId = new HashMap<>();
        List<Townie> neighbours = new ArrayList<>();
        List<List<String>> logs = new ArrayList<>();
        for (int index = 0; index < NEIGHBOURS; index++) {
            List<String> own = new ArrayList<>();
            logs.add(own);
            Townie neighbour = townie(level, 20 + index, seed + 20 + index * 2, own, List.of(MemoryModuleType.WALK_TARGET, MemoryModuleType.LOOK_TARGET, MemoryModuleType.INTERACTION_TARGET, MemoryModuleType.BREED_TARGET));
            MobShell.place(neighbour, (seed & 1) == 1 ? 1.5 + index * 0.5 : 2.5 + index, 0.0, 0.5, 0.6F, 1.95F);
            neighbours.add(neighbour);
            byId.put(neighbour.getId(), neighbour);
        }
        Townie child = townie(level, CHILD, seed + 60, log, List.of(MemoryModuleType.HOME));
        level.entities.remove(child);
        body.offspring = child;
        body.breedScript = RandomSource.create(seed + 70);
        List<Watcher> players = new ArrayList<>();
        for (int index = 0; index < PLAYERS; index++) {
            Watcher player = Watcher.create(level, 30 + index);
            player.moveTo(-2.5 - index, 0.0, 0.5);
            players.add(player);
            byId.put(player.getId(), player);
        }
        Cat cat = MobShell.allocate(Cat.class);
        MobShell.set(cat, Entity.class, "id", CAT);
        MobShell.set(cat, Entity.class, "type", EntityTypes.CAT);
        MobShell.place(cat, 0.5, 0.0, 3.5, 0.6F, 0.7F);
        byId.put(CAT, cat);
        Set<Integer> sight = new HashSet<>(List.of(20, 21, 30, CAT));
        if ((seed & 1) == 1) {
            for (Watcher player : players) {
                player.hero = true;
            }
            brain.setMemory(MemoryModuleType.NEAREST_VISIBLE_PLAYER, (Player) players.get(0));
            List<LivingEntity> everyone = new ArrayList<>();
            for (int id : SEEN) {
                everyone.add(byId.get(id));
            }
            brain.setMemory(MemoryModuleType.NEAREST_VISIBLE_LIVING_ENTITIES, visible(everyone, sight));
            body.getInventory().setItem(0, new ItemStack(Items.BREAD, 20));
            for (Townie neighbour : neighbours) {
                neighbour.getInventory().setItem(0, new ItemStack(Items.BREAD, 20));
            }
            for (int[] home : CALM_HOMES) {
                level.pois.add(new BlockPos(home[0], 0, home[1]), 0, false);
            }
        }
        List<BehaviorControl<? super Townie>> behaviors = behaviors(script);
        for (int tick = 0; tick < ticks; tick++) {
            SocialScene.change(script, level, body, neighbours, players, cat, byId, sight, (seed & 1) == 1);
            level.time++;
            for (BehaviorControl<? super Townie> behavior : behaviors) {
                if (behavior.getStatus() == Behavior.Status.STOPPED) {
                    behavior.tryStart(level, body, level.time);
                }
            }
            StringBuilder running = new StringBuilder();
            for (BehaviorControl<? super Townie> behavior : behaviors) {
                if (behavior.getStatus() == Behavior.Status.RUNNING) {
                    behavior.tickOrStop(level, body, level.time);
                }
                running.append(behavior.getStatus() == Behavior.Status.RUNNING ? 'R' : '.');
            }
            StringBuilder others = new StringBuilder();
            for (int index = 0; index < NEIGHBOURS; index++) {
                Townie neighbour = neighbours.get(index);
                others.append(" | ").append(memories(neighbour.getBrain())).append(" ").append((int) get(neighbour, Villager.class, "foodLevel"))
                    .append(" ").append(inventory(neighbour.getInventory())).append(" ").append(events(logs.get(index)));
            }
            String home = child.getBrain().getMemory(MemoryModuleType.HOME).map(at -> at.pos().getX() + "," + at.pos().getZ()).orElse("-");
            out.println(
                seed + " " + tick + " " + running + " " + memories(brain) + " " + brain.getActiveNonCoreActivity().map(Activity::getName).orElse("-") + " "
                    + (int) get(body, Villager.class, "foodLevel") + " " + inventory(body.getInventory()) + " " + home + " " + events(log) + others
            );
        }
    }
}
