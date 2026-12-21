package thunder.hack.injection;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import thunder.hack.core.manager.client.ModuleManager;

@Mixin(net.minecraft.client.renderer.ScreenEffectRenderer.class)
abstract class MixinScreenEffects {

    @Inject(method="submitWater", at=@At("HEAD"), cancellable=true)
    private static void hidewaterOverlay(CallbackInfo ci) {
        var filter = ModuleManager.noRender;
        if (filter != null && filter.isEnabled() && filter.waterOverlay.getValue()) ci.cancel();
    }

    @Inject(method="submitFire", at=@At("HEAD"), cancellable=true)
    private static void hidefireOverlay(CallbackInfo ci) {
        var filter = ModuleManager.noRender;
        if (filter != null && filter.isEnabled() && filter.fireOverlay.getValue()) ci.cancel();
    }

    @Inject(method="submitBlockSprite", at=@At("HEAD"), cancellable=true)
    private static void hideblockOverlay(CallbackInfo ci) {
        var filter = ModuleManager.noRender;
        if (filter != null && filter.isEnabled() && filter.blockOverlay.getValue()) ci.cancel();
    }
}
