package thunder.hack.injection;

import net.minecraft.client.renderer.GameRenderer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import thunder.hack.core.manager.client.ModuleManager;
import thunder.hack.utility.render.ShaderPass;

@Mixin(GameRenderer.class)
abstract class MixinShaderHands {
    @Inject(method = "renderItemInHand", at = @At(value = "INVOKE", shift = At.Shift.AFTER,
            target = "Lnet/minecraft/client/renderer/feature/FeatureRenderDispatcher;renderAllFeatures(Lnet/minecraft/client/renderer/SubmitNodeStorage;)V"))
    private void thunderhack$hands(CallbackInfo ci) {
        var chams = ModuleManager.chams;
        if (chams.isEnabled() && chams.handItems.getValue())
            ShaderPass.drawHandsTint(((GameRenderer) (Object) this).mainRenderTarget().getDepthTextureView(), chams.handItemsColor.getValue().getColor());
        var shaders = ModuleManager.shaders;
        if (shaders.isEnabled() && shaders.hands.getValue()) {
            ShaderPass.draw(((GameRenderer) (Object) this).mainRenderTarget().getDepthTextureView(), true);
        }
    }

    @Inject(method = "close", at = @At("HEAD"))
    private void thunderhack$close(CallbackInfo ci) {
        ShaderPass.close();
    }
}
