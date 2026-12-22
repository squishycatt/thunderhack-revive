package com.example.thunderhack;

import thunder.hack.features.modules.Module;
import thunder.hack.setting.Setting;

public final class ExampleModule extends Module {
    public final Setting<Boolean> announce = new Setting<>("Announce", true);

    public ExampleModule() {
        super("AddonExample", Category.CLIENT);
    }

    @Override
    public void onEnable() {
        if (announce.getValue())
            sendMessage("Example addon module enabled.");
    }
}
