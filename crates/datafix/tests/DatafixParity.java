import java.io.BufferedOutputStream;
import java.io.BufferedReader;
import java.io.DataInputStream;
import java.io.InputStreamReader;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeSet;
import com.google.gson.JsonElement;
import com.google.gson.JsonParser;
import com.mojang.datafixers.DataFixer;
import com.mojang.serialization.Dynamic;
import com.mojang.serialization.JsonOps;
import net.minecraft.SharedConstants;
import net.minecraft.nbt.ByteArrayTag;
import net.minecraft.nbt.ByteTag;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.DoubleTag;
import net.minecraft.nbt.FloatTag;
import net.minecraft.nbt.IntArrayTag;
import net.minecraft.nbt.IntTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.nbt.LongTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.ShortTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.Bootstrap;
import net.minecraft.util.datafix.DataFixTypes;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.chunk.storage.RegionFile;
import net.minecraft.world.level.chunk.storage.RegionFileVersion;
import net.minecraft.world.level.chunk.storage.RegionStorageInfo;

public class DatafixParity {
    static PrintStream out;
    static DataFixer fixer;
    static int current;

    public static void main(String[] args) throws Exception {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        fixer = DataFixers.getDataFixer();
        current = SharedConstants.getCurrentVersion().dataVersion().version();
        out = new PrintStream(new BufferedOutputStream(System.out, 1 << 20), false, StandardCharsets.UTF_8);
        BufferedReader in = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));
        String line;
        while ((line = in.readLine()) != null) {
            if (!line.isEmpty()) {
                run(line.split("\t"));
            }
        }
        out.flush();
    }

    static void run(String[] job) throws Exception {
        String kind = job[0];
        Path path = Path.of(job[2]);
        switch (kind) {
            case "level" -> {
                CompoundTag data = NbtIo.readCompressed(path, NbtAccounter.unlimitedHeap()).getCompoundOrEmpty("Data");
                document(job[1], DataFixTypes.LEVEL.update(fixer, data, NbtUtils.getDataVersion(data), current));
            }
            case "player" -> {
                CompoundTag tag = NbtIo.readCompressed(path, NbtAccounter.unlimitedHeap());
                document(job[1], DataFixTypes.PLAYER.update(fixer, tag, NbtUtils.getDataVersion(tag), current));
            }
            case "saved" -> {
                CompoundTag tag = NbtIo.readCompressed(path, NbtAccounter.unlimitedHeap());
                DataFixTypes type = DataFixTypes.valueOf(job[3]);
                document(job[1], type.update(fixer, tag, NbtUtils.getDataVersion(tag, 1343), current));
            }
            case "json" -> {
                JsonElement json = JsonParser.parseString(Files.readString(path));
                DataFixTypes type = DataFixTypes.valueOf(job[3]);
                Dynamic<JsonElement> data = new Dynamic<>(JsonOps.INSTANCE, json);
                int version = NbtUtils.getDataVersion(data, 1343);
                if (type == DataFixTypes.ADVANCEMENTS) {
                    data = data.remove("DataVersion");
                }
                Dynamic<JsonElement> fixed = type.updateToCurrentVersion(fixer, data, version);
                out.println("# " + job[1]);
                out.println(fixed.getValue().toString());
            }
            case "chunks" -> region(job[1], path, DataFixTypes.CHUNK, -1, job.length > 3 ? job[3] : null, job.length > 4 ? job[4] : null);
            case "entities" -> region(job[1], path, DataFixTypes.ENTITY_CHUNK, -1, null, null);
            case "poi" -> region(job[1], path, DataFixTypes.POI_CHUNK, 1945, null, null);
            default -> throw new IllegalArgumentException("unknown job " + kind);
        }
    }

    static void region(String label, Path path, DataFixTypes type, int defaultVersion, String dimension, String generator) throws Exception {
        RegionStorageInfo info = new RegionStorageInfo("parity", Level.OVERWORLD, "chunk");
        try (RegionFile region = new RegionFile(info, path, path.getParent(), RegionFileVersion.VERSION_DEFLATE, false)) {
            for (int z = 0; z < 32; z++) {
                for (int x = 0; x < 32; x++) {
                    ChunkPos pos = new ChunkPos(x, z);
                    if (!region.hasChunk(pos)) {
                        continue;
                    }
                    CompoundTag tag;
                    try (DataInputStream stream = region.getChunkDataInputStream(pos)) {
                        if (stream == null) {
                            continue;
                        }
                        tag = NbtIo.read(stream, NbtAccounter.unlimitedHeap());
                    }
                    int version = NbtUtils.getDataVersion(tag, defaultVersion);
                    if (version >= current) {
                        continue;
                    }
                    if (dimension != null) {
                        CompoundTag context = new CompoundTag();
                        context.putString("dimension", dimension);
                        if (generator != null) {
                            context.putString("generator", generator);
                        }
                        tag.put("__context", context);
                    }
                    CompoundTag fixed = type.update(fixer, tag, version, current);
                    fixed.remove("__context");
                    NbtUtils.addDataVersion(fixed, current);
                    document(label + " " + x + "," + z, fixed);
                }
            }
        }
    }

    static void document(String label, CompoundTag tag) {
        out.println("# " + label);
        print("", tag);
    }

    static void print(String path, Tag tag) {
        switch (tag) {
            case CompoundTag compound -> {
                if (compound.isEmpty()) {
                    out.println(path + "={}");
                }
                for (String key : new TreeSet<>(compound.keySet())) {
                    print(path + "/" + key, compound.get(key));
                }
            }
            case ListTag list -> {
                if (list.isEmpty()) {
                    out.println(path + "=[]");
                }
                for (int i = 0; i < list.size(); i++) {
                    print(path + "[" + i + "]", list.get(i));
                }
            }
            default -> out.println(path + "=" + leaf(tag));
        }
    }

    static String leaf(Tag tag) {
        return switch (tag) {
            case ByteTag b -> b.value() + "b";
            case ShortTag s -> s.value() + "s";
            case IntTag i -> i.value() + "i";
            case LongTag l -> l.value() + "L";
            case FloatTag f -> "f" + Integer.toHexString(Float.floatToIntBits(f.value()));
            case DoubleTag d -> "d" + Long.toHexString(Double.doubleToLongBits(d.value()));
            case StringTag s -> quote(s.value());
            case ByteArrayTag a -> {
                List<String> values = new ArrayList<>();
                for (byte b : a.getAsByteArray()) {
                    values.add(Byte.toString(b));
                }
                yield "B[" + String.join(",", values) + "]";
            }
            case IntArrayTag a -> {
                List<String> values = new ArrayList<>();
                for (int i : a.getAsIntArray()) {
                    values.add(Integer.toString(i));
                }
                yield "I[" + String.join(",", values) + "]";
            }
            case LongArrayTag a -> {
                List<String> values = new ArrayList<>();
                for (long l : a.getAsLongArray()) {
                    values.add(Long.toString(l));
                }
                yield "L[" + String.join(",", values) + "]";
            }
            default -> throw new IllegalStateException("unexpected tag " + tag);
        };
    }

    static String quote(String text) {
        StringBuilder builder = new StringBuilder("\"");
        for (char c : text.toCharArray()) {
            switch (c) {
                case '\\' -> builder.append("\\\\");
                case '"' -> builder.append("\\\"");
                case '\n' -> builder.append("\\n");
                case '\r' -> builder.append("\\r");
                case '\t' -> builder.append("\\t");
                default -> {
                    if (c < 0x20) {
                        builder.append(String.format("\\u%04x", (int) c));
                    } else {
                        builder.append(c);
                    }
                }
            }
        }
        return builder.append('"').toString();
    }
}
