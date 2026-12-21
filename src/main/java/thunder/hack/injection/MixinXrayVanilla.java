package thunder.hack.injection;

import net.minecraft.client.renderer.block.ModelBlockRenderer;
import net.minecraft.client.renderer.block.BlockQuadOutput;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import thunder.hack.features.modules.render.XRay;

@Mixin(ModelBlockRenderer.class)
abstract class MixinXrayVanilla {
    @Inject(method="tesselateBlock", at=@At("HEAD"), cancellable=true)
    private void thunderhack$hide(BlockQuadOutput output, float x, float y, float z, BlockAndTintGetter world, BlockPos pos, BlockState state, BlockStateModel model, long seed, CallbackInfo ci) {
        if (XRay.wallHackActive() && !XRay.showBlock(state.getBlock())) ci.cancel();
    }
    @Inject(method="shouldRenderFace", at=@At("HEAD"), cancellable=true)
    private void thunderhack$faces(BlockAndTintGetter world, BlockState state, Direction direction, BlockPos pos, CallbackInfoReturnable<Boolean> ci) {
        if (XRay.wallHackActive()) ci.setReturnValue(XRay.showBlock(state.getBlock()));
    }
}
