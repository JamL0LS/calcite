import java.util.List;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;

public class VisibilityParity extends TickShell {

    static ItemStack stack(Item item) {
        return item == Items.AIR ? ItemStack.EMPTY : new ItemStack(item);
    }

    public static void main(String[] args) throws Exception {
        try {
            run();
        } catch (Throwable error) {
            for (Throwable cause = error; cause != null; cause = cause.getCause()) {
                out.println("failure " + cause);
                for (StackTraceElement element : cause.getStackTrace()) {
                    out.println("failure   at " + element);
                }
            }
            throw error;
        }
    }

    static void run() throws Exception {
        setUp();
        List<Item> heads = List.of(Items.AIR, Items.LEATHER_HELMET, Items.SKELETON_SKULL, Items.ZOMBIE_HEAD, Items.CREEPER_HEAD, Items.PIGLIN_HEAD);
        List<EntityType<?>> viewers = List.of(EntityTypes.SKELETON, EntityTypes.ZOMBIE, EntityTypes.PIGLIN, EntityTypes.PIGLIN_BRUTE, EntityTypes.CREEPER);
        ShellLevel level = level("overworld", "minecraft:plains", 63);
        Mob mob = new net.minecraft.world.entity.monster.zombie.Zombie(EntityTypes.ZOMBIE, level);
        mob.setSilent(true);
        for (int flags = 0; flags < 4; flags++) {
            for (int head = 0; head < heads.size(); head++) {
                for (int armor = 0; armor < 4; armor++) {
                    for (int held = 0; held < 2; held++) {
                        mob.setShiftKeyDown((flags & 1) != 0);
                        mob.setInvisible((flags & 2) != 0);
                        mob.setItemSlot(EquipmentSlot.HEAD, stack(heads.get(head)));
                        mob.setItemSlot(EquipmentSlot.CHEST, (armor & 1) != 0 ? stack(Items.LEATHER_CHESTPLATE) : ItemStack.EMPTY);
                        mob.setItemSlot(EquipmentSlot.FEET, (armor & 2) != 0 ? stack(Items.IRON_BOOTS) : ItemStack.EMPTY);
                        mob.setItemSlot(EquipmentSlot.OFFHAND, held != 0 ? stack(Items.SKELETON_SKULL) : ItemStack.EMPTY);
                        StringBuilder line = new StringBuilder(flags + " " + head + " " + armor + " " + held + " none=" + Double.doubleToRawLongBits(mob.getVisibilityPercent(level, null)));
                        for (EntityType<?> viewerType : viewers) {
                            Entity viewer = (Entity) unsafe.allocateInstance(net.minecraft.world.entity.Marker.class);
                            set(viewer, Entity.class, "type", viewerType);
                            line.append(" ").append(Double.doubleToRawLongBits(mob.getVisibilityPercent(level, viewer)));
                        }
                        out.println(line);
                    }
                }
            }
        }
    }
}
