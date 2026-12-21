package thunder.hack.injection;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import thunder.hack.core.manager.client.ModuleManager;

@Mixin(net.minecraft.client.sounds.SoundEngine.class)
abstract class MixinSoundEvents {

    @Inject(method="play", at=@At("RETURN"))
    private void trackSound(net.minecraft.client.resources.sounds.SoundInstance sound,
                            CallbackInfoReturnable<net.minecraft.client.sounds.SoundEngine.PlayResult> result) {
        var esp = ModuleManager.soundESP;
        if (esp == null || !esp.isEnabled() || sound.isRelative()
                || result.getReturnValue() != net.minecraft.client.sounds.SoundEngine.PlayResult.STARTED) return;
        var client = net.minecraft.client.Minecraft.getInstance();
        double x = sound.getX(), y = sound.getY(), z = sound.getZ();
        String name = sound.getIdentifier().getPath();
        client.execute(() -> {
            if (client.level != null && esp.isEnabled()) esp.add(x, y, z, name);
        });
    }
}
