package thunder.hack.injection;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.model.Model;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.LivingEntityRenderState;
import net.minecraft.client.renderer.feature.ModelFeatureRenderer;
import net.minecraft.client.renderer.rendertype.RenderType;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.resources.Identifier;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import thunder.hack.core.manager.client.ModuleManager;
import thunder.hack.features.modules.Module;

@Mixin(LivingEntityRenderer.class)
abstract class MixinChamsPlayer {
    @Shadow
    public abstract Identifier getTextureLocation(LivingEntityRenderState state);

    @WrapOperation(
            method = "submit(Lnet/minecraft/client/renderer/entity/state/LivingEntityRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V",
            at = @At(value = "INVOKE", target = "Lnet/minecraft/client/renderer/SubmitNodeCollector;submitModel(Lnet/minecraft/client/model/Model;Ljava/lang/Object;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/rendertype/RenderType;IIILnet/minecraft/client/renderer/texture/TextureAtlasSprite;ILnet/minecraft/client/renderer/feature/ModelFeatureRenderer$CrumblingOverlay;)V"))
    private void thunderhack$tintPlayer(SubmitNodeCollector collector, Model<?> model, Object state,
                                       PoseStack poses, RenderType type, int light, int overlay, int tint,
                                       TextureAtlasSprite sprite, int outline, ModelFeatureRenderer.CrumblingOverlay crumbling,
                                       Operation<Void> original) {
        var chams = ModuleManager.chams;
        if (!Module.fullNullCheck() && chams.isEnabled() && chams.players.getValue()
                && state instanceof AvatarRenderState avatar && !avatar.isInvisible) {
            Identifier texture = chams.playerTexture.getValue()
                    ? getTextureLocation(avatar) : Identifier.fromNamespaceAndPath("thunderhack", "textures/gui/elements/chams_white.png");
            type = RenderTypes.entityTranslucent(texture);
            tint = chams.playerTint(avatar);
        }
        original.call(collector, model, state, poses, type, light, overlay, tint, sprite, outline, crumbling);
    }
}
