import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.arguments.ArgumentType;
import com.mojang.brigadier.tree.ArgumentCommandNode;
import com.mojang.brigadier.tree.CommandNode;
import com.mojang.brigadier.tree.LiteralCommandNode;
import com.mojang.brigadier.tree.RootCommandNode;
import io.netty.buffer.Unpooled;
import java.lang.reflect.Field;
import java.lang.reflect.Method;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.TreeSet;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.SharedConstants;
import net.minecraft.commands.CommandBuildContext;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.coordinates.Vec3Argument;
import net.minecraft.commands.synchronization.ArgumentUtils;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.data.registries.VanillaRegistries;
import net.minecraft.resources.Identifier;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.protocol.game.ClientboundCommandsPacket;
import net.minecraft.server.Bootstrap;
import net.minecraft.server.permissions.LevelBasedPermissionSet;
import net.minecraft.server.permissions.PermissionLevel;
import net.minecraft.world.flag.FeatureFlagSet;
import net.minecraft.world.flag.FeatureFlags;
import net.minecraft.world.level.gamerules.GameRule;

public class CommandTrees {
    @SuppressWarnings("unchecked")
    static void sortGameRules(RootCommandNode<CommandSourceStack> root) throws ReflectiveOperationException {
        CommandNode<CommandSourceStack> gameRule = root.getChild("gamerule");
        if (gameRule == null) {
            return;
        }
        Field field = CommandNode.class.getDeclaredField("children");
        field.setAccessible(true);
        Map<String, CommandNode<CommandSourceStack>> children = (Map<String, CommandNode<CommandSourceStack>>) field.get(gameRule);
        Map<String, CommandNode<CommandSourceStack>> sorted = new LinkedHashMap<>();
        for (GameRule<?> rule : BuiltInRegistries.GAME_RULE) {
            for (String name : new String[] {rule.id(), rule.getIdentifier().toString()}) {
                CommandNode<CommandSourceStack> child = children.get(name);
                if (child != null) {
                    sorted.put(name, child);
                }
            }
        }
        if (sorted.size() != children.size()) {
            throw new IllegalStateException("gamerule has children that are not game rules");
        }
        children.clear();
        children.putAll(sorted);
    }

    static JsonObject describe(
        CommandDispatcher<CommandSourceStack> dispatcher, CommandNode<CommandSourceStack> node, CommandSourceStack[] sources, Method argumentToJson
    ) throws ReflectiveOperationException {
        JsonObject result = new JsonObject();
        result.addProperty("name", node.getName());
        if (node instanceof LiteralCommandNode<CommandSourceStack>) {
            result.addProperty("type", "literal");
        } else if (node instanceof ArgumentCommandNode<CommandSourceStack, ?> argument) {
            argumentToJson.invoke(null, result, argument.getType());
            if (argument.getType() instanceof Vec3Argument vec3) {
                Field center = Vec3Argument.class.getDeclaredField("centerCorrect");
                center.setAccessible(true);
                JsonObject properties = result.has("properties") ? result.getAsJsonObject("properties") : new JsonObject();
                properties.addProperty("center", center.getBoolean(vec3));
                result.add("properties", properties);
            }
            result.addProperty("suggests", argument.getCustomSuggestions() != null);
        } else {
            result.addProperty("type", "root");
        }
        int level = sources.length;
        for (int i = sources.length - 1; i >= 0; i--) {
            if (node.canUse(sources[i])) {
                level = i;
            }
        }
        result.addProperty("level", level);
        result.addProperty("executable", node.getCommand() != null);
        result.addProperty("fork", node.isFork());
        result.addProperty("modifier", node.getRedirectModifier() != null);
        if (node.getRedirect() != null) {
            JsonArray path = new JsonArray();
            for (String piece : dispatcher.getPath(node.getRedirect())) {
                path.add(piece);
            }
            result.add("redirect", path);
        }
        JsonArray children = new JsonArray();
        for (CommandNode<CommandSourceStack> child : node.getChildren()) {
            children.add(describe(dispatcher, child, sources, argumentToJson));
        }
        result.add("children", children);
        return result;
    }

