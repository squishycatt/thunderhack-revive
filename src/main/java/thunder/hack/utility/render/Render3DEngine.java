package thunder.hack.utility.render;

import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.rendering.v1.FabricRenderState;
import net.fabricmc.fabric.api.client.rendering.v1.RenderStateDataKey;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelExtractionEvents;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelRenderEvents;
import net.minecraft.client.Camera;
import net.minecraft.client.renderer.gizmos.DrawableGizmoPrimitives;
import net.minecraft.core.Direction;
import net.minecraft.gizmos.*;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import org.joml.Vector3f;
import org.joml.Vector4f;
import thunder.hack.core.Managers;
import thunder.hack.features.modules.Module;
import thunder.hack.features.modules.client.ClientSettings;
import thunder.hack.features.modules.client.HudEditor;

import java.awt.Color;
import java.util.ArrayList;
import java.util.List;

import static thunder.hack.features.modules.Module.mc;

public final class Render3DEngine {
    public static final List<FillAction> FILLED_QUEUE = new ArrayList<>();
    public static final List<OutlineAction> OUTLINE_QUEUE = new ArrayList<>();
    public static final List<FadeAction> FADE_QUEUE = new ArrayList<>();
    public static final List<FillSideAction> FILLED_SIDE_QUEUE = new ArrayList<>();
    public static final List<OutlineSideAction> OUTLINE_SIDE_QUEUE = new ArrayList<>();

    private record Frame(DrawableGizmoPrimitives normal, DrawableGizmoPrimitives overlay, List<WorldBatch> batches, List<GhostModel> ghosts) {
        Frame() {
            this(new DrawableGizmoPrimitives(), new DrawableGizmoPrimitives(), new ArrayList<>(), new ArrayList<>());
        }
    }
    public record GhostModel(net.minecraft.client.renderer.entity.state.AvatarRenderState state, double x, double y, double z, int color, boolean textured) {}
    public static final ThreadLocal<GhostModel> RENDERING_GHOST = new ThreadLocal<>();
    public static void queueGhost(GhostModel ghost) { if (current != null) current.ghosts.add(ghost); }
    private static final RenderStateDataKey<Frame> FRAME = RenderStateDataKey.create(() -> "ThunderHack world overlays");
    private static Frame current;
    private static float prevCircleStep, circleStep;

    public static void register() {
        LevelExtractionEvents.END_EXTRACTION.register(context -> {
            if (Module.fullNullCheck()) return;
            Frame frame = new Frame();
            current = frame;
            try {

                PoseStack stack = new PoseStack();
                Managers.MODULE.onRender3D(stack);
                BlockAnimationUtility.onRender(stack);
                flush(frame.overlay);
                ((FabricRenderState) context.levelState()).setData(FRAME, frame);
            } finally {
                FILLED_QUEUE.clear();
                OUTLINE_QUEUE.clear();
                FILLED_SIDE_QUEUE.clear();
                OUTLINE_SIDE_QUEUE.clear();
                FADE_QUEUE.clear();
                current = null;
            }
        });
        LevelRenderEvents.COLLECT_SUBMITS.register(context -> {
            Frame frame = ((FabricRenderState) context.levelState()).getData(FRAME);
            if (frame == null) return;
            var collector = context.submitNodeCollector();
            var camera = context.levelState().cameraRenderState;
            frame.normal.submit(collector, camera, false);
            frame.overlay.submit(collector, camera, true);
            for (WorldBatch batch : frame.batches) batch.submit(collector, context.poseStack());
            for (GhostModel ghost : frame.ghosts) {
                RENDERING_GHOST.set(ghost);
                try {
                    var pos = camera.pos;
                    mc.getEntityRenderDispatcher().submit(ghost.state, camera, ghost.x - pos.x, ghost.y - pos.y, ghost.z - pos.z, context.poseStack(), collector);
                } finally { RENDERING_GHOST.remove(); }
            }
        });
    }

    static void queue(WorldBatch batch) {
        if (current != null) current.batches.add(batch);
    }

