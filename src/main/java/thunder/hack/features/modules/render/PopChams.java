package thunder.hack.features.modules.render;

import com.mojang.blaze3d.vertex.PoseStack;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.world.phys.AABB;
import thunder.hack.events.impl.TotemPopEvent;
import thunder.hack.features.modules.Module;
import thunder.hack.setting.Setting;
import thunder.hack.setting.impl.ColorSetting;
import thunder.hack.utility.render.Render3DEngine;
import java.util.concurrent.ConcurrentLinkedQueue;

public class PopChams extends Module {
    public PopChams() { super("PopChams", Category.RENDER); }
    private final Setting<ColorSetting> color = new Setting<>("Color", new ColorSetting(0x8800FF00));
    private final Setting<Integer> ySpeed = new Setting<>("YSpeed", 0, -10, 10);
    private final Setting<Integer> duration = new Setting<>("DurationMs", 900, 100, 4000);
    private record Ghost(AABB box, long start) {}
    private final ConcurrentLinkedQueue<Ghost> ghosts = new ConcurrentLinkedQueue<>();
    @EventHandler public void pop(TotemPopEvent e) {
        ghosts.add(new Ghost(e.getEntity().getBoundingBox(), System.nanoTime()));
    }
    public void onRender3D(PoseStack pose) {
        long now = System.nanoTime();
        ghosts.removeIf(g -> now - g.start >= duration.getValue() * 1000000L);
        for (Ghost g : ghosts) {
            float t = Math.max(0, (now-g.start)/1000000f/duration.getValue());
            var box = g.box.move(0, ySpeed.getValue()*t/5, 0);
            var ink = color.getValue().withAlpha(Math.round(color.getValue().getAlpha()*(1-t))).getColorObject();
            Render3DEngine.drawFilledBox(pose, box, ink);
            Render3DEngine.drawBoxOutline(box, ink, 1);
        }
    }
    public void onLogout() { ghosts.clear(); }
    public void onDisable() { ghosts.clear(); }
}
