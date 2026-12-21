package thunder.hack.injection;

import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import thunder.hack.features.modules.render.XRay;

@Pseudo
@Mixin(targets="net.caffeinemc.mods.sodium.client.render.chunk.compile.pipeline.BlockRenderer", remap=false)
abstract class MixinXraySodiumModel {
    @org.spongepowered.asm.mixin.Unique private static final float[] THUNDERHACK_FULL_BRIGHTNESS = {1f, 1f, 1f, 1f};
    @Inject(method="renderModel", at=@At("HEAD"), cancellable=true, remap=false)
    private void thunderhack$hide(BlockStateModel model, BlockState state, BlockPos pos, BlockPos origin, CallbackInfo ci) {
        if (XRay.wallHackActive() && !XRay.showBlock(state.getBlock())) ci.cancel();
    }


    @com.llamalad7.mixinextras.injector.ModifyExpressionValue(method="processQuad", at=@At(value="INVOKE", target="Lnet/caffeinemc/mods/sodium/client/render/model/MutableQuadViewImpl;emissive()Z", remap=false), remap=false)
    private boolean thunderhack$fullLight(boolean original) {
        return original || XRay.wallHackActive();
    }

    @org.spongepowered.asm.mixin.injection.ModifyArg(method="processQuad", at=@At(value="INVOKE", target="Lnet/caffeinemc/mods/sodium/client/render/chunk/compile/pipeline/BlockRenderer;bufferQuad(Lnet/caffeinemc/mods/sodium/client/render/model/MutableQuadViewImpl;[FLnet/caffeinemc/mods/sodium/client/render/chunk/terrain/material/Material;)V", remap=false), index=1, remap=false)
    private float[] thunderhack$fullBrightness(float[] original) {
        return XRay.wallHackActive() ? THUNDERHACK_FULL_BRIGHTNESS : original;
    }
}
