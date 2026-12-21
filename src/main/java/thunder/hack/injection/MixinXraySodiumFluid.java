package thunder.hack.injection;

import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import thunder.hack.features.modules.render.XRay;

@Pseudo
@Mixin(targets="net.caffeinemc.mods.sodium.client.render.chunk.compile.pipeline.DefaultFluidRenderer", remap=false)
abstract class MixinXraySodiumFluid {
    @org.spongepowered.asm.mixin.Unique private static final float[] THUNDERHACK_BRIGHTNESS = {1f, 1f, 1f, 1f};
    @org.spongepowered.asm.mixin.Unique private static final int[] THUNDERHACK_LIGHT = {0x00f000f0, 0x00f000f0, 0x00f000f0, 0x00f000f0};
    @com.llamalad7.mixinextras.injector.ModifyExpressionValue(method="writeQuad", at=@At(value="FIELD", target="Lnet/caffeinemc/mods/sodium/client/render/chunk/compile/pipeline/DefaultFluidRenderer;brightness:[F", opcode=org.objectweb.asm.Opcodes.GETFIELD, remap=false), remap=false)
    private float[] thunderhack$brightness(float[] original) { return XRay.wallHackActive() ? THUNDERHACK_BRIGHTNESS : original; }
    @com.llamalad7.mixinextras.injector.ModifyExpressionValue(method="writeQuad", at=@At(value="FIELD", target="Lnet/caffeinemc/mods/sodium/client/model/light/data/QuadLightData;lm:[I", opcode=org.objectweb.asm.Opcodes.GETFIELD, remap=false), remap=false)
    private int[] thunderhack$light(int[] original) { return XRay.wallHackActive() ? THUNDERHACK_LIGHT : original; }

    @Inject(method="isFullBlockFluidSideVisible", at=@At("HEAD"), cancellable=true, remap=false)
    private void thunderhack$side(BlockGetter world, BlockPos pos, Direction direction, FluidState fluid, CallbackInfoReturnable<Boolean> ci) {
        if (XRay.wallHackActive() && XRay.showFluid(fluid))
            ci.setReturnValue(!fluid.getType().isSame(world.getFluidState(pos.relative(direction)).getType()));
    }
    @Inject(method="isFullBlockFluidSelfVisible", at=@At("HEAD"), cancellable=true, remap=false)
    private void thunderhack$self(BlockState state, Direction direction, CallbackInfoReturnable<Boolean> ci) {
        if (XRay.wallHackActive()) ci.setReturnValue(true);
    }
    @Inject(method="isSliceFluidSelfVisible", at=@At("HEAD"), cancellable=true, remap=false)
    private void thunderhack$slice(BlockState state, Direction direction, float a, float b, CallbackInfoReturnable<Boolean> ci) {
        if (XRay.wallHackActive()) ci.setReturnValue(true);
    }
    @Inject(method="isFluidSideExposed", at=@At("HEAD"), cancellable=true, remap=false)
    private void thunderhack$exposed(BlockAndTintGetter world, BlockState state, BlockPos pos, Direction direction, float height, CallbackInfoReturnable<Boolean> ci) {
        if (XRay.wallHackActive()) ci.setReturnValue(true);
    }
    @Inject(method="getUpFaceExposureByNeighbors", at=@At("HEAD"), cancellable=true, remap=false)
    private void thunderhack$top(BlockAndTintGetter world, BlockPos pos, FluidState fluid, CallbackInfoReturnable<Integer> ci) {
        if (XRay.wallHackActive() && XRay.showFluid(fluid)) ci.setReturnValue(3);
    }
}
