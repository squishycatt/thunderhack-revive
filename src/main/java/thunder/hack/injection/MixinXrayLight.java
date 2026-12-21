package thunder.hack.injection;

import net.minecraft.client.renderer.block.BlockModelLighter;
import net.minecraft.client.renderer.block.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.core.BlockPos;
import net.minecraft.client.resources.model.geometry.BakedQuad;
import com.mojang.blaze3d.vertex.QuadInstance;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import thunder.hack.features.modules.render.XRay;

@Mixin(BlockModelLighter.class)
abstract class MixinXrayLight {
    @Inject(method="prepareQuadAmbientOcclusion", at=@At("RETURN"))
    private void thunderhack$ao(BlockAndTintGetter world, BlockState state, BlockPos pos, BakedQuad quad, QuadInstance output, CallbackInfo ci) {
        if (XRay.wallHackActive() && XRay.showBlock(state.getBlock())) { output.setLightCoords(0x00f000f0); output.setColor(-1); }
    }
    @Inject(method="prepareQuadFlat", at=@At("RETURN"))
    private void thunderhack$flat(BlockAndTintGetter world, BlockState state, BlockPos pos, int light, BakedQuad quad, QuadInstance output, CallbackInfo ci) {
        if (XRay.wallHackActive() && XRay.showBlock(state.getBlock())) { output.setLightCoords(0x00f000f0); output.setColor(-1); }
    }
}
