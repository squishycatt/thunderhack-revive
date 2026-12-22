package com.example.thunderhack;

import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.commands.SharedSuggestionProvider;
import thunder.hack.features.cmd.Command;

import static com.mojang.brigadier.Command.SINGLE_SUCCESS;

public final class ExampleCommand extends Command {
    public ExampleCommand() {
        super("exampleaddon", "exaddon");
    }

    @Override
    public void executeBuild(LiteralArgumentBuilder<SharedSuggestionProvider> builder) {
        builder.executes(context -> {
            sendMessage("Example addon command works.");
            return SINGLE_SUCCESS;
        });
    }
}
