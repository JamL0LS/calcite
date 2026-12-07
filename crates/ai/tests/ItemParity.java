import com.google.common.collect.ImmutableList;
import com.mojang.datafixers.util.Pair;
import java.io.PrintStream;
import java.util.List;
import java.util.Optional;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.server.Bootstrap;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.ActivityData;
import net.minecraft.world.entity.ai.Brain;
import net.minecraft.world.entity.ai.behavior.BehaviorControl;
import net.minecraft.world.entity.ai.behavior.BlockPosTracker;
import net.minecraft.world.entity.ai.behavior.CountDownCooldownTicks;
import net.minecraft.world.entity.ai.behavior.EntityTracker;
import net.minecraft.world.entity.ai.behavior.GoAndGiveItemsToTarget;
import net.minecraft.world.entity.ai.behavior.GoToWantedItem;
import net.minecraft.world.entity.ai.behavior.LookAtTargetSink;
import net.minecraft.world.entity.ai.behavior.MoveToTargetSink;
import net.minecraft.world.entity.ai.behavior.PositionTracker;
import net.minecraft.world.entity.ai.behavior.StayCloseToTarget;
import net.minecraft.world.entity.ai.control.BodyRotationControl;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.entity.ai.memory.WalkTarget;
import net.minecraft.world.entity.ai.sensing.SensorType;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.schedule.Activity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public class ItemParity {
    static boolean wanting;
    static boolean carrying;
    static int give;
    static BlockPos giveBlock = BlockPos.ZERO;
    static Watcher[] players;

    static String bits(float value) {
        return Integer.toString(Float.floatToRawIntBits(value));
    }

    static float angle(RandomSource script) {
        return (script.nextFloat() - 0.5F) * 720.0F;
    }

    static double offset(RandomSource script, double spread) {
        return (script.nextDouble() - 0.5) * spread;
    }

    public static void main(String[] args) throws Exception {
        PrintStream out = System.out;
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        Items.CARROT.builtInRegistryHolder().bindComponents(DataComponentMap.EMPTY);
        int ticks = Integer.parseInt(args[0]);
        for (int index = 1; index < args.length; index++) {
            run(out, Long.parseLong(args[index]), ticks);
        }
    }

    static Optional<PositionTracker> giveTarget(LivingEntity body) {
        return switch (give) {
            case 1 -> Optional.of(new EntityTracker(players[0], true));
            case 2 -> Optional.of(new BlockPosTracker(giveBlock));
            default -> Optional.empty();
        };
    }

    static Brain<HarnessPig> brain(HarnessPig mob) {
        ImmutableList<Pair<Integer, ? extends BehaviorControl<? super HarnessPig>>> core = ImmutableList.of(
            Pair.of(0, new LookAtTargetSink(45, 90)),
            Pair.of(1, new MoveToTargetSink()),
            Pair.of(2, new CountDownCooldownTicks(MemoryModuleType.ITEM_PICKUP_COOLDOWN_TICKS))
        );
        GoAndGiveItemsToTarget<HarnessPig> giving = new GoAndGiveItemsToTarget<>(
            ItemParity::giveTarget,
            2.25F,
            20,
            (level, thrower, target) -> thrower.events.add(
                "throw " + Double.doubleToRawLongBits(target.x) + " " + Double.doubleToRawLongBits(target.y) + " " + Double.doubleToRawLongBits(target.z)
            ),
            MemoryModuleType.ITEM_PICKUP_COOLDOWN_TICKS,
            60,
            body -> carrying
        );
        ImmutableList<Pair<Integer, ? extends BehaviorControl<? super HarnessPig>>> idle = ImmutableList.of(
            Pair.of(0, GoToWantedItem.create(body -> wanting, 1.75F, true, 32)),
            Pair.of(1, GoToWantedItem.create(body -> true, 1.0F, false, 9)),
            Pair.of(2, giving),
            Pair.of(3, StayCloseToTarget.create(ItemParity::giveTarget, body -> !body.getBrain().hasMemoryValue(MemoryModuleType.NEAREST_VISIBLE_WANTED_ITEM), 4, 16, 2.25F))
        );
        Brain.Provider<HarnessPig> provider = Brain.provider(
            List.of(SensorType.NEAREST_LIVING_ENTITIES, SensorType.NEAREST_ITEMS),
            body -> List.of(ActivityData.create(Activity.CORE, core), ActivityData.create(Activity.IDLE, idle))
        );
        return provider.makeBrain(mob, Brain.Packed.EMPTY);
    }

    static String tracker(PositionTracker tracker) {
        if (tracker instanceof EntityTracker entity) {
            return "e" + entity.getEntity().getId();
        }
        BlockPos block = tracker.currentBlockPosition();
        return "b" + block.getX() + "," + block.getY() + "," + block.getZ();
    }

    static <T> Optional<T> memory(Brain<HarnessPig> brain, MemoryModuleType<T> type) {
        return brain.checkMemory(type, MemoryStatus.REGISTERED) ? brain.getMemory(type) : Optional.empty();
    }

    static String memories(Brain<HarnessPig> brain) {
        StringBuilder line = new StringBuilder();
        line.append(" look=").append(memory(brain, MemoryModuleType.LOOK_TARGET).map(ItemParity::tracker).orElse("-"));
        Optional<WalkTarget> walk = memory(brain, MemoryModuleType.WALK_TARGET);
        line.append(" walk=").append(walk.map(target -> tracker(target.getTarget()) + "/" + bits(target.getSpeedModifier()) + "/" + target.getCloseEnoughDist()).orElse("-"));
        line.append(" path=").append(brain.hasMemoryValue(MemoryModuleType.PATH));
        line.append(" cant=").append(memory(brain, MemoryModuleType.CANT_REACH_WALK_TARGET_SINCE).map(String::valueOf).orElse("-"));
        line.append(" pickup=").append(memory(brain, MemoryModuleType.ITEM_PICKUP_COOLDOWN_TICKS).map(String::valueOf).orElse("-"));
        line.append(" wanted=").append(memory(brain, MemoryModuleType.NEAREST_VISIBLE_WANTED_ITEM).map(item -> String.valueOf(item.getId())).orElse("-"));
        return line.toString();
    }

    static void change(RandomSource script, HarnessPig mob, Brain<HarnessPig> brain, ItemEntity[] items) {
        switch (script.nextInt(16)) {
            case 0, 1 -> {
                ItemEntity item = items[script.nextInt(items.length)];
                item.setPos(mob.getX() + offset(script, 40.0), 0.0, mob.getZ() + offset(script, 40.0));
            }
            case 2 -> mob.setCanPickUpLoot(script.nextInt(4) != 0);
            case 3 -> wanting = script.nextInt(3) != 0;
            case 4 -> carrying = script.nextBoolean();
            case 5 -> {
                give = script.nextInt(3);
                giveBlock = new BlockPos(script.nextInt(41) - 20, 0, script.nextInt(41) - 20);
            }
            case 6 -> brain.setMemory(MemoryModuleType.ITEM_PICKUP_COOLDOWN_TICKS, script.nextInt(40));
            case 7 -> {
                Watcher watcher = players[script.nextInt(2)];
                watcher.moveTo(mob.getX() + offset(script, 30.0), 0.0, mob.getZ() + offset(script, 30.0));
            }
            case 8 -> mob.navigation.unreachable = !script.nextBoolean();
            case 9 -> brain.setMemory(MemoryModuleType.WALK_TARGET, new WalkTarget(new BlockPos(script.nextInt(21) - 10, 0, script.nextInt(21) - 10), 0.7F, script.nextInt(3)));
            default -> {
            }
        }
    }

    static void run(PrintStream out, long seed, int ticks) throws ReflectiveOperationException {
        RandomSource script = RandomSource.create(seed);
        MobShell.Shell level = MobShell.level(true);
        MobShell.set(level, net.minecraft.world.level.Level.class, "random", RandomSource.create(seed + 2));
        HarnessPig mob = MobShell.mob(level, seed + 1, 7);
        MobShell.set(mob, Entity.class, "type", EntityTypes.PIG);
        MobShell.set(mob, Entity.class, "passengers", ImmutableList.of());
        mob.navigation.script = script;
        mob.navigation.reportsPath = true;
        mob.ground = true;
        mob.followRange = 35.0;
        mob.setYRot(angle(script));
        mob.yHeadRot = angle(script);
        mob.yBodyRot = angle(script);
        mob.setCanPickUpLoot(true);
        wanting = true;
        carrying = false;
        give = 0;
        giveBlock = BlockPos.ZERO;
        for (int index = 0; index < 6; index++) {
            offset(script, 12.0);
        }
        players = new Watcher[2];
        for (int index = 0; index < players.length; index++) {
            Watcher watcher = Watcher.create(level, 20 + index);
            watcher.moveTo(offset(script, 20.0), 0.0, offset(script, 20.0));
            level.entities.add(watcher);
            players[index] = watcher;
        }
        ItemEntity[] items = new ItemEntity[4];
        for (int index = 0; index < items.length; index++) {
            ItemEntity item = new ItemEntity(level, offset(script, 30.0), 0.0, offset(script, 30.0), new ItemStack(Items.CARROT));
            item.setId(30 + index);
            level.entities.add(item);
            items[index] = item;
        }
        Brain<HarnessPig> brain = brain(mob);
        MobShell.set(mob, LivingEntity.class, "brain", brain);
        mob.brainy = true;
        BodyRotationControl body = new BodyRotationControl(mob);
        double x = 0.5;
        double z = 0.5;
        for (int tick = 0; tick < ticks; tick++) {
            level.time = tick;
            change(script, mob, brain, items);
            mob.tickCount++;
            mob.xo = x;
            mob.yo = 0.0;
            mob.zo = z;
            mob.think();
            if (mob.zza != 0.0F) {
                x += offset(script, 0.3);
                z += offset(script, 0.3);
                mob.moveTo(x, 0.0, z);
            }
            body.clientTick();
            out.println(
                seed + " " + tick + " " + bits(mob.getYRot()) + " " + bits(mob.getXRot()) + " " + bits(mob.yHeadRot) + " " + bits(mob.yBodyRot) + " "
                    + bits(mob.getSpeed()) + " " + bits(mob.zza) + " " + mob.jumpingNow() + memories(brain) + " | " + String.join(";", mob.events)
            );
            mob.events.clear();
        }
    }
}
