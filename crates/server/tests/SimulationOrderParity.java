import it.unimi.dsi.fastutil.longs.Long2ByteMap;
import it.unimi.dsi.fastutil.longs.Long2ByteMaps;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.level.SimulationChunkTracker;
import net.minecraft.server.level.Ticket;
import net.minecraft.server.level.TicketType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.TicketStorage;

public class SimulationOrderParity {

    static class Probe extends SimulationChunkTracker {
        Probe(TicketStorage storage) {
            super(storage);
        }

        void dump(PrintStream out) {
            StringBuilder line = new StringBuilder("order");
            for (Long2ByteMap.Entry entry : Long2ByteMaps.fastIterable(this.chunks)) {
                ChunkPos pos = ChunkPos.unpack(entry.getLongKey());
                line.append(' ').append(pos.x()).append(',').append(pos.z()).append(':').append(entry.getByteValue());
            }
            out.println(line);
        }
    }

    static TicketType type(String name) {
        return switch (name) {
            case "player_simulation" -> TicketType.PLAYER_SIMULATION;
            case "forced" -> TicketType.FORCED;
            case "portal" -> TicketType.PORTAL;
            default -> throw new IllegalArgumentException(name);
        };
    }

    public static void main(String[] args) throws Exception {
        PrintStream out = new PrintStream(System.out, false, StandardCharsets.UTF_8);
        System.setOut(new PrintStream(System.err, true));
        try {
            SharedConstants.tryDetectVersion();
            Bootstrap.bootStrap();
            TicketStorage storage = new TicketStorage();
            Probe tracker = new Probe(storage);
            BufferedReader in = new BufferedReader(new InputStreamReader(System.in, StandardCharsets.UTF_8));
            for (String line = in.readLine(); line != null; line = in.readLine()) {
                String[] parts = line.split(" ");
                switch (parts[0]) {
                    case "add" -> storage.addTicket(new Ticket(type(parts[1]), Integer.parseInt(parts[2])), new ChunkPos(Integer.parseInt(parts[3]), Integer.parseInt(parts[4])));
                    case "remove" -> storage.removeTicket(new Ticket(type(parts[1]), Integer.parseInt(parts[2])), new ChunkPos(Integer.parseInt(parts[3]), Integer.parseInt(parts[4])));
                    case "run" -> tracker.runAllUpdates();
                    case "dump" -> tracker.dump(out);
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
