package thunder.hack.injection;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.client.model.object.crystal.EndCrystalModel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import thunder.hack.core.manager.client.ModuleManager;

@Mixin(EndCrystalModel.class)
abstract class MixinCrystalMotion {
    @ModifyExpressionValue(
            method = "setupAnim(Lnet/minecraft/client/renderer/entity/state/EndCrystalRenderState;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/entity/EndCrystalRenderer;getY(F)F"))
    private float thunderhack$crystalHeight(float vanilla) {
        var chams = ModuleManager.chams;
        return chams.isEnabled() && chams.crystals.getValue() && chams.staticCrystal.getValue() ? -1.4f : vanilla;
    }
}
