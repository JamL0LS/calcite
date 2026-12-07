import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.OutputStream;
import java.io.PrintStream;
import java.util.HexFormat;
import net.jpountz.lz4.LZ4BlockOutputStream;
import net.jpountz.lz4.LZ4Compressor;
import net.jpountz.lz4.LZ4Factory;

public class Lz4Parity {
    public static void main(String[] args) throws Exception {
        LZ4Compressor compressor = LZ4Factory.fastestJavaInstance().fastCompressor();
        PrintStream out = new PrintStream(new BufferedOutputStream(System.out, 1 << 16), false);
        out.println("compressor " + compressor.getClass().getSimpleName());
        DataInputStream in = new DataInputStream(new BufferedInputStream(System.in));
        int count = in.readInt();
        for (int i = 0; i < count; i++) {
            byte[] data = new byte[in.readInt()];
            in.readFully(data);
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            try (OutputStream stream = new BufferedOutputStream(new LZ4BlockOutputStream(bytes, 1 << 16, compressor))) {
                stream.write(data);
            }
            out.println("block " + i + " " + HexFormat.of().formatHex(bytes.toByteArray()));
        }
        out.flush();
    }
}