    private static void flush(DrawableGizmoPrimitives out) {
        for (FillAction a : FILLED_QUEUE)
            new CuboidGizmo(a.box, GizmoStyle.fill(a.color.getRGB()), false).emit(out, 1);
        for (OutlineAction a : OUTLINE_QUEUE)
            new CuboidGizmo(a.box, GizmoStyle.stroke(a.color.getRGB(), a.lineWidth), false).emit(out, 1);
        for (FillSideAction a : FILLED_SIDE_QUEUE)
            RectGizmo.fromCuboidFace(a.box.getMinPosition(), a.box.getMaxPosition(), a.side, GizmoStyle.fill(a.color.getRGB())).emit(out, 1);
        for (OutlineSideAction a : OUTLINE_SIDE_QUEUE)
            RectGizmo.fromCuboidFace(a.box.getMinPosition(), a.box.getMaxPosition(), a.side, GizmoStyle.stroke(a.color.getRGB(), a.lineWidth)).emit(out, 1);

        for (FadeAction a : FADE_QUEUE) {
            AABB b = a.box;
            double minY = b.minY;
            double ySize = b.getYsize();
            for (int i = 0; i < 12; i++) {
                AABB strip = new AABB(b.minX, minY + ySize * i / 12, b.minZ,
                        b.maxX, minY + ySize * (i + 1) / 12, b.maxZ);
                int c = Render2DEngine.interpolateColorC(a.color, a.color2, i / 11f).getRGB();
                for (Direction side : Direction.Plane.HORIZONTAL)
                    RectGizmo.fromCuboidFace(strip.getMinPosition(), strip.getMaxPosition(), side, GizmoStyle.fill(c)).emit(out, 1);
            }
            RectGizmo.fromCuboidFace(b.getMinPosition(), b.getMaxPosition(), Direction.DOWN, GizmoStyle.fill(a.color.getRGB())).emit(out, 1);
            RectGizmo.fromCuboidFace(b.getMinPosition(), b.getMaxPosition(), Direction.UP, GizmoStyle.fill(a.color2.getRGB())).emit(out, 1);
        }
    }

    public static void drawSideOutline(AABB box, Color color, float width, Direction side) {
        OUTLINE_SIDE_QUEUE.add(new OutlineSideAction(box, color, width, side));
    }
    public static void drawFilledSide(PoseStack stack, AABB box, Color color, Direction side) {
        FILLED_SIDE_QUEUE.add(new FillSideAction(box, color, side));
    }
    public static void drawFilledBox(PoseStack stack, AABB box, Color color) {
        FILLED_QUEUE.add(new FillAction(box, color));
    }

    public static void drawBoxOutline(AABB box, Color color, float width) {
        OUTLINE_QUEUE.add(new OutlineAction(box, color, width));
    }

    public static AABB interpolateBox(AABB from, AABB to, float delta) {
        return new AABB(from.getMinPosition().lerp(to.getMinPosition(), delta), from.getMaxPosition().lerp(to.getMaxPosition(), delta));
    }

    public static void drawTextIn3D(String text, Vec3 pos, double x, double y, double textOffset, Color color) {
        if (current != null) current.overlay.addText(pos.add(x + textOffset * 0.025, y - 0.1, 0), text, TextGizmo.Style.forColorAndCentered(color.getRGB()));
    }

    public static Vec3 worldSpaceToScreenSpace(Vec3 pos) {
        Camera camera = mc.gameRenderer.mainCamera();
        Vec3 local = pos.subtract(camera.position());
        Vector4f p = new Vector4f((float) local.x, (float) local.y, (float) local.z, 1f);
        camera.getViewRotationProjectionMatrix(new Matrix4f()).transform(p);
        if (p.w <= 0.0001f) return new Vec3(0, 0, -1);
        double scale = 2 * getScaleFactor();
        return new Vec3((1 + p.x / p.w) * mc.getWindow().getWidth() / scale,
                        (1 - p.y / p.w) * mc.getWindow().getHeight() / scale, p.z / p.w);
    }

    public static double getScaleFactor() {
        return ClientSettings.scaleFactorFix.getValue() ? ClientSettings.scaleFactorFixValue.getValue() : mc.getWindow().getGuiScale();
    }

    public static void drawLine(Vec3 start, Vec3 end, Color color, float width, boolean throughWalls) {
        if (current == null || start.equals(end)) return;
        (throughWalls ? current.overlay : current.normal).addLine(start, end, color.getRGB(), width);
    }

    public static void drawLine(Vec3 start, Vec3 end, Color color) {
        drawLine(start, end, color, 2, true);
    }

    public static void drawLineDebug(Vec3 start, Vec3 end, Color color) {
        drawLine(start, end, color, 1, true);
    }

    public static void drawHoleOutline(AABB box, Color color, float width) {
        OUTLINE_SIDE_QUEUE.add(new OutlineSideAction(box, color, width, Direction.DOWN));
        for (double x : new double[]{box.minX, box.maxX})
            for (double z : new double[]{box.minZ, box.maxZ})
                drawLine(new Vec3(x, box.minY, z), new Vec3(x, box.maxY, z), color, width, true);
    }

    public static void renderCrosses(AABB box, Color color, float width) {
        drawLine(new Vec3(box.maxX, box.minY, box.minZ), new Vec3(box.minX, box.minY, box.maxZ), color, width, true);
        drawLine(box.getMinPosition(), new Vec3(box.maxX, box.minY, box.maxZ), color, width, true);
    }

