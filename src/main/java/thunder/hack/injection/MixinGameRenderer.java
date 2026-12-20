package thunder.hack.injection;

import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.world.item.ItemStack;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import thunder.hack.core.manager.client.ModuleManager;

@Mixin(GameRenderer.class)
abstract class MixinGameRenderer {
    @Inject(method="displayItemActivation", at=@At("HEAD"), cancellable=true)
    private void activation(ItemStack item, CallbackInfo ci) {
        if (ModuleManager.totemAnimation.isEnabled()) {
            ModuleManager.totemAnimation.showFloatingItem(item);
            ci.cancel();
        }
    }
}
