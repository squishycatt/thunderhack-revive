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
    private enum RenderMode { Chams, TexturedChams, Box }
    private final Setting<RenderMode> renderMode = new Setting<>("RenderMode", RenderMode.TexturedChams);
    private final Setting<ColorSetting> color = new Setting<>("Color", new ColorSetting(0x8800FF00));
    private final Setting<Boolean> notifications = new Setting<>("Notifications", true);
    private final Setting<Boolean> ignoreBots = new Setting<>("IgnoreBots", true);
    private record Spot(String name, AABB box, net.minecraft.world.entity.player.Player player, net.minecraft.client.renderer.entity.state.AvatarRenderState state) {}
    private final Map<UUID, Spot> seen = new HashMap<>(), left = new LinkedHashMap<>();
    public void onUpdate() {
        if (mc.getConnection() == null) return;
        for (var player : mc.level.players()) {
            if (player == mc.player || ignoreBots.getValue() && thunder.hack.features.modules.combat.AntiBot.bots.contains(player)) continue;
            var id = player.getUUID();
            if (mc.getConnection().getPlayerInfo(id) == null) continue;
            var spot = new Spot(player.getName().getString(), player.getBoundingBox(), player, null);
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
                    var state = mc.getEntityRenderDispatcher().extractEntity(spot.player, Render3DEngine.getTickDelta());
                    if (state instanceof net.minecraft.client.renderer.entity.state.AvatarRenderState avatar) {
                        avatar.nameTag = null; avatar.scoreText = null;
                        spot = new Spot(spot.name, spot.box, null, avatar);
                    }
                    left.put(id, spot);
                    if (left.size() > 128) {
                        Iterator<Map.Entry<UUID, Spot>> iterator = left.entrySet().iterator();
                        if (iterator.hasNext()) {
                            iterator.next();
                            iterator.remove();
                        }
                    }
                    if (notifications.getValue()) sendMessage(spot.name + " logged out at " + spot.box.getCenter());
                }
            });
        }
    }
    public void onRender3D(PoseStack pose) {
        for (Spot spot : left.values()) {
            var ink = color.getValue().getColorObject();
            if (renderMode.is(RenderMode.Box) || spot.state == null) Render3DEngine.drawBoxOutline(spot.box, ink, 2);
            else Render3DEngine.queueGhost(new Render3DEngine.GhostModel(spot.state, (spot.box.minX + spot.box.maxX) / 2, spot.box.minY, (spot.box.minZ + spot.box.maxZ) / 2, ink.getRGB(), renderMode.is(RenderMode.TexturedChams)));
            Render3DEngine.drawTextIn3D(spot.name, spot.box.getCenter(), 0, 1.3, 0, ink);
        }
    }
    public void onDisable() { seen.clear(); left.clear(); }
    public void onLogout() { onDisable(); }
}
