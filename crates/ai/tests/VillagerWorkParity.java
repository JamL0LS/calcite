import java.io.PrintStream;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.ItemTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.behavior.Behavior;
import net.minecraft.world.entity.ai.behavior.BehaviorControl;
import net.minecraft.world.entity.ai.behavior.HarvestFarmland;
import net.minecraft.world.entity.ai.behavior.PositionTracker;
import net.minecraft.world.entity.ai.behavior.UseBonemeal;
import net.minecraft.world.entity.ai.behavior.WorkAtComposter;
import net.minecraft.world.entity.ai.behavior.WorkAtPoi;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.npc.villager.AbstractVillager;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gamerules.GameRules;

public class VillagerWorkParity {
    static final int SPAN = 3;
    static final List<Item> STOCK = new ArrayList<>();

    public static void main(String[] args) {
        PrintStream out = System.out;
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        Townie.bootstrap();
        VillageShell.bind(Items.WHEAT_SEEDS.builtInRegistryHolder(), Set.of(ItemTags.VILLAGER_PLANTABLE_SEEDS));
        VillageShell.bind(Items.CARROT.builtInRegistryHolder(), Set.of(ItemTags.VILLAGER_PLANTABLE_SEEDS));
        STOCK.addAll(List.of(Items.AIR, Items.WHEAT_SEEDS, Items.BONE_MEAL, Items.BREAD, Items.CARROT));
        for (Item item : STOCK.subList(1, STOCK.size())) {
            item.builtInRegistryHolder().bindComponents(DataComponentMap.builder().set(DataComponents.MAX_STACK_SIZE, 64).build());
        }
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

    static int around(RandomSource script, int spread) {
        return script.nextInt(spread * 2 + 1) - spread;
    }

    static BlockState block(RandomSource script) {
        return switch (script.nextInt(5)) {
            case 0 -> Blocks.AIR.defaultBlockState();
            case 1 -> Blocks.FARMLAND.defaultBlockState();
            case 2 -> Blocks.STONE.defaultBlockState();
            default -> ((CropBlock) Blocks.WHEAT).getStateForAge(script.nextInt(8));
        };
    }

    static void fill(MobShell.Shell level) {
        for (int x = -SPAN; x <= SPAN; x++) {
            for (int z = -SPAN; z <= SPAN; z++) {
                for (int y = -2; y <= 2; y++) {
                    BlockState state = y == -2 ? Blocks.STONE.defaultBlockState() : y == -1 ? Blocks.FARMLAND.defaultBlockState() : Blocks.AIR.defaultBlockState();
                    level.placed.put(BlockPos.asLong(x, y, z), state);
                }
            }
        }
    }

    static void change(RandomSource script, MobShell.Shell level, Townie body) {
        SimpleContainer inventory = body.getInventory();
        switch (script.nextInt(14)) {
            case 0, 1 -> {
                int x = around(script, SPAN - 1);
                int z = around(script, SPAN - 1);
                MobShell.place(body, x + 0.5 + around(script, 1) * 0.25, 0.0, z + 0.5 + around(script, 1) * 0.25, 0.6F, 1.95F);
            }
            case 2, 3, 4 -> {
                BlockPos pos = new BlockPos(around(script, SPAN), script.nextInt(3) - 1, around(script, SPAN));
                level.placed.put(pos.asLong(), block(script));
            }
            case 5 -> {
                int slot = script.nextInt(inventory.getContainerSize());
                Item item = STOCK.get(script.nextInt(STOCK.size()));
                inventory.setItem(slot, item == Items.AIR ? ItemStack.EMPTY : new ItemStack(item, 1 + script.nextInt(3)));
            }
            case 6 -> {
                BlockPos at = body.blockPosition();
                BlockPos site = new BlockPos(at.getX() + around(script, 1), 0, at.getZ() + around(script, 1));
                body.getBrain().setMemory(MemoryModuleType.JOB_SITE, GlobalPos.of(script.nextInt(8) == 0 ? Level.NETHER : Level.OVERWORLD, site));
            }
            case 7 -> {
                if (script.nextBoolean()) {
                    body.getBrain().eraseMemory(MemoryModuleType.LOOK_TARGET);
                } else {
                    body.getBrain().eraseMemory(MemoryModuleType.WALK_TARGET);
                }
            }
            case 8 -> body.getBrain().setMemory(MemoryModuleType.SECONDARY_JOB_SITE, List.of(GlobalPos.of(Level.OVERWORLD, body.blockPosition())));
            case 9 -> body.getBrain().eraseMemory(MemoryModuleType.SECONDARY_JOB_SITE);
            case 10 -> body.profession = script.nextInt(4) == 0 ? 0 : 1;
            case 11 -> level.getGameRules().set(GameRules.MOB_GRIEFING, script.nextInt(5) != 0, null);
            case 12 -> body.restocks = script.nextBoolean();
            default -> {
            }
        }
    }

    static String tracker(Optional<? extends PositionTracker> tracker) {
        return tracker.map(found -> {
            BlockPos pos = found.currentBlockPosition();
            return pos.getX() + "," + pos.getY() + "," + pos.getZ();
        }).orElse("-");
    }

    static String walk(Optional<WalkTarget> walk) {
        return walk.map(found -> tracker(Optional.of(found.getTarget())) + "@" + Float.floatToIntBits(found.getSpeedModifier()) + "/" + found.getCloseEnoughDist()).orElse("-");
    }

    static String inventory(SimpleContainer inventory) {
        StringBuilder line = new StringBuilder();
        for (int slot = 0; slot < inventory.getContainerSize(); slot++) {
            ItemStack stack = inventory.getItem(slot);
            line.append(stack.isEmpty() ? "-" : BuiltInRegistries.ITEM.getKey(stack.getItem()).getPath() + "x" + stack.getCount()).append(',');
        }
        return line.toString();
    }

    static String crops(MobShell.Shell level) {
        StringBuilder line = new StringBuilder();
        for (int x = -SPAN; x <= SPAN; x++) {
            for (int z = -SPAN; z <= SPAN; z++) {
                for (int y = -1; y <= 1; y++) {
                    BlockState state = level.getBlockState(new BlockPos(x, y, z));
                    line.append(state.getBlock() instanceof CropBlock crop ? Integer.toString(crop.getAge(state)) : state.isAir() ? "." : state.is(Blocks.FARMLAND) ? "f" : "#");
                }
            }
        }
        return line.toString();
    }

    static void run(PrintStream out, long seed, int ticks) {
        RandomSource script = RandomSource.create(seed);
        MobShell.Shell level = MobShell.level(true);
        MobShell.set(level, Level.class, "random", RandomSource.create(seed + 2));
        MobShell.set(level, Level.class, "dimension", Level.OVERWORLD);
        level.keepsBlocks = true;
        fill(level);
        List<String> log = new ArrayList<>();
        level.log = log;
        Townie body = Townie.create(level, 7, seed + 10, log, List.of(
            MemoryModuleType.JOB_SITE, MemoryModuleType.LOOK_TARGET, MemoryModuleType.WALK_TARGET, MemoryModuleType.SECONDARY_JOB_SITE, MemoryModuleType.LAST_WORKED_AT_POI
        ));
        body.profession = 1;
        MobShell.set(body, AbstractVillager.class, "inventory", new SimpleContainer(8));
        WorkAtPoi composter = new WorkAtComposter() {
            @Override
            protected void useWorkstation(ServerLevel at, Villager worker) {
                log.add("workstation");
            }
        };
        List<BehaviorControl<? super Townie>> behaviors = List.of(new WorkAtPoi(), composter, new HarvestFarmland(), new UseBonemeal());
        for (int tick = 0; tick < ticks; tick++) {
            change(script, level, body);
            level.time++;
            body.tickCount++;
            StringBuilder running = new StringBuilder();
            for (BehaviorControl<? super Townie> behavior : behaviors) {
                if (behavior.getStatus() == Behavior.Status.STOPPED) {
                    behavior.tryStart(level, body, level.time);
                }
            }
            for (BehaviorControl<? super Townie> behavior : behaviors) {
                if (behavior.getStatus() == Behavior.Status.RUNNING) {
                    behavior.tickOrStop(level, body, level.time);
                }
                running.append(behavior.getStatus() == Behavior.Status.RUNNING ? 'R' : '.');
            }
            out.println(
                seed + " " + tick + " " + running + " " + walk(body.getBrain().getMemory(MemoryModuleType.WALK_TARGET)) + " "
                    + tracker(body.getBrain().getMemory(MemoryModuleType.LOOK_TARGET)) + " " + body.getBrain().getMemory(MemoryModuleType.LAST_WORKED_AT_POI).orElse(-1L)
                    + " " + inventory(body.getInventory()) + " " + crops(level) + " | " + String.join(";", log)
            );
            log.clear();
        }
    }
}
