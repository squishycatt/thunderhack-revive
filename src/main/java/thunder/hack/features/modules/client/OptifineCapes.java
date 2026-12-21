package thunder.hack.features.modules.client;

import thunder.hack.features.modules.Module;

public final class OptifineCapes extends Module {
    public OptifineCapes() {
        super("OptifineCapes", Category.CLIENT);
    }
    @Override public void onDisable() { thunder.hack.utility.OptifineCapes.clear(); }
    @Override public void onLogout() { thunder.hack.utility.OptifineCapes.clear(); }
}
