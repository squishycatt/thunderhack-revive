package thunder.hack.injection;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.state.BlockState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import thunder.hack.features.modules.render.XRay;

@Pseudo
@Mixin(targets="net.caffeinemc.mods.sodium.client.render.model.AbstractBlockRenderContext", remap=false)
abstract class MixinXraySodium {
    @Shadow protected BlockState state;
    @Inject(method="shouldDrawSide", at=@At("HEAD"), cancellable=true, remap=false)
    private void thunderhack$faces(Direction direction, CallbackInfoReturnable<Boolean> ci) {
        if (state != null && XRay.wallHackActive()) ci.setReturnValue(XRay.showBlock(state.getBlock()));
    }
}
