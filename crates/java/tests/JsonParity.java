import java.nio.charset.StandardCharsets;
import com.google.gson.JsonParser;
import net.minecraft.util.StrictJsonParser;

public class JsonParity {
    public static void main(String[] args) throws Exception {
        boolean lenient = args.length > 0 && args[0].equals("lenient");
        String all = new String(System.in.readAllBytes(), StandardCharsets.UTF_8);
        for (String input : all.split("\0", -1)) {
            String line;
            try {
                line = "ok " + (lenient ? JsonParser.parseString(input) : StrictJsonParser.parse(input));
            } catch (Exception e) {
                StringBuilder builder = new StringBuilder("error");
                for (Throwable cause = e; cause != null; cause = cause.getCause()) {
                    builder.append(" | ").append(cause);
                }
                line = builder.toString();
            }
            System.out.println(line.replace("\n", "\\n"));
        }
    }
}
