package thunder.hack.features.modules.render;

import net.minecraft.ChatFormatting;
import net.minecraft.world.entity.player.Player;
import thunder.hack.features.modules.Module;
import thunder.hack.utility.render.Render3DEngine;
import thunder.hack.setting.Setting;
import java.awt.Color;
import com.mojang.blaze3d.vertex.PoseStack;

public class NameTags extends Module {
    public NameTags() { super("NameTags", Category.RENDER); }
    private final Setting<Boolean> ping = new Setting<>("Ping", true);
    private final Setting<Boolean> health = new Setting<>("Health", true);
    public static int getEntityPing(Player p) {
        var info = mc.getConnection() == null ? null : mc.getConnection().getPlayerInfo(p.getUUID());
        return info == null ? 0 : info.getLatency();
    }
    public String getHealthColor(float hp) {
        return (hp > 15 ? ChatFormatting.GREEN : hp > 7 ? ChatFormatting.YELLOW : ChatFormatting.RED).toString();
    }
    @Override public void onRender3D(PoseStack stack) {
        for (var player : mc.level.players()) {
            if (player == mc.player || player.isRemoved()) continue;
            float hp = player.getHealth()+player.getAbsorptionAmount();
            String label = player.getName().getString();
            if (ping.getValue()) label += " " + getEntityPing(player) + "ms";
            if (health.getValue()) label += " " + getHealthColor(hp) + Math.round(hp);
            Render3DEngine.drawTextIn3D(label, player.getEyePosition(), 0, .55, 0, Color.WHITE);
        }
    }
}
