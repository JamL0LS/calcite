import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.stream.Stream;
import net.minecraft.SharedConstants;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;

public class NbtParity {
    public static void main(String[] args) throws Exception {
        SharedConstants.tryDetectVersion();
        PrintStream out = new PrintStream(new BufferedOutputStream(System.out, 1 << 16), false);
        if (args[0].equals("cases")) {
            DataInputStream in = new DataInputStream(new BufferedInputStream(System.in));
            int count = in.readInt();
            for (int i = 0; i < count; i++) {
                long quota = in.readLong();
                byte[] data = new byte[in.readInt()];
                in.readFully(data);
                NbtAccounter accounter = NbtAccounter.create(quota);
                try {
                    CompoundTag tag = NbtIo.read(new DataInputStream(new ByteArrayInputStream(data)), accounter);
                    out.println("case " + i + " accepted usage=" + accounter.getUsage() + " " + hex(tag));
                } catch (Throwable error) {
                    out.println("case " + i + " rejected");
                }
            }
        } else {
            Path root = Path.of(args[1]);
            List<Path> files;
            try (Stream<Path> walk = Files.walk(root)) {
                files = walk.filter(path -> path.toString().endsWith(".nbt")).sorted(Comparator.comparing(path -> relative(root, path))).toList();
            }
            for (Path file : files) {
                NbtAccounter accounter = NbtAccounter.unlimitedHeap();
                CompoundTag tag = NbtIo.readCompressed(file, accounter);
                out.println("file " + relative(root, file) + " usage=" + accounter.getUsage() + " " + hex(tag));
            }
        }
        out.flush();
    }

    static String relative(Path root, Path file) {
        return root.relativize(file).toString().replace('\\', '/');
    }

    static String hex(CompoundTag tag) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        NbtIo.write(tag, new DataOutputStream(bytes));
        return HexFormat.of().formatHex(bytes.toByteArray());
    }
}
