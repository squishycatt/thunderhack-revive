package thunder.hack.injection;

import com.mojang.authlib.GameProfile;
import net.minecraft.client.Minecraft;
import net.minecraft.client.User;
import net.minecraft.client.multiplayer.ProfileKeyPairManager;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import thunder.hack.features.cmd.impl.LoginCommand;

@Mixin(Minecraft.class)
abstract class MixinOfflineProfile {
    @Inject(method = "getUser", at = @At("HEAD"), cancellable = true)
    private void thunderhack$user(CallbackInfoReturnable<User> cir) {
        var selected = LoginCommand.OfflineProfile.current();
        if (selected != null) cir.setReturnValue(selected.user());
    }

    @Inject(method = "getGameProfile", at = @At("HEAD"), cancellable = true)
    private void thunderhack$profile(CallbackInfoReturnable<GameProfile> cir) {
        var selected = LoginCommand.OfflineProfile.current();
        if (selected != null) cir.setReturnValue(selected.profile());
    }

    @Inject(method = "getProfileKeyPairManager", at = @At("HEAD"), cancellable = true)
    private void thunderhack$keys(CallbackInfoReturnable<ProfileKeyPairManager> cir) {
        if (LoginCommand.OfflineProfile.current() != null) cir.setReturnValue(ProfileKeyPairManager.EMPTY_KEY_MANAGER);
    }
}
