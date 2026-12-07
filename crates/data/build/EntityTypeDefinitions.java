import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import net.minecraft.world.entity.EntityAttachment;
import net.minecraft.world.entity.EntityAttachments;
import net.minecraft.world.phys.Vec3;
import java.lang.reflect.Field;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.SharedConstants;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;

public class EntityTypeDefinitions {
    static String bits(float value) {
        return Integer.toString(Float.floatToRawIntBits(value));
    }

    static JsonArray points(EntityAttachments attachments, EntityAttachment attachment) {
        JsonArray points = new JsonArray();
        for (int index = 0; ; index++) {
            Vec3 point = attachments.getNullable(attachment, index, 0.0F);
            if (point == null) {
                return points;
            }
            JsonArray coordinates = new JsonArray();
            coordinates.add(Long.toString(Double.doubleToRawLongBits(point.x)));
            coordinates.add(Long.toString(Double.doubleToRawLongBits(point.y)));
            coordinates.add(Long.toString(Double.doubleToRawLongBits(point.z)));
            points.add(coordinates);
        }
    }

    static Class<?> entityClass(EntityType<?> type) throws ReflectiveOperationException {
        Field factoryField = EntityType.class.getDeclaredField("factory");
        factoryField.setAccessible(true);
        EntityType.EntityFactory<?> factory = (EntityType.EntityFactory<?>) factoryField.get(type);
        try {
            return factory.create((EntityType) type, null).getClass();
        } catch (RuntimeException error) {
            String constructed = null;
            for (StackTraceElement frame : error.getStackTrace()) {
                if (frame.getMethodName().equals("<init>") && frame.getClassName().startsWith("net.minecraft.")) {
                    constructed = frame.getClassName();
                }
            }
            if (constructed == null) {
                throw error;
            }
            return Class.forName(constructed);
        }
    }

    static String rest(Class<?> base) throws Exception {
        if (!Monster.class.isAssignableFrom(base)) {
            return "ignores";
        }
        Class<?> owner = base.getMethod("isPreventingPlayerRest", ServerLevel.class, Player.class).getDeclaringClass();
        return owner == Monster.class ? "blocks" : owner.getSimpleName();
    }

    public static void main(String[] args) throws Exception {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        JsonArray types = new JsonArray();
        for (int id = 0; id < BuiltInRegistries.ENTITY_TYPE.size(); id++) {
            EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.byId(id);
            EntityDimensions dimensions = type.getDimensions();
            JsonObject entry = new JsonObject();
            entry.addProperty("id", BuiltInRegistries.ENTITY_TYPE.getKey(type).toString());
            entry.addProperty("description", type.getDescriptionId());
            entry.addProperty("tracking_range", type.clientTrackingRange());
            entry.addProperty("update_interval", type.updateInterval());
            entry.addProperty("track_deltas", type.trackDeltas());
            entry.addProperty("summon", type.canSummon());
            entry.addProperty("serialize", type.canSerialize());
            entry.addProperty("fire_immune", type.fireImmune());
            entry.addProperty("peaceful", type.isAllowedInPeaceful());
            entry.addProperty("op_nbt", type.onlyOpCanSetNbt());
            entry.addProperty("width", bits(dimensions.width()));
            entry.addProperty("height", bits(dimensions.height()));
            entry.addProperty("eye_height", bits(dimensions.eyeHeight()));
            entry.addProperty("fixed", dimensions.fixed());
            entry.add("passengers", points(dimensions.attachments(), EntityAttachment.PASSENGER));
            entry.add("vehicle", points(dimensions.attachments(), EntityAttachment.VEHICLE));
            entry.addProperty("category", type.getCategory().getName());
            entry.addProperty("despawn_distance", type.getCategory().getDespawnDistance());
            entry.addProperty("no_despawn_distance", type.getCategory().getNoDespawnDistance());
            Class<?> base = type == EntityTypes.PLAYER ? ServerPlayer.class : entityClass(type);
            entry.addProperty("rest", rest(base));
            entry.addProperty("mob", Mob.class.isAssignableFrom(base));
            type.getDefaultLootTable().ifPresent(table -> entry.addProperty("loot_table", table.identifier().toString()));
            types.add(entry);
        }
        Files.writeString(Path.of(args[0]), types.toString());
    }
}