    static List<Identifier> ruleFeatures() {
        TreeSet<Identifier> names = new TreeSet<>();
        for (GameRule<?> rule : BuiltInRegistries.GAME_RULE) {
            names.addAll(FeatureFlags.REGISTRY.toNames(rule.requiredFeatures()));
        }
        names.removeAll(FeatureFlags.REGISTRY.toNames(FeatureFlags.DEFAULT_FLAGS));
        return new ArrayList<>(names);
    }

    public static void main(String[] args) throws Exception {
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        HolderLookup.Provider registries = VanillaRegistries.createWorldLookup();
        Path out = Path.of(args[0]);
        List<Identifier> features = ruleFeatures();
        Files.writeString(out.resolve("command_features.txt"), String.join("\n", features.stream().map(Identifier::toString).toList()));
        for (int mask = 0; mask < 1 << features.size(); mask++) {
            List<Identifier> enabled = new ArrayList<>();
            for (int bit = 0; bit < features.size(); bit++) {
                if ((mask & 1 << bit) != 0) {
                    enabled.add(features.get(bit));
                }
            }
            FeatureFlagSet flags = FeatureFlags.DEFAULT_FLAGS.join(FeatureFlags.REGISTRY.fromNames(enabled));
            writeTrees(registries, flags, out, mask);
        }
    }

    @SuppressWarnings("unchecked")
    static void writeTrees(HolderLookup.Provider registries, FeatureFlagSet flags, Path out, int mask) throws Exception {
        Commands commands = new Commands(Commands.CommandSelection.DEDICATED, CommandBuildContext.simple(registries, flags));
        Method fill = Commands.class.getDeclaredMethod("fillUsableCommands", CommandNode.class, CommandNode.class, Object.class, Map.class);
        fill.setAccessible(true);
        Field inspectorField = Commands.class.getDeclaredField("COMMAND_NODE_INSPECTOR");
        inspectorField.setAccessible(true);
        ClientboundCommandsPacket.NodeInspector<CommandSourceStack> inspector =
            (ClientboundCommandsPacket.NodeInspector<CommandSourceStack>) inspectorField.get(null);
        RootCommandNode<CommandSourceStack> dispatcherRoot = commands.getDispatcher().getRoot();
        sortGameRules(dispatcherRoot);
        PermissionLevel[] levels = PermissionLevel.values();
        CommandSourceStack[] sources = new CommandSourceStack[levels.length];
        for (int i = 0; i < levels.length; i++) {
            sources[i] = Commands.createCompilationContext(LevelBasedPermissionSet.forLevel(levels[i]));
        }
        if (mask == 0) {
            Method argumentToJson = ArgumentUtils.class.getDeclaredMethod("serializeArgumentToJson", JsonObject.class, ArgumentType.class);
            argumentToJson.setAccessible(true);
            JsonObject tree = describe(commands.getDispatcher(), dispatcherRoot, sources, argumentToJson);
            Files.writeString(out.resolve("command_tree.json"), new GsonBuilder().disableHtmlEscaping().create().toJson(tree));
        }
        for (PermissionLevel level : PermissionLevel.values()) {
            RootCommandNode<CommandSourceStack> root = new RootCommandNode<>();
            Map<CommandNode<CommandSourceStack>, CommandNode<CommandSourceStack>> converted = new HashMap<>();
            converted.put(dispatcherRoot, root);
            CommandSourceStack source = Commands.createCompilationContext(LevelBasedPermissionSet.forLevel(level));
            fill.invoke(null, dispatcherRoot, root, source, converted);
            sortGameRules(root);
            ClientboundCommandsPacket packet = new ClientboundCommandsPacket(root, inspector);
            FriendlyByteBuf buffer = new FriendlyByteBuf(Unpooled.buffer());
            ClientboundCommandsPacket.STREAM_CODEC.encode(buffer, packet);
            byte[] bytes = new byte[buffer.readableBytes()];
            buffer.readBytes(bytes);
            ClientboundCommandsPacket.STREAM_CODEC.decode(new FriendlyByteBuf(Unpooled.wrappedBuffer(bytes)));
            Files.write(out.resolve("commands_" + mask + "_" + level.ordinal() + ".bin"), bytes);
        }
    }
}
