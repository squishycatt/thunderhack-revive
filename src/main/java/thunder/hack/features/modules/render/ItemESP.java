package thunder.hack.features.modules.render;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.joml.Matrix4f;
import org.joml.Vector4d;
import thunder.hack.gui.font.FontRenderers;
import thunder.hack.features.modules.Module;
import thunder.hack.features.modules.client.HudEditor;
import thunder.hack.setting.Setting;
import thunder.hack.setting.impl.ColorSetting;
import thunder.hack.utility.render.Render2DEngine;
import thunder.hack.utility.render.Render3DEngine;

import java.awt.*;

public class ItemESP extends Module {
    public ItemESP() {
        super("ItemESP", Category.RENDER);
    }

    private final Setting<Boolean> shadow = new Setting<>("Shadow", true);
    private final Setting<ColorSetting> scolor = new Setting<>("ShadowColor", new ColorSetting(new Color(0x000000).getRGB()));
    private final Setting<ColorSetting> tcolor = new Setting<>("TextColor", new ColorSetting(new Color(-1).getRGB()));

    private final Setting<ESPMode> espMode = new Setting<>("Mode", ESPMode.Rect);

    private final Setting<Float> radius = new Setting<>("Radius", 1f, 0.1f, 5f, v -> espMode.getValue() == ESPMode.Circle);
    private final Setting<Boolean> useHudColor = new Setting<>("UseHudColor", true, v -> espMode.getValue() == ESPMode.Circle);
    private final Setting<Integer> cOffset = new Setting<>("ColorOffset", 2, 1, 50, v -> espMode.getValue() == ESPMode.Circle && useHudColor.getValue());
    private final Setting<ColorSetting> circleColor = new Setting<>("CircleColor", new ColorSetting(new Color(-1).getRGB()), v -> espMode.getValue() == ESPMode.Circle && !useHudColor.getValue());
    private final Setting<Integer> cPoints = new Setting<>("CirclePoints", 12, 3, 32, v -> espMode.getValue() == ESPMode.Circle);
    private final Setting<Float> range = new Setting<>("Range", 128f, 4f, 512f);
    private final Setting<Float> boxScale = new Setting<>("BoxScale", 1f, 0.5f, 3f, v -> espMode.getValue() == ESPMode.Rect);
    private final Setting<Boolean> showCount = new Setting<>("ShowCount", false);
    private final Setting<Boolean> showDistance = new Setting<>("ShowDistance", false);
    private final Setting<Integer> shadowSize = new Setting<>("ShadowSize", 14, 1, 30, v -> shadow.getValue());

    public void onRender2D(GuiGraphicsExtractor context) {
        for (Entity ent : mc.level.entitiesForRendering()) {
            if (!(ent instanceof ItemEntity)) continue;
            if (mc.player.distanceToSqr(ent) > range.getValue() * range.getValue()) continue;
            Vec3[] vectors = getPoints(ent);

            Vector4d position = null;
            for (Vec3 vector : vectors) {
                vector = Render3DEngine.worldSpaceToScreenSpace(new Vec3(vector.x, vector.y, vector.z));
                if (vector.z > 0 && vector.z < 1) {
                    if (position == null)
                        position = new Vector4d(vector.x, vector.y, vector.z, 0);
                    position.x = Math.min(vector.x, position.x);
                    position.y = Math.min(vector.y, position.y);
                    position.z = Math.max(vector.x, position.z);
                    position.w = Math.max(vector.y, position.w);
                }
            }

            if (position != null) {
                float posX = (float) position.x;
                float posY = (float) position.y;
                float endPosX = (float) position.z;

                float diff = (endPosX - posX) / 2f;
                String name = ent.getDisplayName().getString();
                int count = ((ItemEntity) ent).getItem().getCount();
                if (showCount.getValue() && count > 1) name += " x" + count;
                if (showDistance.getValue()) name += " " + Math.round(mc.player.distanceTo(ent)) + "m";
                float textWidth = (FontRenderers.sf_bold_mini.getStringWidth(name) * 1);
                float tagX = (posX + diff - textWidth / 2f) * 1;

                if (espMode.is(ESPMode.Rect))
                    drawRect(context.pose(), posX, posY, endPosX, (float) position.w);

                if (shadow.getValue())
                    Render2DEngine.drawBlurredShadow(context.pose(), tagX - 2, posY - 13, FontRenderers.sf_bold_mini.getStringWidth(name) + 4, 10, shadowSize.getValue(), scolor.getValue().getColorObject());

                FontRenderers.sf_bold_mini.drawString(context.pose(), name, tagX, (float) posY - 10, tcolor.getValue().getColor());
            }
        }

    }

