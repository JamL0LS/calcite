import java.io.BufferedWriter;
import java.io.IOException;
import java.lang.reflect.Field;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import com.google.gson.Gson;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.network.protocol.game.DebugEntityNameGenerator;

public class DebugNames {
    public static void main(String[] args) throws IOException, ReflectiveOperationException {
        Map<String, String[]> parts = new LinkedHashMap<>();
        parts.put("first", part("NAMES_FIRST_PART"));
        parts.put("second", part("NAMES_SECOND_PART"));
        try (BufferedWriter out = Files.newBufferedWriter(Path.of(args[0]), StandardCharsets.UTF_8)) {
            out.write(new Gson().toJson(parts));
        }
    }

    private static String[] part(String field) throws ReflectiveOperationException {
        Field names = DebugEntityNameGenerator.class.getDeclaredField(field);
        names.setAccessible(true);
        return (String[]) names.get(null);
    }
}
