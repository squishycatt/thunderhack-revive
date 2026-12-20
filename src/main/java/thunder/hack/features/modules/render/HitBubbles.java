package thunder.hack.features.modules.render;

import thunder.hack.utility.render.WorldBatch;
import com.google.common.collect.Lists;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.world.phys.Vec3;
import thunder.hack.core.Managers;
import thunder.hack.core.manager.client.ModuleManager;
import thunder.hack.events.impl.EventAttack;
import thunder.hack.injection.accesors.IClientPlayerEntity;
import thunder.hack.features.modules.Module;
import thunder.hack.setting.Setting;
import thunder.hack.utility.Timer;

import java.util.ArrayList;

import thunder.hack.utility.render.Render2DEngine;
import thunder.hack.features.modules.client.HudEditor;
import thunder.hack.utility.render.TextureStorage;

public class HitBubbles extends Module {
    public HitBubbles() {
        super("HitBubbles", Category.RENDER);
    }

    public final Setting<Integer> lifeTime = new Setting<>("LifeTime", 30, 1, 150);

    private final ArrayList<HitBubble> bubbles = new ArrayList<>();

    @EventHandler
    public void onHit(EventAttack e) {
        Vec3 point = Managers.PLAYER.getRtxPoint(((IClientPlayerEntity) mc.player).getLastYaw(), ((IClientPlayerEntity) mc.player).getLastPitch(), ModuleManager.aura.attackRange.getValue());
        if (point != null && !e.isPre())
            bubbles.add(new HitBubble((float) point.x, (float) point.y, (float) point.z, -((IClientPlayerEntity) mc.player).getLastYaw(), ((IClientPlayerEntity) mc.player).getLastPitch(), new Timer()));
    }

    public void onRender3D(PoseStack matrixStack) {
        ArrayList<HitBubble> bubblesCopy = Lists.newArrayList(bubbles);
        bubblesCopy.forEach(b -> {
            matrixStack.pushPose();
            matrixStack.translate(b.x - mc.gameRenderer.mainCamera().position().x(), b.y - mc.gameRenderer.mainCamera().position().y(), b.z - mc.gameRenderer.mainCamera().position().z());
            matrixStack.mulPose(Axis.YP.rotationDegrees(b.yaw));
            matrixStack.mulPose(Axis.XP.rotationDegrees(b.pitch));
            float age = Math.min(1f, b.life.getPassedTimeMs() / (lifeTime.getValue() * 50f));
            matrixStack.mulPose(Axis.ZP.rotationDegrees(-b.life.getPassedTimeMs() / 4f));
            WorldBatch.sprite(matrixStack, TextureStorage.bubble, age, Render2DEngine.applyOpacity(HudEditor.getColor(0), 1f - age).getRGB());
            matrixStack.popPose();
        });
        bubbles.removeIf(b -> b.life.passedMs(lifeTime.getValue() * 50));
    }

    public record HitBubble(float x, float y, float z, float yaw, float pitch, Timer life) {
    }
}
