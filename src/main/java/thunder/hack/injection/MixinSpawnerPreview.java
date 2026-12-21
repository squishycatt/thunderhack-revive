package thunder.hack.injection;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import thunder.hack.core.manager.client.ModuleManager;

@Mixin(net.minecraft.client.renderer.blockentity.SpawnerRenderer.class)
abstract class MixinSpawnerPreview {

    @Inject(method="submit(Lnet/minecraft/client/renderer/blockentity/state/SpawnerRenderState;Lcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/SubmitNodeCollector;Lnet/minecraft/client/renderer/state/level/CameraRenderState;)V", at=@At("HEAD"), cancellable=true)
    private void hidespawnerEntity(CallbackInfo ci) {
        var filter = ModuleManager.noRender;
        if (filter != null && filter.isEnabled() && filter.spawnerEntity.getValue()) ci.cancel();
    }
}
