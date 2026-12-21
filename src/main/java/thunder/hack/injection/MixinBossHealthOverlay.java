package thunder.hack.injection;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.BossHealthOverlay;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import thunder.hack.core.manager.client.ModuleManager;

@Mixin(BossHealthOverlay.class)
abstract class MixinBossHealthOverlay {
    @Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
    private void thunderhack$hideBossBar(GuiGraphicsExtractor graphics, CallbackInfo ci) {
        var noRender = ModuleManager.noRender;
        if (noRender.isEnabled() && noRender.bossbar.getValue()) ci.cancel();
    }
}
