package thunder.hack.injection;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.WeatherEffectRenderer;
import net.minecraft.client.renderer.state.level.WeatherRenderState;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import thunder.hack.core.manager.client.ModuleManager;

@Mixin(WeatherEffectRenderer.class)
abstract class MixinWeatherRenderer {
    @Inject(method = "extractRenderState", at = @At("HEAD"), cancellable = true)
    private void thunderhack$skipPrecipitation(ClientLevel level, float delta, Vec3 cameraPosition,
                                               WeatherRenderState state, CallbackInfo ci) {
        var noRender = ModuleManager.noRender;
        if (noRender.isEnabled() && noRender.noWeather.getValue()) {
            state.reset();
            ci.cancel();
        }
    }
}