    public record TargetEspOptions(boolean useHudColors, Color color1, Color color2, float opacity,
                                   float scale, float speed, boolean reverse, float glow) {
        public static TargetEspOptions defaults() {
            return new TargetEspOptions(true, Color.WHITE, Color.WHITE, 1f, 1f, 1f, false, 1f);
        }
    }

    public static void drawTargetEsp(PoseStack stack, Entity target) {
        drawTargetEsp(stack, target, TargetEspOptions.defaults());
    }

    public static void drawTargetEsp(PoseStack stack, Entity target, TargetEspOptions options) {
        Vec3 base = target.getPosition(getTickDelta());
        double angle = System.currentTimeMillis() / 300.0 * options.speed();
        if (options.reverse()) angle = -angle;
        double radius = 0.5 * options.scale();
        float lineWidth = Math.max(0.5f, 3f * options.glow());

        for (int spiral = 0; spiral < 3; spiral++) {
            Vec3 previous = null;
            for (int i = 0; i <= 60; i++) {
                double a = angle + spiral * 2 * Math.PI / 3 + i * Math.PI / 30;
                Vec3 next = base.add(Math.cos(a) * radius, target.getBbHeight() - i * 0.024 * options.scale(), Math.sin(a) * radius);
                if (previous != null) {
                    Color color = options.useHudColors()
                            ? HudEditor.getColor(spiral * 120 + i)
                            : Render2DEngine.interpolateColorC(options.color1(), options.color2(),
                                    ((i / 60f) + spiral / 3f) % 1f);
                    int alpha = (int) ((255 - 4 * i) * options.opacity());
                    if (options.glow() > 1f)
                        drawLine(previous, next, Render2DEngine.injectAlpha(color, (int) (alpha * 0.35f)), lineWidth * 1.8f, true);
                    drawLine(previous, next, Render2DEngine.injectAlpha(color, alpha), lineWidth, true);
                }
                previous = next;
            }
        }
    }

    private static Vec3 worldPoint(PoseStack stack, double x, double y, double z) {
        Vector3f v = new Vector3f((float) x, (float) y, (float) z).mulPosition(stack.last().pose());
        return mc.gameRenderer.mainCamera().position().add(v.x, v.y, v.z);
    }

    public static void drawSphere(PoseStack stack, float radius, int slices, int stacks, int color) {
        Vec3[] last = new Vec3[slices + 1];
        Color line = new Color(color, true);
        for (int j = 0; j <= stacks; j++) {
            double b = Math.PI * j / stacks;
            for (int i = 0; i <= slices; i++) {
                double a = Math.PI * 2 * i / slices;
                Vec3 v = worldPoint(stack, radius * Math.cos(a) * Math.sin(b), radius * Math.cos(b), radius * Math.sin(a) * Math.sin(b));
                if (j > 0) drawLineDebug(last[i], v, line);
                if (i > 0) drawLineDebug(last[i - 1], v, line);
                last[i] = v;
            }
        }
    }

    public static void drawCylinder(PoseStack stack, float radius, float height, int slices, int stacks, int color) {
        Color line = new Color(color, true);
        for (int i = 0; i < slices; i++) {
            double a = Math.PI * 2 * i / slices, b = Math.PI * 2 * (i + 1) / slices;
            double x = radius * Math.cos(a), z = radius * Math.sin(a);
            drawLineDebug(worldPoint(stack, x, 0, z), worldPoint(stack, x, height, z), line);
            for (int j = 0; j <= stacks; j++) {
                double y = height * j / stacks;
                drawLineDebug(worldPoint(stack, x, y, z), worldPoint(stack, radius * Math.cos(b), y, radius * Math.sin(b)), line);
            }
        }
    }

    public static void drawCircle3D(PoseStack stack, Entity entity, float radius, int color, int points, boolean hud, int offset) {
        Vec3 base = entity.getPosition(getTickDelta());
        for (int i = 0; i < points; i++) {
            double a = 2 * Math.PI * i / points, b = 2 * Math.PI * (i + 1) / points;
            drawLineDebug(base.add(radius * Math.cos(a), 0, radius * Math.sin(a)),
                base.add(radius * Math.cos(b), 0, radius * Math.sin(b)), hud ? HudEditor.getColor(i * offset) : new Color(color, true));
        }
    }

