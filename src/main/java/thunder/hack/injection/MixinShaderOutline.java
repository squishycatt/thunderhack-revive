package thunder.hack.injection;

import com.llamalad7.mixinextras.injector.v2.WrapWithCondition;
import com.mojang.blaze3d.framegraph.FrameGraphBuilder;
import com.mojang.blaze3d.pipeline.RenderTarget;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.PostChain;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import thunder.hack.core.manager.client.ModuleManager;
import thunder.hack.utility.render.ShaderPass;

@Mixin(LevelRenderer.class)
abstract class MixinShaderOutline {
    @Shadow @Final private RenderTarget entityOutlineTarget;

    @WrapWithCondition(method = "render", at = @At(value = "INVOKE", ordinal = 0,
            target = "Lnet/minecraft/client/renderer/PostChain;addToFrame(Lcom/mojang/blaze3d/framegraph/FrameGraphBuilder;IILnet/minecraft/client/renderer/PostChain$TargetBundle;)V"))
    private boolean thunderhack$keepMask(PostChain chain, FrameGraphBuilder graph, int width, int height, PostChain.TargetBundle targets) {
        return !ModuleManager.shaders.hasMask;
    }

    @Inject(method = "doEntityOutline", at = @At("HEAD"), cancellable = true)
    private void thunderhack$composite(CallbackInfo ci) {
        if (!ModuleManager.shaders.hasMask) return;
        ShaderPass.draw(entityOutlineTarget.getColorTextureView(), false);
        ci.cancel();
    }
}
