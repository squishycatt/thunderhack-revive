package thunder.hack.injection;

import com.mojang.authlib.GameProfile;
import net.minecraft.client.multiplayer.PlayerInfo;
import net.minecraft.world.entity.player.PlayerSkin;
import net.minecraft.core.ClientAsset;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import thunder.hack.core.manager.client.ModuleManager;
import thunder.hack.utility.OptifineCapes;

@Mixin(PlayerInfo.class)
abstract class MixinOptifineCape {
    @Shadow @Final private GameProfile profile;
    @Inject(method="getSkin", at=@At("RETURN"), cancellable=true)
    private void thunderhack$cape(CallbackInfoReturnable<PlayerSkin> result) {
        if (!ModuleManager.optifineCapes.isEnabled()) return;
        var id = OptifineCapes.lookup(profile);
        if (id == null) return;
        var skin = result.getReturnValue();
        var cape = new ClientAsset.ResourceTexture(id, id);
        result.setReturnValue(new PlayerSkin(skin.body(), cape, cape, skin.model(), skin.secure()));
    }
}
