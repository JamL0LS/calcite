import it.unimi.dsi.fastutil.longs.LongIterator;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import net.minecraft.SharedConstants;
import net.minecraft.core.SectionPos;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.level.ChunkHolder;
import net.minecraft.server.level.DistanceManager;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.TicketStorage;

public class SpawnCounterParity {

    static class Probe extends DistanceManager {
        Probe() {
            super(new TicketStorage(), Runnable::run, Runnable::run);
        }

        @Override
        protected boolean isChunkToRemove(long node) {
            return false;
        }

        @Override
        protected ChunkHolder getChunk(long node) {
            return null;
        }

        @Override
        protected ChunkHolder updateChunkScheduling(long node, int level, ChunkHolder chunk, int oldLevel) {
            return null;
        }

        void dump(PrintStream out) {
            StringBuilder line = new StringBuilder("order");
            LongIterator chunks = this.getSpawnCandidateChunks();
            while (chunks.hasNext()) {
                ChunkPos pos = ChunkPos.unpack(chunks.nextLong());
                line.append(' ').append(pos.x()).append(',').append(pos.z());
            }
            out.println(line);
        }
    }

    static SectionPos section(String[] parts) {
        return SectionPos.of(Integer.parseInt(parts[1]), 0, Integer.parseInt(parts[2]));
    }

    public static void main(String[] args) throws Exception {
        PrintStream out = new PrintStream(System.out, false, StandardCharsets.UTF_8);
        System.setOut(new PrintStream(System.err, true));
        try {
            SharedConstants.tryDetectVersion();
            Bootstrap.bootStrap();
            Probe manager = new Probe();
            BufferedReader in = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));
            for (String line = in.readLine(); line != null; line = in.readLine()) {
                String[] parts = line.split(" ");
                switch (parts[0]) {
                    case "add" -> manager.addPlayer(section(parts), null);
                    case "remove" -> manager.removePlayer(section(parts), null);
                    case "run" -> manager.getNaturalSpawnChunkCount();
                    case "dump" -> manager.dump(out);
                    default -> throw new IllegalArgumentException(line);
                }
            }
        } catch (Throwable error) {
            for (Throwable cause = error; cause != null; cause = cause.getCause()) {
                out.println("failure " + cause);
                for (StackTraceElement element : cause.getStackTrace()) {
                    out.println("failure   at " + element);
                }
            }
            out.flush();
            throw error;
        }
        out.flush();
    }
}
