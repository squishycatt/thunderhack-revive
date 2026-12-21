package thunder.hack.injection;

import net.minecraft.client.Camera;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import thunder.hack.core.manager.client.ModuleManager;
import thunder.hack.features.modules.Module;

@Mixin(Camera.class)
abstract class MixinCamera {
    @Shadow private boolean detached;
    @Shadow protected abstract void setRotation(float yaw, float pitch);
    @Shadow protected abstract void setPosition(double x, double y, double z);

    @Inject(method="update", at=@At("TAIL"))
    private void updateCamera(CallbackInfo ci) {
        if (Module.fullNullCheck()) return;
        var cam = ModuleManager.freeCam;
        if (cam.isEnabled()) {
            detached = true;
            setRotation(cam.getFakeYaw(), cam.getFakePitch());
            setPosition(cam.getFakeX(), cam.getFakeY(), cam.getFakeZ());
        }
    }

    @Inject(method="getMaxZoom", at=@At("HEAD"), cancellable=true)
    private void zoom(float distance, CallbackInfoReturnable<Float> cir) {
        if (!Module.fullNullCheck() && ModuleManager.noCameraClip.isEnabled())
            cir.setReturnValue(ModuleManager.noCameraClip.getDistance());
    }

    @Inject(method="calculateFov", at=@At("RETURN"), cancellable=true)
    private void fov(float delta, CallbackInfoReturnable<Float> cir) {
        if (!Module.fullNullCheck() && ModuleManager.fov.isEnabled())
            cir.setReturnValue(Math.clamp(ModuleManager.fov.fovModifier.getValue().floatValue(), 1f, 179f));
    }

    @Inject(method="calculateHudFov", at=@At("RETURN"), cancellable=true)
    private void hudFov(float delta, CallbackInfoReturnable<Float> cir) {
        if (!Module.fullNullCheck() && ModuleManager.fov.isEnabled() && ModuleManager.fov.itemFov.getValue())
            cir.setReturnValue(Math.clamp(ModuleManager.fov.itemFovModifier.getValue().floatValue(), 1f, 179f));
    }

    @org.spongepowered.asm.mixin.injection.ModifyArgs(method="setupPerspective",
        at=@At(value="INVOKE", target="Lnet/minecraft/client/renderer/Projection;setupPerspective(FFFFF)V"))
    private void adjustAspect(org.spongepowered.asm.mixin.injection.invoke.arg.Args args) {
        var aspect = ModuleManager.aspectRatio;
        if (aspect != null && aspect.isEnabled()) {
            float height = args.get(4);
            if (height > 0) args.set(3, height * aspect.ratio.getValue());
        }
    }
}
