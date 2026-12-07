import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.inventory.SlotRange;

public class SlotRanges {
    public static void main(String[] args) throws Exception {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        JsonArray ranges = new JsonArray();
        net.minecraft.world.inventory.SlotRanges.allNames().forEach(name -> {
            SlotRange range = net.minecraft.world.inventory.SlotRanges.nameToIds(name);
            JsonObject entry = new JsonObject();
            entry.addProperty("name", name);
            JsonArray slots = new JsonArray();
            for (int index = 0; index < range.slots().size(); index++) {
                slots.add(range.slots().getInt(index));
            }
            entry.add("slots", slots);
            ranges.add(entry);
        });
        Files.writeString(Path.of(args[0]), ranges.toString());
    }
}
