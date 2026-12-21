package thunder.hack.injection;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import thunder.hack.core.manager.client.ModuleManager;

@Mixin(net.minecraft.client.gui.components.PlayerTabOverlay.class)
abstract class MixinTabLimit {

    @ModifyConstant(method="getPlayerInfos", constant=@Constant(longValue=80L))
    private long extendedLimit(long original) {
        return ModuleManager.extraTab.isEnabled() ? 1000L : original;
    }
}
