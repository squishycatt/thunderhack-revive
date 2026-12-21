package thunder.hack.injection;

import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.FluidRenderer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import thunder.hack.features.modules.render.XRay;

@Mixin(FluidRenderer.class)
abstract class MixinXrayFluid {
    @Inject(method="tesselate", at=@At("HEAD"), cancellable=true)
    private void thunderhack$hide(BlockAndTintGetter world, BlockPos pos, FluidRenderer.Output output, BlockState block, FluidState fluid, CallbackInfo ci) {
        if (XRay.wallHackActive() && !XRay.showFluid(fluid)) ci.cancel();
    }
    @Inject(method="shouldRenderFace", at=@At("HEAD"), cancellable=true)
    private static void thunderhack$face(FluidState fluid, BlockState block, Direction direction, FluidState neighbor, CallbackInfoReturnable<Boolean> ci) {
        if (XRay.wallHackActive()) ci.setReturnValue(XRay.showFluid(fluid) && !fluid.getType().isSame(neighbor.getType()));
    }
    @Inject(method="isFaceOccludedByNeighbor", at=@At("HEAD"), cancellable=true)
    private static void thunderhack$neighbor(Direction direction, float height, BlockState neighbor, CallbackInfoReturnable<Boolean> ci) {
        if (XRay.wallHackActive()) ci.setReturnValue(false);
    }

    @Inject(method="getLightCoords", at=@At("HEAD"), cancellable=true)
    private void thunderhack$light(BlockAndTintGetter world, BlockPos pos, CallbackInfoReturnable<Integer> ci) {
        if (XRay.wallHackActive()) ci.setReturnValue(0x00f000f0);
    }
}
