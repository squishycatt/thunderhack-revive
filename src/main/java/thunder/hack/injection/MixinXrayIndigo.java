package thunder.hack.injection;

import net.fabricmc.fabric.api.client.renderer.v1.mesh.QuadEmitter;
import net.fabricmc.fabric.api.client.renderer.v1.mesh.MutableQuadView;
import net.fabricmc.fabric.api.util.TriState;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.client.renderer.block.dispatch.BlockStateModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import thunder.hack.features.modules.render.XRay;

@Pseudo
@Mixin(targets="net.fabricmc.fabric.impl.client.indigo.renderer.render.AltModelBlockRendererImpl", remap=false)
abstract class MixinXrayIndigo {
    @Shadow private BlockState blockState;
    @Inject(method="tesselateBlock", at=@At("HEAD"), cancellable=true, remap=false)
    private void thunderhack$hide(QuadEmitter output, float x, float y, float z, BlockAndTintGetter world, BlockPos pos, BlockState state, BlockStateModel model, long seed, CallbackInfo ci) {
        if (XRay.wallHackActive() && !XRay.showBlock(state.getBlock())) ci.cancel();
    }
    @Inject(method="shouldCullFace", at=@At("HEAD"), cancellable=true, remap=false)
    private void thunderhack$faces(Direction direction, CallbackInfoReturnable<Boolean> ci) {
        if (blockState != null && XRay.wallHackActive() && XRay.showBlock(blockState.getBlock())) ci.setReturnValue(false);
    }
    @Inject(method="transform", at=@At("HEAD"), remap=false)
    private void thunderhack$light(MutableQuadView quad, CallbackInfoReturnable<Boolean> ci) {
        if (blockState != null && XRay.wallHackActive() && XRay.showBlock(blockState.getBlock())) {
            quad.emissive(true);
            quad.ambientOcclusion(TriState.FALSE);
            quad.diffuseShade(false);
        }
    }
}
