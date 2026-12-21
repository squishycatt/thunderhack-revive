package thunder.hack.injection;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.mojang.brigadier.CommandDispatcher;
import com.mojang.brigadier.StringReader;
import net.minecraft.client.gui.components.CommandSuggestions;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Redirect;
import thunder.hack.core.Managers;

@Mixin(CommandSuggestions.class)
abstract class MixinCommandSuggestions {
    @Shadow @Final private EditBox input;
    @Shadow @Final private Screen screen;

    @Unique
    private int thunderhack$prefixLength() {
        return screen instanceof ChatScreen ? Managers.COMMAND.prefixLength(input.getValue()) : 0;
    }

    @Redirect(method = "updateCommandInfo", at = @At(value = "INVOKE",
            target = "Lcom/mojang/brigadier/StringReader;peek()C"))
    private char thunderhack$chatPrefix(StringReader reader) {
        int length = thunderhack$prefixLength();
        if (length == 0) return reader.peek();
        // Vanilla skips one more character before parsing the command.
        reader.setCursor(length - 1);
        return '/';
    }

    @ModifyExpressionValue(method = {"updateCommandInfo", "fillNodeUsage"}, at = @At(value = "INVOKE",
            target = "Lnet/minecraft/client/multiplayer/ClientPacketListener;getCommands()Lcom/mojang/brigadier/CommandDispatcher;"))
    private CommandDispatcher<?> thunderhack$dispatcher(CommandDispatcher<?> vanilla) {
        return thunderhack$prefixLength() > 0 ? Managers.COMMAND.getDispatcher() : vanilla;
    }
}
