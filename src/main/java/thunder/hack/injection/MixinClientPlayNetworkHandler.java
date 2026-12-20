package thunder.hack.injection;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import org.jetbrains.annotations.NotNull;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import thunder.hack.ThunderHack;
import thunder.hack.core.Managers;
import thunder.hack.core.manager.client.ModuleManager;
import thunder.hack.features.modules.Module;

@Mixin(ClientPacketListener.class)
public class MixinClientPlayNetworkHandler {
    @WrapMethod(method = "handleMovePlayer")
    private void thunderhack$preserveCamera(ClientboundPlayerPositionPacket packet, Operation<Void> original) {
        var client = Minecraft.getInstance();
        if (!client.isSameThread() || client.player == null || !ModuleManager.noServerRotate.isEnabled()) {
            original.call(packet);
            return;
        }
        var player = client.player;
        float yaw = player.getYRot();
        float pitch = player.getXRot();
        original.call(packet);
        if (client.player == player) {
            player.setYRot(yaw);
            player.setXRot(pitch);
            player.yRotO = yaw;
            player.xRotO = pitch;
        }
    }

    @Inject(method = "sendChat", at = @At("HEAD"), cancellable = true)
    private void sendChatMessageHook(@NotNull String message, CallbackInfo ci) {

        if(Module.fullNullCheck()) return;
        if (message.startsWith(Managers.COMMAND.getPrefix())) {
            try {
                Managers.COMMAND.getDispatcher().execute(
                        message.substring(Managers.COMMAND.getPrefix().length()),
                        Managers.COMMAND.getSource()
                );
            } catch (CommandSyntaxException ignored) {}

            ci.cancel();
        }
    }
}
