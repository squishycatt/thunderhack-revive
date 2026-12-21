package thunder.hack.features.modules.render;

import com.mojang.blaze3d.vertex.PoseStack;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import thunder.hack.events.impl.TotemPopEvent;
import thunder.hack.features.modules.Module;
import thunder.hack.setting.Setting;
import thunder.hack.setting.impl.ColorSetting;
import thunder.hack.utility.render.Render3DEngine;
import java.util.ArrayList;
import java.util.List;

public class PopChams extends Module {
    public PopChams() { super("PopChams", Category.RENDER); }
    public enum Mode { Simple, Textured }
    private final Setting<Mode> mode = new Setting<>("Mode", Mode.Textured);
    private final Setting<Boolean> secondLayer = new Setting<>("SecondLayer", true);
    private final Setting<ColorSetting> color = new Setting<>("Color", new ColorSetting(0x8800FF00));
    private final Setting<Integer> ySpeed = new Setting<>("YSpeed", 0, -10, 10);
    private final Setting<Integer> alphaSpeed = new Setting<>("AlphaSpeed", 5, 1, 100);
    private final Setting<Float> rotationSpeed = new Setting<>("RotationSpeed", .25f, 0f, 6f);
    private record Ghost(AvatarRenderState state, double x, double y, double z, float bodyRot, long start) {}
    private final List<Ghost> ghosts = new ArrayList<>();
    @EventHandler public void pop(TotemPopEvent e) {
        if (mc.level == null || e.getEntity() == mc.player) return;
        var player = e.getEntity();
        var state = mc.getEntityRenderDispatcher().extractEntity(player, Render3DEngine.getTickDelta());
        if (state instanceof AvatarRenderState avatar) {
            avatar.nameTag = null; avatar.scoreText = null;
            if (ghosts.size() >= 128) ghosts.remove(0);
            ghosts.add(new Ghost(avatar, player.getX(), player.getY(), player.getZ(), avatar.bodyRot, System.nanoTime()));
        }
    }
    public void onRender3D(PoseStack pose) {
        long now = System.nanoTime();
        ghosts.removeIf(g -> (now - g.start) / 50_000_000L * alphaSpeed.getValue() >= color.getValue().getAlpha());
        for (Ghost ghost : ghosts) {
            float ticks = (now - ghost.start) / 50_000_000f;
            int alpha = Math.max(0, color.getValue().getAlpha() - (int)(ticks * alphaSpeed.getValue()));
            var state = ghost.state;
            state.showHat = state.showJacket = state.showLeftPants = state.showRightPants = state.showLeftSleeve = state.showRightSleeve = secondLayer.getValue();
            state.bodyRot = ghost.bodyRot + ticks * rotationSpeed.getValue() * 18f;
            Render3DEngine.queueGhost(new Render3DEngine.GhostModel(state, ghost.x, ghost.y + ticks * ySpeed.getValue() / 50d, ghost.z, color.getValue().withAlpha(alpha).getColor(), mode.is(Mode.Textured)));
        }
    }
    public void onLogout() { ghosts.clear(); }
    public void onDisable() { ghosts.clear(); }
}
