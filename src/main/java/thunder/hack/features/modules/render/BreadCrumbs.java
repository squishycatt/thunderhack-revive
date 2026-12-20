package thunder.hack.features.modules.render;

import com.mojang.blaze3d.vertex.PoseStack;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.world.phys.Vec3;
import thunder.hack.events.impl.EventPostSync;
import thunder.hack.features.modules.Module;
import thunder.hack.features.modules.client.HudEditor;
import thunder.hack.setting.Setting;
import thunder.hack.setting.impl.ColorSetting;
import thunder.hack.utility.render.Render2DEngine;
import thunder.hack.utility.render.Render3DEngine;

import java.awt.*;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

public class BreadCrumbs extends Module {
    public BreadCrumbs() {
        super("BreadCrumbs", Category.RENDER);
    }

    private final Setting<Boolean> throughWalls = new Setting<>("ThroughWalls", true);
    private final Setting<Integer> limit = new Setting<>("ListLimit", 1000, 10, 99999);
    private final List<Vec3> positions = new CopyOnWriteArrayList<>();
    private final Setting<Mode> lmode = new Setting<>("ColorMode", Mode.Sync);
    private final Setting<ColorSetting> color = new Setting<>("Color", new ColorSetting(3649978), v -> lmode.getValue() == Mode.Custom);

    private enum Mode {
        Custom, Sync
    }

    public void onRender3D(PoseStack stack) {
        for (int i = 1; i < positions.size(); i++) {
            Color c = lmode.getValue() == Mode.Sync ? HudEditor.getColor(i) : color.getValue().getColorObject();
            if (i < 10) c = Render2DEngine.injectAlpha(c, (int) (c.getAlpha() * (i / 10f)));
            Render3DEngine.drawLine(positions.get(i - 1), positions.get(i), c, 1, throughWalls.getValue());
        }
    }

    @EventHandler
    public void postSync(EventPostSync e) {
        if (positions.size() > limit.getValue()) positions.remove(0);
        positions.add(new Vec3(mc.player.getX(), mc.player.getBoundingBox().minY, mc.player.getZ()));
    }

    @Override
    public void onDisable() {
        positions.clear();
    }
}
