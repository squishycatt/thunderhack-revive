package com.example.thunderhack;

import thunder.hack.api.IAddon;
import thunder.hack.features.cmd.Command;
import thunder.hack.features.hud.HudElement;
import thunder.hack.features.modules.Module;

import java.util.List;

public final class ExampleAddon implements IAddon {
    private final List<Module> modules = List.of(new ExampleModule());
    private final List<Command> commands = List.of(new ExampleCommand());

    @Override
    public void onInitialize() {
        // Called once when ThunderHack discovers this Fabric addon entrypoint.
    }

    @Override public List<Module> getModules() { return modules; }
    @Override public List<Command> getCommands() { return commands; }
    @Override public List<HudElement> getHudElements() { return List.of(); }
    @Override public String getPackage() { return "com.example.thunderhack"; }
    @Override public String getName() { return "Example Addon"; }
    @Override public String getAuthor() { return "Your name"; }
    @Override public String getRepo() { return "https://github.com/your-name/your-addon"; }
    @Override public String getVersion() { return "1.0.0"; }
}
