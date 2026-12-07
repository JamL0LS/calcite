import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import net.minecraft.SharedConstants;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.nbt.TagParser;

public class WritePlayer {
    public static void main(String[] args) throws Exception {
        SharedConstants.tryDetectVersion();
        String snbt = new String(System.in.readAllBytes(), StandardCharsets.UTF_8);
        CompoundTag player = NbtUtils.addCurrentDataVersion(TagParser.parseCompoundFully(snbt));
        NbtIo.writeCompressed(player, Path.of(args[0]));
    }
}
