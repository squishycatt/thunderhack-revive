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
import thunder.hack.features.modules.render.Shaders;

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
        var ghost = thunder.hack.utility.render.Render3DEngine.RENDERING_GHOST.get();
        if (ghost != null) {
            Identifier texture = ghost.textured() ? getTextureLocation((AvatarRenderState) state) : Shaders.FLAT_TEXTURE;
            original.call(collector, model, state, poses, RenderTypes.entityTranslucent(texture), light, overlay, ghost.color(), sprite, 0, crumbling);
            return;
        }
        var chams = ModuleManager.chams;
        if (!Module.fullNullCheck() && chams.isEnabled() && chams.players.getValue()
                && state instanceof AvatarRenderState avatar && !avatar.isInvisible) {
            Identifier texture = chams.playerTexture.getValue() && !chams.simple.getValue()
                    ? getTextureLocation(avatar) : Shaders.FLAT_TEXTURE;
            type = chams.alternativeBlending.getValue() ? RenderTypes.energySwirl(texture, 0f, 0f) : RenderTypes.entityTranslucent(texture);
            tint = chams.playerTint(avatar);
        }
        var filter = ModuleManager.noRender;
        if (state instanceof AvatarRenderState avatar && !avatar.isInvisible && !Module.fullNullCheck()
                && filter.isEnabled() && filter.antiPlayerCollision.getValue() && avatar.id != Module.mc.player.getId()) {
            double distance = Module.mc.player.distanceToSqr(avatar.x, avatar.y, avatar.z);
            if (distance < 2.4) {
                if (!chams.isEnabled() || !chams.players.getValue())
                    type = RenderTypes.entityTranslucent(getTextureLocation(avatar));
                int alpha = (int) ((tint >>> 24) * (distance / 3.0 + 0.2));
                tint = (alpha << 24) | (tint & 0xFFFFFF);
            }
        }
        original.call(collector, model, state, poses, type, light, overlay, tint, sprite, outline, crumbling);
    }
}
