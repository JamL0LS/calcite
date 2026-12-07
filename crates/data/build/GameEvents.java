import java.io.BufferedWriter;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import net.minecraft.SharedConstants;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.level.gameevent.vibrations.VibrationSystem;

public class GameEvents {
    public static void main(String[] args) throws IOException {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        StringBuilder events = new StringBuilder();
        for (int id = 0; id < BuiltInRegistries.GAME_EVENT.size(); id++) {
            Holder<GameEvent> event = BuiltInRegistries.GAME_EVENT.get(id).orElseThrow();
            if (id > 0) {
                events.append(',');
            }
            events.append('[').append(event.value().notificationRadius()).append(',').append(VibrationSystem.getGameEventFrequency(event)).append(']');
        }
        StringBuilder resonances = new StringBuilder();
        for (int frequency = 1; frequency <= 15; frequency++) {
            if (frequency > 1) {
                resonances.append(',');
            }
            resonances.append(BuiltInRegistries.GAME_EVENT.getId(BuiltInRegistries.GAME_EVENT.getValue(VibrationSystem.getResonanceEventByFrequency(frequency))));
        }
        try (BufferedWriter out = Files.newBufferedWriter(Path.of(args[0]), StandardCharsets.UTF_8)) {
            out.write("{\"events\":[" + events + "],\"resonances\":[" + resonances + "]}");
        }
    }
}
