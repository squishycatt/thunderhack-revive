package thunder.hack.features.cmd.impl;

import com.mojang.authlib.GameProfile;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.builder.LiteralArgumentBuilder;
import net.minecraft.client.User;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.UUIDUtil;
import thunder.hack.features.cmd.Command;

import java.util.Optional;

import static thunder.hack.features.modules.client.ClientSettings.isRu;

public final class LoginCommand extends Command {
    public record OfflineProfile(User user, GameProfile profile) {
        private static volatile OfflineProfile selected;

        public static OfflineProfile current() {
            return selected;
        }
    }

    public LoginCommand() {
        super("login");
    }

    @Override
    public void executeBuild(LiteralArgumentBuilder<SharedSuggestionProvider> builder) {
        builder.executes(context -> {
            sendMessage(".login <nickname> · .login restore");
            return 1;
        });
        builder.then(literal("restore").executes(context -> {
            OfflineProfile.selected = null;
            sendMessage(isRu() ? "Восстановлен профиль лаунчера" : "Launcher profile restored");
            return 1;
        }));
        builder.then(arg("name", StringArgumentType.word()).executes(context -> {
            String name = StringArgumentType.getString(context, "name");
            if (!name.matches("[A-Za-z0-9_]{1,16}")) {
                sendMessage(isRu() ? "Неверный ник" : "Invalid nickname");
                return 0;
            }
            var profile = UUIDUtil.createOfflineProfile(name);
            var user = new User(name, profile.id(), "", Optional.empty(), Optional.empty());
            OfflineProfile.selected = new OfflineProfile(user, profile);
            sendMessage((isRu() ? "Офлайн-профиль для следующего входа: " : "Offline profile for the next connection: ") + name);
            return 1;
        }));
    }
}
