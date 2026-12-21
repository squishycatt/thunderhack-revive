package thunder.hack.features.modules.render;

import thunder.hack.utility.render.WorldBatch;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import thunder.hack.features.modules.Module;
import thunder.hack.features.modules.client.HudEditor;
import thunder.hack.setting.Setting;
import thunder.hack.utility.ThunderUtility;
import thunder.hack.utility.Timer;
import thunder.hack.utility.render.Render2DEngine;
import thunder.hack.utility.render.TextureStorage;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.CopyOnWriteArrayList;

import static thunder.hack.utility.render.Render2DEngine.applyOpacity;

public class JumpCircle extends Module {
    public JumpCircle() {
        super("JumpCircle", Category.RENDER);
    }

    private final Setting<Mode> mode = new Setting<>("Mode", Mode.Default);
    private final Setting<Boolean> easeOut = new Setting<>("EaseOut", true);
    private final Setting<Float> rotateSpeed = new Setting<>("RotateSpeed", 2f, 0.5f, 5f);
    private final Setting<Float> circleScale = new Setting<>("CircleScale", 1f, 0.5f, 5f);
    private final Setting<Boolean> onlySelf = new Setting<>("OnlySelf", false);
    private final List<Circle> circles = new ArrayList<>();
    private final List<Player> cache = new CopyOnWriteArrayList<>();
    private Identifier custom;
    private boolean customAttempted;

    @Override
    public void onEnable() {
        custom = null;
        customAttempted = false;
    }

    @Override
    public void onDisable() {
        circles.clear();
        cache.clear();
    }

    @Override
    public void onLogout() {
        onDisable();
    }

    @Override
    public void onUpdate() {
        if (mode.is(Mode.Custom) && !customAttempted) {
            customAttempted = true;
            custom = null;
            try {
                custom = ThunderUtility.getCustomImg("circle");
            } catch (Exception e) {
                sendMessage("Could not load a custom circle. Using the default texture.");
            }
        } else if (mode.not(Mode.Custom)) {
            customAttempted = false;
        }

        cache.removeIf(Player::isRemoved);
        for (Player pl : mc.level.players())
            if (!cache.contains(pl) && pl.onGround() && (mc.player == pl || !onlySelf.getValue()))
                cache.add(pl);

        cache.forEach(pl -> {
            if (pl != null && !pl.onGround()) {
                circles.add(new Circle(new Vec3(pl.getX(), (int) Math.floor(pl.getY()) + 0.001f, pl.getZ()), new Timer()));
                cache.remove(pl);
            }
        });

        circles.removeIf(c -> c.timer.passedMs(easeOut.getValue() ? 5000 : 6000));
    }

    public void onRender3D(PoseStack stack) {
        var texture = switch (mode.getValue()) {
            case Portal -> TextureStorage.bubble;
            case Default -> TextureStorage.default_circle;
            case Custom -> Objects.requireNonNullElse(custom, TextureStorage.default_circle);
        };
        WorldBatch buffer = WorldBatch.quads(texture);

        for (Circle c : circles) {
            float colorAnim = (float) (c.timer.getPassedTimeMs()) / 6000f;
            float sizeAnim = circleScale.getValue() - (float) Math.pow(1 - ((c.timer.getPassedTimeMs() * (easeOut.getValue() ? 2f : 1f)) / 5000f), 4);

            stack.pushPose();
            stack.translate(c.pos().x - mc.gameRenderer.mainCamera().position().x(), c.pos().y - mc.gameRenderer.mainCamera().position().y(), c.pos().z - mc.gameRenderer.mainCamera().position().z());
            stack.mulPose(Axis.XP.rotationDegrees(90));
            stack.mulPose(Axis.ZP.rotationDegrees(sizeAnim * rotateSpeed.getValue() * 1000f));
            float scale = sizeAnim * 2f;
            Matrix4f matrix = stack.last().pose();

            buffer.addVertex(matrix, -sizeAnim, -sizeAnim + scale, 0).setUv(0, 1).setColor(applyOpacity(HudEditor.getColor(270), 1f - colorAnim).getRGB());
            buffer.addVertex(matrix, -sizeAnim + scale, -sizeAnim + scale, 0).setUv(1, 1).setColor(applyOpacity(HudEditor.getColor(0), 1f - colorAnim).getRGB());
            buffer.addVertex(matrix, -sizeAnim + scale, -sizeAnim, 0).setUv(1, 0).setColor(applyOpacity(HudEditor.getColor(180), 1f - colorAnim).getRGB());
            buffer.addVertex(matrix, -sizeAnim, -sizeAnim, 0).setUv(0, 0).setColor(applyOpacity(HudEditor.getColor(90), 1f - colorAnim).getRGB());

            stack.popPose();
        }

        buffer.finish();

    }

    public enum Mode {
        Default, Portal, Custom
    }

    public record Circle(Vec3 pos, Timer timer) {
    }
}
