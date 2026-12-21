package thunder.hack.injection;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.InterpolationHandler;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import thunder.hack.utility.interfaces.IOtherClientPlayerEntity;

@Mixin(InterpolationHandler.class)
abstract class MixinInterpolationHistory {
    @Shadow @Final private Entity entity;
    @Shadow public abstract Vec3 position();
    @Inject(method="interpolateTo", at=@At("HEAD"))
    private void thunderhack$track(Vec3 next, float yaw, float pitch, CallbackInfo ci) {
        if (entity instanceof IOtherClientPlayerEntity tracked && next != null)
            tracked.thunderhack$recordPosition(position(), next);
    }
}
