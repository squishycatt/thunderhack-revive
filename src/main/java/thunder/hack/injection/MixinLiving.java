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
        if (animations.isEnabled() && animations.slowAnimation.getValue())
            cir.setReturnValue(animations.duration.getValue());
    }
}
