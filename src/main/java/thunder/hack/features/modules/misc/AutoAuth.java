package thunder.hack.features.modules.misc;

import meteordevelopment.orbit.EventHandler;
import net.minecraft.client.multiplayer.ClientPacketListener;
import net.minecraft.network.protocol.game.ClientboundSystemChatPacket;
import thunder.hack.events.impl.PacketEvent;
import thunder.hack.features.modules.Module;
import thunder.hack.setting.Setting;

import java.util.regex.Pattern;

public final class AutoAuth extends Module {
    private static final Pattern REGISTER = Pattern.compile("(?i)(?:^|\\s)/(reg|register)\\s+<[^>]+>\\s+<[^>]+>");
    private static final Pattern LOGIN = Pattern.compile("(?i)(?:^|\\s)/(l|login)\\s+<[^>]+>");
    private static final Pattern PASSWORD = Pattern.compile("[!-~]{1,64}");

    private final Setting<Boolean> register = new Setting<>("Register", false);
    private ClientPacketListener lastConnection;
    private boolean sentRegistration;
    private boolean sentLogin;

    public AutoAuth() {
        super("AutoAuth", Category.MISC);
    }

    @EventHandler
    public void onPacketReceive(PacketEvent.Receive event) {
        if (!(event.getPacket() instanceof ClientboundSystemChatPacket packet) || packet.overlay()) return;
        var connection = mc.getConnection();
        if (connection == null) return;
        String prompt = packet.content().getString();
        if (mc.isSameThread()) {
            respond(connection, prompt);
        } else {
            mc.execute(() -> respond(connection, prompt));
        }
    }

    private void respond(ClientPacketListener connection, String prompt) {
        if (!isEnabled() || connection != mc.getConnection()) return;

        // Imported module configs cannot redirect credentials to a different server.
        String address = System.getenv("THUNDERHACK_AUTH_SERVER");
        String password = System.getenv("THUNDERHACK_AUTH_PASSWORD");
        var server = connection.getServerData();
        if (address == null || address.isBlank() || password == null || !PASSWORD.matcher(password).matches()
                || server == null || !address.strip().equalsIgnoreCase(server.ip)) return;

        if (lastConnection != connection) {
            lastConnection = connection;
            sentRegistration = false;
            sentLogin = false;
        }
        var registration = REGISTER.matcher(prompt);
        if (registration.find()) {
            if (register.getValue() && !sentRegistration) {
                sentRegistration = true;
                connection.sendCommand(registration.group(1).toLowerCase(java.util.Locale.ROOT) + " " + password + " " + password);
            }
            return;
        }
        var login = LOGIN.matcher(prompt);
        if (!sentLogin && login.find()) {
            sentLogin = true;
            connection.sendCommand(login.group(1).toLowerCase(java.util.Locale.ROOT) + " " + password);
        }
    }

    @Override
    public void onLogout() {
        lastConnection = null;
    }
}
