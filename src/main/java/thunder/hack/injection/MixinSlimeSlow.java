package thunder.hack.injection;

import net.minecraft.world.level.block.SlimeBlock;
import net.minecraft.world.level.Level;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import thunder.hack.core.manager.client.ModuleManager;

@Mixin(SlimeBlock.class)
abstract class MixinSlimeSlow {
    @Inject(method="stepOn", at=@At("HEAD"), cancellable=true)
    private void thunderhack$slime(Level level, BlockPos pos, BlockState state, Entity entity, CallbackInfo ci) {
        if (entity == net.minecraft.client.Minecraft.getInstance().player && ModuleManager.noSlow.nativeEnabled() && ModuleManager.noSlow.slime.getValue()) ci.cancel();
    }
}