    public void onRender3D(PoseStack stack) {
        if (espMode.getValue() == ESPMode.Circle)
            for (Entity ent : mc.level.entitiesForRendering())
                if (ent instanceof ItemEntity && mc.player.distanceToSqr(ent) <= range.getValue() * range.getValue())
                    Render3DEngine.drawCircle3D(stack, ent, radius.getValue(), circleColor.getValue().getColor(), cPoints.getValue(), useHudColor.getValue(), cOffset.getValue());
    }

    private void drawRect(org.joml.Matrix3x2fc stack, float posX, float posY, float endPosX, float endPosY) {
        Color black = Color.BLACK;
        Render2DEngine.setRectPoints(stack, posX - 1F, posY, (posX + 0.5f), endPosY + 0.5f, black, black, black, black);
        Render2DEngine.setRectPoints(stack, posX - 1F, (posY - 0.5f), endPosX + 0.5f, posY + 1f, black, black, black, black);
        Render2DEngine.setRectPoints(stack, endPosX - 1f, posY, endPosX + 0.5f, endPosY + 0.5f, black, black, black, black);
        Render2DEngine.setRectPoints(stack, posX - 1, endPosY - 1f, endPosX + 0.5f, endPosY + 0.5f, black, black, black, black);
        Render2DEngine.setRectPoints(stack, posX - 0.5f, posY, posX, endPosY, HudEditor.getColor(270), HudEditor.getColor(0), HudEditor.getColor(0), HudEditor.getColor(270));
        Render2DEngine.setRectPoints(stack, posX, endPosY - 0.5f, endPosX, endPosY, HudEditor.getColor(0), HudEditor.getColor(180), HudEditor.getColor(180), HudEditor.getColor(0));
        Render2DEngine.setRectPoints(stack, posX - 0.5f, posY, endPosX, (posY + 0.5f), HudEditor.getColor(180), HudEditor.getColor(90), HudEditor.getColor(90), HudEditor.getColor(180));
        Render2DEngine.setRectPoints(stack, endPosX - 0.5f, posY, endPosX, endPosY, HudEditor.getColor(90), HudEditor.getColor(270), HudEditor.getColor(270), HudEditor.getColor(90));
    }

    @NotNull
    private Vec3[] getPoints(Entity ent) {
        AABB axisAlignedBB = getBox(ent);
        if (espMode.getValue() == ESPMode.Rect && boxScale.getValue() != 1f) {
            double scale = boxScale.getValue();
            Vec3 center = axisAlignedBB.getCenter();
            double x = axisAlignedBB.getXsize() * scale / 2.0;
            double y = axisAlignedBB.getYsize() * scale / 2.0;
            double z = axisAlignedBB.getZsize() * scale / 2.0;
            axisAlignedBB = new AABB(center.x - x, center.y - y, center.z - z, center.x + x, center.y + y, center.z + z);
        }
        Vec3[] vectors = new Vec3[]{new Vec3(axisAlignedBB.minX, axisAlignedBB.minY, axisAlignedBB.minZ), new Vec3(axisAlignedBB.minX, axisAlignedBB.maxY, axisAlignedBB.minZ), new Vec3(axisAlignedBB.maxX, axisAlignedBB.minY, axisAlignedBB.minZ), new Vec3(axisAlignedBB.maxX, axisAlignedBB.maxY, axisAlignedBB.minZ), new Vec3(axisAlignedBB.minX, axisAlignedBB.minY, axisAlignedBB.maxZ), new Vec3(axisAlignedBB.minX, axisAlignedBB.maxY, axisAlignedBB.maxZ), new Vec3(axisAlignedBB.maxX, axisAlignedBB.minY, axisAlignedBB.maxZ), new Vec3(axisAlignedBB.maxX, axisAlignedBB.maxY, axisAlignedBB.maxZ)};
        return vectors;
    }

    @NotNull
    private static AABB getBox(Entity ent) {
        double x = ent.xo + (ent.getX() - ent.xo) * Render3DEngine.getTickDelta();
        double y = ent.yo + (ent.getY() - ent.yo) * Render3DEngine.getTickDelta();
        double z = ent.zo + (ent.getZ() - ent.zo) * Render3DEngine.getTickDelta();
        AABB axisAlignedBB2 = ent.getBoundingBox();
        AABB axisAlignedBB = new AABB(axisAlignedBB2.minX - ent.getX() + x - 0.05, axisAlignedBB2.minY - ent.getY() + y, axisAlignedBB2.minZ - ent.getZ() + z - 0.05, axisAlignedBB2.maxX - ent.getX() + x + 0.05, axisAlignedBB2.maxY - ent.getY() + y + 0.15, axisAlignedBB2.maxZ - ent.getZ() + z + 0.05);
        return axisAlignedBB;
    }

    private enum ESPMode {
        Rect, Circle, None
    }
}
