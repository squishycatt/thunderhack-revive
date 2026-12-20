package thunder.hack.injection;

import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import thunder.hack.core.manager.client.ModuleManager;
import thunder.hack.features.modules.Module;

@Mixin(Player.class)
abstract class MixinPlayerEntity {
    @Inject(method="isStayingOnGroundSurface", at=@At("HEAD"), cancellable=true)
    private void stayOnBlock(CallbackInfoReturnable<Boolean> cir) {
        if ((Object)this == Module.mc.player && ModuleManager.safeWalk.isEnabled()) cir.setReturnValue(true);
    }
}
