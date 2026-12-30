package thunder.hack.features.cmd.impl;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.BlockPos;
import thunder.hack.features.cmd.Command;
import thunder.hack.features.modules.player.MapArt;

import static thunder.hack.core.manager.client.ModuleManager.mapArt;

public final class MapArtCommand extends Command {
    public MapArtCommand() { super("mapart"); }

    private int run(Runnable task) {
        if (mc.level == null || mc.player == null) return 0;
        if (mapArt.isOff()) mapArt.enable();
        mapArt.initialize();
        task.run();
        return 1;
    }

    @Override public void executeBuild(LiteralArgumentBuilder<SharedSuggestionProvider> builder) {
        builder.executes(ctx -> run(() -> mapArt.requestMenu()));
        builder.then(literal("load").then(arg("file", StringArgumentType.greedyString())
                .suggests((ctx, b) -> SharedSuggestionProvider.suggest(mapArt.files(), b))
                .executes(ctx -> run(() -> mapArt.load(StringArgumentType.getString(ctx, "file"))))));
        builder.then(literal("origin").then(arg("x", IntegerArgumentType.integer(-30000000, 30000000))
                .then(arg("y", IntegerArgumentType.integer(-1000000, 1000000))
                .then(arg("z", IntegerArgumentType.integer(-30000000, 30000000))
                .executes(ctx -> run(() -> {
                    mapArt.setInput(new BlockPos(IntegerArgumentType.getInteger(ctx, "x"),
                            IntegerArgumentType.getInteger(ctx, "y"), IntegerArgumentType.getInteger(ctx, "z")));
                    sendMessage(MapArt.tr("Origin") + " " + mapArt.origin().toShortString());
                }))))));
        for (int degrees : new int[]{0, 90, 180, 270})
            builder.then(literal("rotate").then(literal(Integer.toString(degrees)).executes(ctx -> run(() -> mapArt.rotate(degrees)))));
        for (String action : new String[]{"start", "pause", "resume", "stop", "status", "verify", "repair", "reset"})
            builder.then(literal(action).executes(ctx -> run(() -> mapArt.action(action))));
        builder.then(literal("refresh").executes(ctx -> run(mapArt::refresh)));
    }
}
