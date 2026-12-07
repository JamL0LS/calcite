import it.unimi.dsi.fastutil.longs.LongIterator;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.io.BufferedOutputStream;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import net.minecraft.SharedConstants;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.DataLayer;
import net.minecraft.world.level.chunk.ProtoChunk;
import net.minecraft.world.level.chunk.status.ChunkStatus;

public class LightParity {
    static PrintStream out;

    static long fnv(long hash, long value) {
        return (hash ^ (value & 0xFFL)) * 0x100000001b3L;
    }

    static String describe(DataLayer layer) {
        if (layer == null) {
            return "null";
        }
        if (layer.isDefinitelyHomogenous()) {
            for (int value = 0; value < 16; value++) {
                if (layer.isDefinitelyFilledWith(value)) {
                    return "fill" + value;
                }
            }
            throw new IllegalStateException("a homogenous layer holds a nibble");
        }
        long hash = 0xcbf29ce484222325L;
        for (byte b : layer.getData()) {
            hash = fnv(hash, b);
        }
        return "data" + hash;
    }

    static String sections(Set<Long> updates) {
        List<long[]> sorted = new ArrayList<>();
        for (long section : updates) {
            sorted.add(new long[] {SectionPos.x(section), SectionPos.y(section), SectionPos.z(section)});
        }
        sorted.sort((a, b) -> a[0] != b[0] ? Long.compare(a[0], b[0]) : a[1] != b[1] ? Long.compare(a[1], b[1]) : Long.compare(a[2], b[2]));
        StringBuilder line = new StringBuilder();
        for (long[] section : sorted) {
            if (line.length() > 0) {
                line.append(';');
            }
            line.append(section[0]).append(',').append(section[1]).append(',').append(section[2]);
        }
        updates.clear();
        return line.toString();
    }

    static String column(LightWorld world, LightLayer layer, int x, int z) {
        StringBuilder line = new StringBuilder();
        int previous = -1;
        int run = 0;
        for (int y = world.minY - 17; y <= world.minY + world.height + 16; y++) {
            int value = world.engine.getLayerListener(layer).getLightValue(new BlockPos(x, y, z));
            if (value == previous) {
                run++;
                continue;
            }
            if (previous >= 0) {
                line.append(Integer.toHexString(previous)).append('*').append(run).append(' ');
            }
            previous = value;
            run = 1;
        }
        return line.append(Integer.toHexString(previous)).append('*').append(run).toString();
    }

    static void dump(LightWorld world, String label) {
        for (long pos : world.all.keySet()) {
            int x = ChunkPos.getX(pos);
            int z = ChunkPos.getZ(pos);
            for (int y = world.engine.getMinLightSection(); y < world.engine.getMaxLightSection(); y++) {
                SectionPos section = SectionPos.of(x, y, z);
                String block = describe(world.engine.getLayerListener(LightLayer.BLOCK).getDataLayerData(section));
                String sky = describe(world.engine.getLayerListener(LightLayer.SKY).getDataLayerData(section));
                out.println(label + " chunk " + x + "," + z + " section " + y + " block=" + block + " sky=" + sky);
            }
            int columnX = x * 16 + 5;
            int columnZ = z * 16 + 9;
            out.println(label + " chunk " + x + "," + z + " column block=" + column(world, LightLayer.BLOCK, columnX, columnZ));
            out.println(label + " chunk " + x + "," + z + " column sky=" + column(world, LightLayer.SKY, columnX, columnZ));
        }
    }

    static void run(LightWorld world, String label) {
        int block = world.engine.getLayerListener(LightLayer.BLOCK).runLightUpdates();
        int sky = world.engine.getLayerListener(LightLayer.SKY).runLightUpdates();
        out.println(label + " run=" + block + "," + sky);
        out.println(label + " updates block=" + sections(world.blockUpdates));
        out.println(label + " updates sky=" + sections(world.skyUpdates));
        dump(world, label);
    }

    interface ChunkAction {
        void apply(int x, int z) throws Exception;
    }

    static void eachChunk(String[] words, int from, ChunkAction action) throws Exception {
        int x0 = Integer.parseInt(words[from]);
        int z0 = Integer.parseInt(words[from + 1]);
        int x1 = Integer.parseInt(words[from + 2]);
        int z1 = Integer.parseInt(words[from + 3]);
        for (int z = z0; z <= z1; z++) {
            for (int x = x0; x <= x1; x++) {
                action.apply(x, z);
            }
        }
    }

