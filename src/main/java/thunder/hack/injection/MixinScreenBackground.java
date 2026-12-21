package thunder.hack.injection;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import thunder.hack.core.manager.client.ModuleManager;

@Mixin(net.minecraft.client.gui.screens.Screen.class)
abstract class MixinScreenBackground {

    @Inject(method="extractTransparentBackground", at=@At("HEAD"), cancellable=true)
    private void hidedisableGuiBackGround(CallbackInfo ci) {
        var filter = ModuleManager.noRender;
        if (net.minecraft.client.Minecraft.getInstance().level != null && filter != null && filter.isEnabled() && filter.disableGuiBackGround.getValue()) ci.cancel();
    }
}