    public static void drawOldTargetEsp(PoseStack stack, Entity target) {
        double cs = prevCircleStep + (circleStep - prevCircleStep) * getTickDelta();
        double prevSinAnim = absSinAnimation(cs - 0.45f);
        double sinAnim = absSinAnimation(cs);
        double x = target.xo + (target.getX() - target.xo) * getTickDelta() - mc.gameRenderer.mainCamera().position().x();
        double y = target.yo + (target.getY() - target.yo) * getTickDelta() - mc.gameRenderer.mainCamera().position().y() + prevSinAnim * target.getBbHeight();
        double z = target.zo + (target.getZ() - target.zo) * getTickDelta() - mc.gameRenderer.mainCamera().position().z();
        double nextY = target.yo + (target.getY() - target.yo) * getTickDelta() - mc.gameRenderer.mainCamera().position().y() + sinAnim * target.getBbHeight();
        stack.pushPose();
        WorldBatch bufferBuilder = WorldBatch.strip();

        float cos;
        float sin;
        for (int i = 0; i <= 30; i++) {
            cos = (float) (x + Math.cos(i * 6.28 / 30) * target.getBbWidth() * 0.8);
            sin = (float) (z + Math.sin(i * 6.28 / 30) * target.getBbWidth() * 0.8);
            bufferBuilder.addVertex(stack.last().pose(), cos, (float) nextY, sin).setColor(Render2DEngine.injectAlpha(HudEditor.getColor(i), 170).getRGB());
            bufferBuilder.addVertex(stack.last().pose(), cos, (float) y, sin).setColor(Render2DEngine.injectAlpha(HudEditor.getColor(i), 0).getRGB());
        }
        bufferBuilder.finish();
        stack.popPose();
    }

    public static void renderGhosts(int espLength, int factor, float shaking, float amplitude, Entity target) {
        Camera camera = mc.gameRenderer.mainCamera();

        double tPosX = Render2DEngine.interpolate(target.xo, target.getX(), Render3DEngine.getTickDelta()) - camera.position().x;
        double tPosY = Render2DEngine.interpolate(target.yo, target.getY(), Render3DEngine.getTickDelta()) - camera.position().y;
        double tPosZ = Render2DEngine.interpolate(target.zo, target.getZ(), Render3DEngine.getTickDelta()) - camera.position().z;
        float iAge = (float) Render2DEngine.interpolate(target.tickCount - 1, target.tickCount, Render3DEngine.getTickDelta());

        WorldBatch buffer = WorldBatch.quads(TextureStorage.firefly);

        for (int j = 0; j < 3; j++) {
            for (int i = 0; i <= espLength; i++) {
                double radians = Math.toRadians((((float) i / 1.5f + iAge) * factor + (j * 120)) % (factor * 360));
                double sinQuad = Math.sin(Math.toRadians(iAge * 2.5f + i * (j + 1)) * amplitude) / shaking;

                float offset = ((float) i / espLength);
                PoseStack matrices = new PoseStack();
                matrices.translate(tPosX + Math.cos(radians) * target.getBbWidth(), (tPosY + 1 + sinQuad), tPosZ + Math.sin(radians) * target.getBbWidth());
                matrices.mulPose(camera.rotation());
                Matrix4f matrix = matrices.last().pose();
                int color = Render2DEngine.applyOpacity(HudEditor.getColor((int) (180 * offset)), offset).getRGB();
                float scale = Math.max(0.24f * (offset), 0.2f);
                buffer.addVertex(matrix, -scale, scale, 0).setUv(0f, 1f).setColor(color);
                buffer.addVertex(matrix, scale, scale, 0).setUv(1f, 1f).setColor(color);
                buffer.addVertex(matrix, scale, -scale, 0).setUv(1f, 0).setColor(color);
                buffer.addVertex(matrix, -scale, -scale, 0).setUv(0, 0).setColor(color);
            }
        }

        buffer.finish();

    }

    public static void updateTargetESP() {
        prevCircleStep = circleStep;
        circleStep += 0.15f;
    }

    public static double absSinAnimation(double input) {
        return Math.abs(1 + Math.sin(input)) / 2;
    }

    public static Vec3 interpolatePos(float prevposX, float prevposY, float prevposZ, float posX, float posY, float posZ) {
        double x = prevposX + ((posX - prevposX) * getTickDelta()) - mc.gameRenderer.mainCamera().position().x();
        double y = prevposY + ((posY - prevposY) * getTickDelta()) - mc.gameRenderer.mainCamera().position().y();
        double z = prevposZ + ((posZ - prevposZ) * getTickDelta()) - mc.gameRenderer.mainCamera().position().z();
        return new Vec3(x, y, z);
    }

    public static float getTickDelta() {
        return mc.getDeltaTracker().getGameTimeDeltaPartialTick(true);
    }

    public record FillAction(AABB box, Color color) {
    }

    public record OutlineAction(AABB box, Color color, float lineWidth) {
    }

    public record FadeAction(AABB box, Color color, Color color2) {
    }

    public record FillSideAction(AABB box, Color color, Direction side) {
    }

    public record OutlineSideAction(AABB box, Color color, float lineWidth, Direction side) {
    }

}
