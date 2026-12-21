package thunder.hack.injection;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.EndCrystalRenderer;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import thunder.hack.core.manager.client.ModuleManager;
import thunder.hack.features.modules.Module;
import thunder.hack.features.modules.render.Shaders;

@Mixin(EndCrystalRenderer.class)
abstract class MixinChamsCrystal {
    @WrapOperation(
            method = "submit(Lnet/minecraft/client/renderer/entity/state/EndCrystalRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/SubmitNodeCollector;submitModel(Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/resources/Identifier;IIILnet/minecraft/client/renderer/feature/ModelFeatureRenderer$CrumblingOverlay;)V"))
    private <S> void thunderhack$tintCrystal(SubmitNodeCollector collector, Model<S> model, S state,
                                            PoseStack poses, Identifier texture, int light, int overlay, int outline,
                                            ModelFeatureRenderer.CrumblingOverlay crumbling, Operation<Void> original) {
        var chams = ModuleManager.chams;
        if (!Module.fullNullCheck() && chams.isEnabled() && chams.crystals.getValue()) {
            texture = switch (chams.crystalMode.getValue()) {
                case One -> Shaders.FLAT_TEXTURE;
                case Two -> thunder.hack.utility.render.TextureStorage.crystalTexture2;
                case Three -> texture;
            };
            collector.submitModel(model, state, poses, chams.alternativeBlending.getValue() ? RenderTypes.energySwirl(texture, 0f, 0f) : RenderTypes.entityTranslucent(texture),
                    light, overlay, chams.crystalTint(), null, outline, crumbling);
            return;
        }
        original.call(collector, model, state, poses, texture, light, overlay, outline, crumbling);
    }
}
