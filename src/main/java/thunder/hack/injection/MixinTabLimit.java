package thunder.hack.injection;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import thunder.hack.core.manager.client.ModuleManager;

@Mixin(net.minecraft.client.gui.components.PlayerTabOverlay.class)
abstract class MixinTabLimit {

    // Meteor modifies the constant before this call. Preserve its limit when ExtraTab is off.
    @ModifyArg(method = "getPlayerInfos", at = @At(value = "INVOKE",
            target = "Ljava/util/stream/Stream;limit(J)Ljava/util/stream/Stream;"), index = 0)
    private long extendedLimit(long original) {
        return ModuleManager.extraTab.isEnabled() ? 1000L : original;
    }
}
