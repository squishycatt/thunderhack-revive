package thunder.hack.injection;

import net.minecraft.client.ClientBrandRetriever;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import thunder.hack.core.manager.client.ModuleManager;

@Mixin(ClientBrandRetriever.class)
abstract class MixinClientBrand {
    @Inject(method="getClientModName", at=@At("HEAD"), cancellable=true)
    private static void thunderhack$brand(CallbackInfoReturnable<String> result) {
        if (ModuleManager.clientSpoof != null && ModuleManager.clientSpoof.isEnabled()) {
            String brand = ModuleManager.clientSpoof.getClientName();
            result.setReturnValue(brand == null ? "" : brand);
        }
    }
}
