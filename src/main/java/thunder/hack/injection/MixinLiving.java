package thunder.hack.injection;

import net.minecraft.world.entity.LivingEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import thunder.hack.core.manager.client.ModuleManager;
import thunder.hack.features.modules.Module;

@Mixin(LivingEntity.class)
abstract class MixinLiving {
    @Inject(method="getCurrentSwingDuration", at=@At("HEAD"), cancellable=true)
    private void duration(CallbackInfoReturnable<Integer> cir) {
        if ((Object)this != Module.mc.player) return;
        var animations = ModuleManager.animations;
        if (animations.shouldChangeAnimationDuration() && animations.slowAnimation.getValue())
            cir.setReturnValue(animations.duration.getValue());
    }

    @com.llamalad7.mixinextras.injector.ModifyExpressionValue(method="travelInAir", at=@At(value="INVOKE", target="Lnet/minecraft/world/level/block/Block;getFriction()F"))
    private float thunderhack$surfaceFriction(float original) {
        if ((Object)this != Module.mc.player || Module.mc.level == null || !ModuleManager.noSlow.nativeEnabled()) return original;
        var block = Module.mc.level.getBlockState(Module.mc.player.getBlockPosBelowThatAffectsMyMovement()).getBlock();
        var setting = ModuleManager.noSlow;
        if (setting.slime.getValue() && block == net.minecraft.world.level.block.Blocks.SLIME_BLOCK) return net.minecraft.world.level.block.Blocks.DIRT.getFriction();
        if (setting.ice.getValue() && !Module.mc.options.keyJump.isDown() && (block == net.minecraft.world.level.block.Blocks.ICE || block == net.minecraft.world.level.block.Blocks.PACKED_ICE || block == net.minecraft.world.level.block.Blocks.BLUE_ICE || block == net.minecraft.world.level.block.Blocks.FROSTED_ICE)) return net.minecraft.world.level.block.Blocks.DIRT.getFriction();
        return original;
    }
}
