import java.io.BufferedInputStream;
import java.io.BufferedOutputStream;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.file.Path;
import java.util.HexFormat;
import net.minecraft.SharedConstants;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.storage.RegionFile;
import net.minecraft.world.level.chunk.storage.RegionFileVersion;
import net.minecraft.world.level.chunk.storage.RegionStorageInfo;

public class RegionParity {
    public static void main(String[] args) throws Exception {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        Path path = Path.of(args[1]);
        RegionStorageInfo info = new RegionStorageInfo("parity", Level.OVERWORLD, "chunk");
        if (args[0].equals("write")) {
            RegionFileVersion version = RegionFileVersion.fromId(Integer.parseInt(args[2]));
            DataInputStream in = new DataInputStream(new BufferedInputStream(System.in));
            try (RegionFile region = new RegionFile(info, path, path.getParent(), version, false)) {
                int count = in.readInt();
                for (int i = 0; i < count; i++) {
                    byte kind = in.readByte();
                    ChunkPos pos = new ChunkPos(in.readInt(), in.readInt());
                    if (kind == 1) {
                        byte[] data = new byte[in.readInt()];
                        in.readFully(data);
                        CompoundTag tag = NbtIo.read(new DataInputStream(new ByteArrayInputStream(data)));
                        try (DataOutputStream out = region.getChunkDataOutputStream(pos)) {
                            NbtIo.write(tag, out);
                        }
                    } else {
                        region.clear(pos);
                    }
                }
            }
        } else {
            PrintStream out = new PrintStream(new BufferedOutputStream(System.out, 1 << 16), false);
            try (RegionFile region = new RegionFile(info, path, path.getParent(), RegionFileVersion.VERSION_DEFLATE, false)) {
                for (int z = 0; z < 32; z++) {
                    for (int x = 0; x < 32; x++) {
                        try (DataInputStream data = region.getChunkDataInputStream(new ChunkPos(x, z))) {
                            out.println("chunk " + x + " " + z + " " + (data == null ? "absent" : hex(NbtIo.read(data))));
                        }
                    }
                }
            }
            out.flush();
        }
    }

    static String hex(CompoundTag tag) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        NbtIo.write(tag, new DataOutputStream(bytes));
        return HexFormat.of().formatHex(bytes.toByteArray());
    }
}
