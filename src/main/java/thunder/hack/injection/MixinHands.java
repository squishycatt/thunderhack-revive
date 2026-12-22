package thunder.hack.injection;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import thunder.hack.core.manager.client.ModuleManager;
import thunder.hack.features.modules.Module;

@Mixin(ItemInHandRenderer.class)
abstract class MixinHands {
    @Shadow private float mainHandHeight;
    @Shadow private float offHandHeight;
    @Shadow private ItemStack mainHandItem;
    @Shadow private ItemStack offHandItem;
    @Inject(method="tick", at=@At("TAIL"))
    private void equip(CallbackInfo ci) {
        var anim = ModuleManager.animations;
        if (!anim.isEnabled()) return;
        if (Module.mc.player == null) return;
        // 26.2 renders the cached stacks and only refreshes them once the hand height
        // drops below 0.1. Keep the swap animation disabled, but refresh the stacks
        // ourselves so the selected hotbar item actually changes on screen.
        if (anim.main.getValue()) {
            mainHandHeight = 1;
            mainHandItem = Module.mc.player.getMainHandItem();
        }
        if (anim.off.getValue()) {
            offHandHeight = 1;
            offHandItem = Module.mc.player.getOffhandItem();
        }
    }
    @Inject(method="applyItemArmTransform", at=@At("TAIL"))
    private void transform(PoseStack pose, HumanoidArm arm, float equip, CallbackInfo ci) {
        var m = ModuleManager.viewModel;
        if (!m.isEnabled() || Module.mc.player == null) return;
        boolean main = arm == Module.mc.player.getMainArm() || m.syncHands.getValue();
        float sign = arm == HumanoidArm.RIGHT ? 1 : -1;
        pose.translate(sign*(main ? m.positionMainX : m.positionOffX).getValue(),
            (main ? m.positionMainY : m.positionOffY).getValue(), (main ? m.positionMainZ : m.positionOffZ).getValue());
        float scale = (main ? m.scaleMain : m.scaleOff).getValue();
        pose.scale(scale,scale,scale);
        pose.mulPose(Axis.XP.rotationDegrees((main ? m.rotationMainX : m.rotationOffX).getValue()));
        pose.mulPose(Axis.YP.rotationDegrees(sign*(main ? m.rotationMainY : m.rotationOffY).getValue()));
        pose.mulPose(Axis.ZP.rotationDegrees(sign*(main ? m.rotationMainZ : m.rotationOffZ).getValue()));
    }

    @Inject(method="swingArm", at=@At("HEAD"), cancellable=true)
    private void swing(float progress, PoseStack pose, int direction, HumanoidArm arm, CallbackInfo ci) {
        var filter = ModuleManager.noRender;
        if (filter.isEnabled() && filter.noSwing.getValue()) {
            ci.cancel();
        } else if (ModuleManager.animations.shouldAnimate()) {
            ModuleManager.animations.renderSwordAnimation(pose, 0f, progress, 0f, arm);
            ci.cancel();
        }
    }

    @org.spongepowered.asm.mixin.injection.ModifyArgs(method="applyEatTransform",
        at=@At(value="INVOKE", target="Lcom/mojang/blaze3d/vertex/PoseStack;translate(FFF)V", ordinal=1))
    private void adjustEating(org.spongepowered.asm.mixin.injection.invoke.arg.Args args) {
        var view = ModuleManager.viewModel;
        if (!view.isEnabled()) return;
        args.set(0, (float) args.get(0) * view.eatX.getValue());
        args.set(1, (float) args.get(1) * view.eatY.getValue());
    }
}
