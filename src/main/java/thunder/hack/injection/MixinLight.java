package thunder.hack.injection;

import net.minecraft.client.renderer.LightmapRenderStateExtractor;
import net.minecraft.client.renderer.state.LightmapRenderState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import thunder.hack.core.manager.client.ModuleManager;
import thunder.hack.features.modules.render.Fullbright;

@Mixin(LightmapRenderStateExtractor.class)
abstract class MixinLight {
    @Inject(method="extract", at=@At("TAIL"))
    private void light(LightmapRenderState state, float delta, CallbackInfo ci) {
        if (ModuleManager.fullbright.isEnabled())
            state.nightVisionEffectIntensity = Math.max(state.nightVisionEffectIntensity, Fullbright.minBright.getValue());
    }
}
