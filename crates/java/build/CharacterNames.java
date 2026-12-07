import java.io.IOException;
import java.io.PrintWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Locale;

public class CharacterNames {
    static String derived(int codePoint) {
        Character.UnicodeBlock block = Character.UnicodeBlock.of(codePoint);
        String hex = Integer.toHexString(codePoint).toUpperCase(Locale.ROOT);
        return block == null ? hex : block.toString().replace('_', ' ') + " " + hex;
    }

    static String blockName(int codePoint) {
        Character.UnicodeBlock block = Character.UnicodeBlock.of(codePoint);
        return block == null ? "" : block.toString().replace('_', ' ');
    }

    public static void main(String[] args) throws IOException {
        try (PrintWriter out = new PrintWriter(Files.newBufferedWriter(Path.of(args[0]), StandardCharsets.UTF_8))) {
            int rangeStart = -1;
            String rangeBlock = null;
            for (int codePoint = 0; codePoint <= Character.MAX_CODE_POINT + 1; codePoint++) {
                String name = codePoint <= Character.MAX_CODE_POINT ? Character.getName(codePoint) : null;
                boolean isDerived = name != null && name.equals(derived(codePoint));
                String block = isDerived ? blockName(codePoint) : null;
                if (rangeStart >= 0 && (!isDerived || !block.equals(rangeBlock))) {
                    out.printf("range %X %X %s%n", rangeStart, codePoint - 1, rangeBlock);
                    rangeStart = -1;
                }
                if (isDerived && rangeStart < 0) {
                    rangeStart = codePoint;
                    rangeBlock = block;
                }
                if (name != null && !isDerived) {
                    out.printf("name %X %s%n", codePoint, name);
                }
            }
        }
    }
}