    static BlockState state(String text) throws Exception {
        return BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK, text, false).blockState();
    }

    static void initializeSources(LightWorld world, int x, int z) {
        ProtoChunk chunk = world.chunk(x, z);
        chunk.initializeLightSources();
        chunk.setLightEngine(world.engine);
        chunk.setPersistedStatus(ChunkStatus.INITIALIZE_LIGHT);
    }

    static void enable(LightWorld world, int x, int z, boolean lighted) {
        world.engine.setLightEnabled(new ChunkPos(x, z), lighted);
        world.engine.retainData(new ChunkPos(x, z), false);
    }

    static void script(BufferedReader input) throws Exception {
        LightWorld world = null;
        String name = "";
        int step = 0;
        String line;
        while ((line = input.readLine()) != null) {
            int comment = line.indexOf('#');
            String text = (comment >= 0 ? line.substring(0, comment) : line).trim();
            if (text.isEmpty()) {
                continue;
            }
            String[] words = text.split("\\s+");
            LightWorld current = world;
            switch (words[0]) {
                case "dimension" -> {
                    name = words[1];
                    step = 0;
                    world = new LightWorld(Integer.parseInt(words[2]), Integer.parseInt(words[3]), words[4].equals("sky"));
                }
                case "chunks" -> eachChunk(words, 1, (x, z) -> {
                    if (!current.all.containsKey(ChunkPos.pack(x, z))) {
                        current.put(x, z, LightTerrain.empty(new ChunkPos(x, z), current.heights));
                    }
                });
                case "generate" -> {
                    long seed = Long.parseLong(words[1]);
                    eachChunk(words, 2, (x, z) -> current.put(x, z, LightTerrain.generate(seed, x, z)));
                }
                case "fill" -> {
                    BlockState state = state(words[7]);
                    int[] box = new int[6];
                    for (int i = 0; i < 6; i++) {
                        box[i] = Integer.parseInt(words[i + 1]);
                    }
                    for (int y = box[1]; y <= box[4]; y++) {
                        for (int z = box[2]; z <= box[5]; z++) {
                            for (int x = box[0]; x <= box[3]; x++) {
                                world.set(x, y, z, state);
                            }
                        }
                    }
                }
                case "set" -> world.set(Integer.parseInt(words[1]), Integer.parseInt(words[2]), Integer.parseInt(words[3]), state(words[4]));
                case "sources" -> eachChunk(words, 1, (x, z) -> initializeSources(current, x, z));
                case "sections" -> eachChunk(words, 1, (x, z) -> current.initializeSections(current.chunk(x, z)));
                case "enable" -> {
                    boolean lighted = words[5].equals("true");
                    eachChunk(words, 1, (x, z) -> enable(current, x, z, lighted));
                }
                case "propagate" -> eachChunk(words, 1, (x, z) -> current.engine.propagateLightSources(new ChunkPos(x, z)));
                case "light" -> {
                    eachChunk(words, 1, (x, z) -> initializeSources(current, x, z));
                    eachChunk(words, 1, (x, z) -> current.initializeSections(current.chunk(x, z)));
                    run(world, name + " " + step++);
                    eachChunk(words, 1, (x, z) -> enable(current, x, z, false));
                    eachChunk(words, 1, (x, z) -> current.engine.propagateLightSources(new ChunkPos(x, z)));
                    run(world, name + " " + step++);
                }
                case "run" -> run(world, name + " " + step++);
                case "unload" -> world.unload(Integer.parseInt(words[1]), Integer.parseInt(words[2]));
                case "load" -> world.load(Integer.parseInt(words[1]), Integer.parseInt(words[2]));
                default -> throw new IllegalArgumentException("unknown light script command " + words[0]);
            }
        }
    }

    static void nodeSetOrder() {
        LongOpenHashSet set = new LongOpenHashSet(512, 0.5F);
        for (int i = 0; i < 2000; i++) {
            set.add(i == 700 ? 0L : BlockPos.asLong(i * 37 % 101 - 50, i * 13 % 300 - 64, i * 53 % 211 - 105));
        }
        printSet("set grown", set);
        set.clear();
        set.trim(512);
        for (int i = 0; i < 300; i++) {
            set.add(BlockPos.asLong(i * 7 % 33 - 16, i % 17, i * 11 % 29 - 14));
        }
        printSet("set trimmed", set);
    }

    static void printSet(String label, LongOpenHashSet set) {
        StringBuilder line = new StringBuilder();
        int count = 0;
        LongIterator iterator = set.iterator();
        while (iterator.hasNext()) {
            line.append(count % 40 == 0 ? "" : ",").append(iterator.nextLong());
            if (++count % 40 == 0) {
                out.println(label + " " + count + "=" + line);
                line.setLength(0);
            }
        }
        out.println(label + " " + count + "=" + line);
    }

    public static void main(String[] args) throws Exception {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        out = new PrintStream(new BufferedOutputStream(System.out, 1 << 16), false);
        LightTerrain.setUp();
        nodeSetOrder();
        script(new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8)));
        out.flush();
    }
}
