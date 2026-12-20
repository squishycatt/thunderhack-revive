package thunder.hack.features.modules.render;

import com.mojang.blaze3d.vertex.PoseStack;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.network.protocol.game.ClientboundPlayerInfoRemovePacket;
import net.minecraft.world.phys.AABB;
import thunder.hack.events.impl.PacketEvent;
import thunder.hack.features.modules.Module;
import thunder.hack.setting.Setting;
import thunder.hack.setting.impl.ColorSetting;
import thunder.hack.utility.render.Render3DEngine;
import java.util.*;

public class LogoutSpots extends Module {
    public LogoutSpots() { super("LogoutSpots", Category.RENDER); }
    private final Setting<ColorSetting> color = new Setting<>("Color", new ColorSetting(0x8800FF00));
    private final Setting<Boolean> notifications = new Setting<>("Notifications", true);
    private record Spot(String name, AABB box) {}
    private final Map<UUID, Spot> seen = new HashMap<>(), left = new HashMap<>();
    public void onUpdate() {
        for (var player : mc.level.players()) {
            if (player == mc.player) continue;
            var id = player.getUUID();
            if (mc.getConnection().getPlayerInfo(id) == null) continue;
            var spot = new Spot(player.getName().getString(), player.getBoundingBox());
            seen.put(id, spot);
            if (left.remove(id) != null && notifications.getValue()) sendMessage(spot.name + " returned");
        }
    }
    @EventHandler public void removed(PacketEvent.Receive e) {
        if (e.getPacket() instanceof ClientboundPlayerInfoRemovePacket packet) {
            var level = mc.level;
            mc.execute(() -> {
                if (!isEnabled() || mc.level != level) return;
                for (var id : packet.profileIds()) {
                    Spot spot = seen.remove(id);
                    if (spot == null) continue;
                    left.put(id, spot);
                    if (notifications.getValue()) sendMessage(spot.name + " logged out at " + spot.box.getCenter());
                }
            });
        }
    }
    public void onRender3D(PoseStack pose) {
        for (Spot spot : left.values()) {
            var ink = color.getValue().getColorObject();
            Render3DEngine.drawBoxOutline(spot.box, ink, 2);
            Render3DEngine.drawTextIn3D(spot.name, spot.box.getCenter(), 0, 1.3, 0, ink);
        }
    }
    public void onDisable() { seen.clear(); left.clear(); }
    public void onLogout() { onDisable(); }
}
