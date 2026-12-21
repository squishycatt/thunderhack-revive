package thunder.hack.injection;

import net.fabricmc.fabric.api.client.render.fluid.v1.FluidRendering;
import net.fabricmc.fabric.api.client.render.fluid.v1.FluidRenderHandler;
import net.minecraft.client.renderer.block.FluidRenderer;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import thunder.hack.features.modules.render.XRay;

@Mixin(value=FluidRendering.class, remap=false)
abstract class MixinXrayFabricFluid {
    @Inject(method="render", at=@At("HEAD"), cancellable=true, remap=false)
    private static void thunderhack$hide(FluidRenderer renderer, FluidRenderHandler handler, BlockAndTintGetter world, BlockPos pos, FluidRenderer.Output output, BlockState block, FluidState fluid, FluidRendering.DefaultRenderer defaultRenderer, CallbackInfo ci) {
        if (XRay.wallHackActive() && !XRay.showFluid(fluid)) ci.cancel();
    }
}
