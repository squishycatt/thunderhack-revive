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
import thunder.hack.features.cmd.Command;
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
        if (ModuleManager.unHook.isEnabled() && message.equals(String.valueOf(ModuleManager.unHook.code))) {
            ModuleManager.unHook.disable();
            ci.cancel();
            return;
        }

        int length = Managers.COMMAND.prefixLength(message);
        if (length == 0) return;
        ci.cancel();
        if (Module.fullNullCheck()) return;
        String input = message.substring(length).strip();
        try {
            Managers.COMMAND.getDispatcher().execute(input.isEmpty() ? "help" : input, Managers.COMMAND.getSource());
        } catch (CommandSyntaxException error) {
            Command.sendMessage(error.getRawMessage().getString() + " · .help");
        } catch (RuntimeException error) {
            Command.sendMessage("Command failed · .help");
            com.mojang.logging.LogUtils.getLogger().warn("ThunderHack command failed", error);
        }
    }

    @org.spongepowered.asm.mixin.injection.ModifyVariable(method="handleSystemChat", at=@At("HEAD"), argsOnly=true)
    private net.minecraft.network.protocol.game.ClientboundSystemChatPacket thunderhack$hideChatNames(net.minecraft.network.protocol.game.ClientboundSystemChatPacket packet) {
        if (!ModuleManager.media.isEnabled() || !thunder.hack.features.modules.client.Media.nickProtect.getValue() || Minecraft.getInstance().getConnection() == null) return packet;
        String original = packet.content().getString();
        String filtered = original;
        for (var player : Minecraft.getInstance().getConnection().getOnlinePlayers()) {
            String name = player.getProfile().name();
            if (name != null && !name.isEmpty()) filtered = filtered.replace(name, "Protected");
        }
        return filtered.equals(original) ? packet : new net.minecraft.network.protocol.game.ClientboundSystemChatPacket(net.minecraft.network.chat.Component.literal(filtered), packet.overlay());
    }
}
