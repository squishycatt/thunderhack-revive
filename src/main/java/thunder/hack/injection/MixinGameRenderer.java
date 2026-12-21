package thunder.hack.injection;

import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import thunder.hack.core.manager.client.ModuleManager;

@Mixin(GameRenderer.class)
abstract class MixinGameRenderer {
    @Inject(method="displayItemActivation", at=@At("HEAD"), cancellable=true)
    private void activation(ItemStack item, CallbackInfo ci) {
        if (ModuleManager.totemAnimation.isEnabled()) {
            ModuleManager.totemAnimation.showFloatingItem(item);
            ci.cancel();
        }
    }

    @Inject(method="bobHurt", at=@At("HEAD"), cancellable=true)
    private void hidehurtCam(CallbackInfo ci) {
        var filter = ModuleManager.noRender;
        if (filter != null && filter.isEnabled() && filter.hurtCam.getValue()) ci.cancel();
    }

    @Inject(method="bobView", at=@At("HEAD"), cancellable=true)
    private void adjustWalk(net.minecraft.client.renderer.state.level.CameraRenderState camera,
                            com.mojang.blaze3d.vertex.PoseStack pose, CallbackInfo ci) {
        var module = ModuleManager.noBob;
        var entity = camera.entityRenderState;
        if (module.isEnabled()) {
            if (entity.isPlayer && module.mode.is(thunder.hack.features.modules.render.NoBob.Mode.Sexy))
                pose.translate(0f, -Math.abs(entity.backwardsInterpolatedWalkDistance * entity.bob * .00035f), 0f);
            ci.cancel();
            return;
        }
        if (entity.isPlayer && thunder.hack.features.modules.client.ClientSettings.customBob.getValue()) {
            float g = entity.backwardsInterpolatedWalkDistance, h = entity.bob;
            pose.translate(net.minecraft.util.Mth.sin(g * Math.PI) * h * .1f,
                    -Math.abs(net.minecraft.util.Mth.cos(g * Math.PI) * h) * .3f, 0f);
            pose.mulPose(com.mojang.math.Axis.ZP.rotationDegrees(net.minecraft.util.Mth.sin(g * Math.PI) * h * 3f));
            pose.mulPose(com.mojang.math.Axis.XP.rotationDegrees(Math.abs(net.minecraft.util.Mth.cos(g * Math.PI - .2f) * h) * .3f));
            ci.cancel();
        }
    }
}
