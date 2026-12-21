package thunder.hack.injection;

import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.player.PlayerSkin;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import thunder.hack.core.manager.client.ModuleManager;
import thunder.hack.features.modules.client.Media;
import thunder.hack.utility.render.TextureStorage;

@Mixin(AbstractClientPlayer.class)
abstract class MixinMediaSkin {
    @Inject(method="getSkin", at=@At("RETURN"), cancellable=true)
    private void thunderhack$protectSkin(CallbackInfoReturnable<PlayerSkin> result) {
        if (!ModuleManager.media.isEnabled() || !Media.skinProtect.getValue()) return;
        var skin = result.getReturnValue();
        var asset = new net.minecraft.core.ClientAsset.ResourceTexture(TextureStorage.sunRiseSkin, TextureStorage.sunRiseSkin);
        result.setReturnValue(new PlayerSkin(asset, null, null, skin.model(), skin.secure()));
    }
}
