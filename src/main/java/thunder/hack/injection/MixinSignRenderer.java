package thunder.hack.injection;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.blockentity.AbstractSignRenderer;
import net.minecraft.client.renderer.blockentity.state.SignRenderState;
import net.minecraft.world.level.block.entity.SignText;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import thunder.hack.core.manager.client.ModuleManager;

@Mixin(AbstractSignRenderer.class)
abstract class MixinSignRenderer {
    @Inject(method = "submitSignText", at = @At("HEAD"), cancellable = true)
    private void thunderhack$hideSignText(SignRenderState state, PoseStack poses, SubmitNodeCollector collector,
                                         SignText text, CallbackInfo ci) {
        var noRender = ModuleManager.noRender;
        if (noRender.isEnabled() && noRender.signText.getValue()) ci.cancel();
    }
}
