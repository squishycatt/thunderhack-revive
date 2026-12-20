package thunder.hack.utility.render;

import com.mojang.blaze3d.pipeline.RenderPipeline;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.navigation.ScreenRectangle;
import net.minecraft.client.gui.render.TextureSetup;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.state.gui.GuiElementRenderState;
import net.minecraft.client.renderer.state.gui.GuiRenderState;
import net.minecraft.client.renderer.texture.AbstractTexture;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import org.jetbrains.annotations.NotNull;
import org.joml.Matrix3x2f;
import org.joml.Matrix3x2fc;
import thunder.hack.features.modules.client.HudEditor;
import thunder.hack.injection.accesors.IGuiGraphicsExtractor;

import java.awt.Color;
import java.util.ArrayDeque;
import java.util.List;
import java.util.Objects;

import static thunder.hack.features.modules.Module.mc;

/**
 * Extracts geometry into Minecraft's GUI render state. Never retains mutable GUI
 * poses, GPU buffers or references to a Screen after the extraction pass.
 */
public final class Render2DEngine {
    private static GuiGraphicsExtractor current;
    private static GuiRenderState state;
    private static final ArrayDeque<ScreenRectangle> clips = new ArrayDeque<>();
    private static Identifier texture;
    private static int tint = -1;

    private Render2DEngine() {}

    public static void beginFrame(GuiGraphicsExtractor context) {
        current = context;
        state = ((IGuiGraphicsExtractor) context).thunderhack$getGuiRenderState();
        texture = null;
        tint = -1;
        clips.clear();
    }

    public static void endFrame() {
        while (!clips.isEmpty()) popWindow();
        current = null;
        state = null;
        texture = null;
    }

    public static GuiGraphicsExtractor graphics() {
        return Objects.requireNonNull(current, "GUI draw outside extraction pass");
    }

    public static void setTexture(Identifier id) { texture = id; }
    public static void setColor(float r, float g, float b, float a) {
        tint = new Color(Math.clamp(r, 0, 1), Math.clamp(g, 0, 1), Math.clamp(b, 0, 1), Math.clamp(a, 0, 1)).getRGB();
    }
    public static void setupRender() { tint = -1; }
    public static void endRender() { tint = -1; }

    public static void addWindow(Matrix3x2fc pose, Rectangle r) {
        int l = (int) Math.floor(r.x), t = (int) Math.floor(r.y);
        int right = Math.max(l, (int) Math.ceil(r.x1)), bottom = Math.max(t, (int) Math.ceil(r.y1));
        ScreenRectangle area = new ScreenRectangle(l, t, right - l, bottom - t).transformMaxBounds(pose);
        ScreenRectangle screen = new ScreenRectangle(0, 0, mc.getWindow().getGuiScaledWidth(), mc.getWindow().getGuiScaledHeight());
        area = Objects.requireNonNullElse(area.intersection(screen), ScreenRectangle.empty());
        if (!clips.isEmpty()) area = Objects.requireNonNullElse(clips.peek().intersection(area), ScreenRectangle.empty());
        clips.push(area);
        // 26.2 rejects scissors outside the render area instead of clipping them.
        // Clip in GUI coordinates before GuiGraphicsExtractor applies the pose.
        int screenWidth = mc.getWindow().getGuiScaledWidth();
        int screenHeight = mc.getWindow().getGuiScaledHeight();
        l = Math.clamp(l, 0, screenWidth);
        t = Math.clamp(t, 0, screenHeight);
        right = Math.clamp(right, l, screenWidth);
        bottom = Math.clamp(bottom, t, screenHeight);
        graphics().enableScissor(l, t, right, bottom);
    }

    public static void addWindow(Matrix3x2fc pose, float x, float y, float right, float bottom, double animation) {
        float margin = (bottom - y) * (1f - (float) Math.clamp(animation, 0, 1)) * .5f;
        addWindow(pose, new Rectangle(x, y + margin, right, bottom - margin));
    }

    public static void popWindow() {
        if (!clips.isEmpty()) {
            clips.pop();
            graphics().disableScissor();
        }
    }

    public static void beginScissor(double x, double y, double right, double bottom) {
        addWindow(graphics().pose(), new Rectangle((float) x, (float) y, (float) right, (float) bottom));
    }

    public static void endScissor() { popWindow(); }

    @FunctionalInterface
    private interface Vertices { void build(VertexConsumer out, Matrix3x2fc pose); }

    private record Element(RenderPipeline pipeline, TextureSetup textureSetup, Matrix3x2fc pose,
                           ScreenRectangle scissorArea, ScreenRectangle bounds, Vertices vertices)
            implements GuiElementRenderState {
        @Override public void buildVertices(VertexConsumer out) { vertices.build(out, pose); }
    }

    private static void submit(Matrix3x2fc pose, float x, float y, float r, float b, Identifier id, Vertices vertices) {
        if (state == null || !Float.isFinite(x + y + r + b)) return;
        int left = (int) Math.floor(Math.min(x, r)), top = (int) Math.floor(Math.min(y, b));
        int w = (int) Math.ceil(Math.max(x, r)) - left, h = (int) Math.ceil(Math.max(y, b)) - top;
        if (w <= 0 || h <= 0) return;
        ScreenRectangle bounds = new ScreenRectangle(left, top, w, h).transformMaxBounds(pose);
        ScreenRectangle clip = clips.peek();
        if (clip != null) bounds = bounds.intersection(clip);
        if (bounds == null || bounds.width() <= 0 || bounds.height() <= 0) return;
        TextureSetup tex = TextureSetup.noTexture();
        if (id != null) {
            AbstractTexture image = mc.getTextureManager().getTexture(id);
            tex = TextureSetup.singleTexture(image.getTextureView(), image.getSampler());
        }
        state.addGuiElement(new Element(id == null ? RenderPipelines.GUI : RenderPipelines.GUI_TEXTURED,
                tex, new Matrix3x2f(pose), clip, bounds, vertices));
    }

    public record TextureQuad(float x, float y, float width, float height, float u, float v,
                              float sourceWidth, float sourceHeight, float textureWidth, float textureHeight, int color) {}

    /** Submit a whole glyph atlas run as one GUI element, matching the old batched font renderer. */
    public static void renderTextureQuads(Matrix3x2fc pose, Identifier id, List<TextureQuad> quads) {
        if (id == null || quads.isEmpty()) return;
        TextureQuad[] batch = quads.toArray(TextureQuad[]::new);
        float left = Float.POSITIVE_INFINITY, top = Float.POSITIVE_INFINITY;
        float right = Float.NEGATIVE_INFINITY, bottom = Float.NEGATIVE_INFINITY;
        for (TextureQuad q : batch) {
            left = Math.min(left, q.x());
            top = Math.min(top, q.y());
            right = Math.max(right, q.x() + q.width());
            bottom = Math.max(bottom, q.y() + q.height());
        }
        final float l = left, t = top, r = right, b = bottom;
        submit(pose, l, t, r, b, id, (out, matrix) -> {
            for (TextureQuad q : batch) {
                float x0 = q.x(), y0 = q.y(), x1 = x0 + q.width(), y1 = y0 + q.height();
                float u0 = q.u() / q.textureWidth(), v0 = q.v() / q.textureHeight();
                float u1 = (q.u() + q.sourceWidth()) / q.textureWidth();
                float v1 = (q.v() + q.sourceHeight()) / q.textureHeight();
                int color = q.color();
                out.addVertexWith2DPose(matrix, x0, y1).setUv(u0, v1).setColor(color);
                out.addVertexWith2DPose(matrix, x1, y1).setUv(u1, v1).setColor(color);
                out.addVertexWith2DPose(matrix, x1, y0).setUv(u1, v0).setColor(color);
                out.addVertexWith2DPose(matrix, x0, y0).setUv(u0, v0).setColor(color);
            }
        });
    }

    private static void quad(VertexConsumer out, Matrix3x2fc p, float x0, float x1, float x2, float x3,
                             float top, float bottom, int bl, int br, int tr, int tl) {
        out.addVertexWith2DPose(p, x0, bottom).setColor(bl);
        out.addVertexWith2DPose(p, x1, bottom).setColor(br);
        out.addVertexWith2DPose(p, x2, top).setColor(tr);
        out.addVertexWith2DPose(p, x3, top).setColor(tl);
    }

    public static void setRectPoints(Matrix3x2fc p, float x, float y, float r, float b,
                                     Color bl, Color br, Color tr, Color tl) {
        submit(p, x, y, r, b, null, (out, matrix) ->
                quad(out, matrix, x, r, r, x, y, b, bl.getRGB(), br.getRGB(), tr.getRGB(), tl.getRGB()));
    }

    public static void drawRect(Matrix3x2fc p, float x, float y, float w, float h, Color c) {
        setRectPoints(p, x, y, x + w, y + h, c, c, c, c);
    }

    public static void drawRectDumbWay(Matrix3x2fc p, float x, float y, float r, float b, Color c) {
        setRectPoints(p, x, y, r, b, c, c, c, c);
    }

    public static void drawRectWithOutline(Matrix3x2fc p, float x, float y, float w, float h, Color c, Color border) {
        drawRect(p, x, y, w, h, border);
        drawRect(p, x + .5f, y + .5f, w - 1, h - 1, c);
    }

    public static void horizontalGradient(Matrix3x2fc p, float x, float y, float r, float b, Color left, Color right) {
        setRectPoints(p, x, y, r, b, left, right, right, left);
    }

    public static void verticalGradient(Matrix3x2fc p, float x, float y, float r, float b, Color top, Color bottom) {
        setRectPoints(p, x, y, r, b, bottom, bottom, top, top);
    }

    public static void draw2DGradientRect(Matrix3x2fc p, float x, float y, float r, float b,
                                          Color bl, Color tl, Color br, Color tr) {
        setRectPoints(p, x, y, r, b, bl, br, tr, tl);
    }

    public static boolean isHovered(double mouseX, double mouseY, double x, double y, double width, double height) {
        return mouseX >= x && mouseX - width <= x && mouseY >= y && mouseY - height <= y;
    }

    public static void drawRound(Matrix3x2fc p, float x, float y, float w, float h, float radius, Color c) {
        renderRoundedGradientRect(p, c, c, c, c, x, y, w, h, radius);
    }

    public static void drawGradientRound(Matrix3x2fc p, float x, float y, float w, float h, float rad,
                                         Color c1, Color c2, Color c3, Color c4) {
        renderRoundedGradientRect(p, c1, c2, c3, c4, x, y, w, h, rad);
    }

    public static void renderRoundedQuad(Matrix3x2fc p, Color c, double x, double y, double r, double b, double radius, double samples) {
        drawRound(p, (float)x, (float)y, (float)(r-x), (float)(b-y), (float)radius, c);
    }

    public static void renderRoundedQuad2(Matrix3x2fc p, Color c1, Color c2, Color c3, Color c4,
                                          double x, double y, double r, double b, double radius) {
        renderRoundedGradientRect(p, c1, c2, c3, c4, (float)x, (float)y, (float)(r-x), (float)(b-y), (float)radius);
    }

    // A solid center plus symmetric strips around the top and bottom curves.
    // The full shape belongs to one element, so it only occupies one GUI layer.
    public static void renderRoundedGradientRect(Matrix3x2fc p, Color bl, Color br, Color tr, Color tl,
                                                  float x, float y, float w, float h, float radius) {
        if (w <= 0 || h <= 0) return;
        float rad = Math.min(radius, Math.min(w, h) / 2);
        if (rad <= 0) {
            setRectPoints(p, x, y, x + w, y + h, bl, br, tr, tl);
            return;
        }
        submit(p, x, y, x + w, y + h, null, (out, matrix) -> {
            int steps = Math.clamp((int)Math.ceil(rad * .8), 3, 10);
            float edge = rad, depth = 0;
            int left = tl.getRGB(), right = tr.getRGB(), bottomLeft = bl.getRGB(), bottomRight = br.getRGB();
            for (int i = 1; i <= steps; i++) {
                double angle = i * Math.PI / (2 * steps);
                float nextEdge = rad * (1 - (float)Math.sin(angle));
                float nextDepth = rad * (1 - (float)Math.cos(angle));
                float t = nextDepth / h;
                int nextLeft = net.minecraft.util.ARGB.srgbLerp(t, tl.getRGB(), bl.getRGB());
                int nextRight = net.minecraft.util.ARGB.srgbLerp(t, tr.getRGB(), br.getRGB());
                int nextBL = net.minecraft.util.ARGB.srgbLerp(t, bl.getRGB(), tl.getRGB());
                int nextBR = net.minecraft.util.ARGB.srgbLerp(t, br.getRGB(), tr.getRGB());
                quad(out, matrix, x + nextEdge, x + w - nextEdge, x + w - edge, x + edge,
                        y + depth, y + nextDepth, nextLeft, nextRight, right, left);
                quad(out, matrix, x + edge, x + w - edge, x + w - nextEdge, x + nextEdge,
                        y + h - nextDepth, y + h - depth, bottomLeft, bottomRight, nextBR, nextBL);
                edge = nextEdge;
                depth = nextDepth;
                left = nextLeft;
                right = nextRight;
                bottomLeft = nextBL;
                bottomRight = nextBR;
            }
            if (h > rad * 2) quad(out, matrix, x, x + w, x + w, x, y + rad, y + h - rad, bottomLeft, bottomRight, right, left);
        });
    }

    public static void drawBlurredShadow(Matrix3x2fc p, float x, float y, float w, float h, int radius, Color color) {
        drawGradientBlurredShadow(p, x, y, w, h, radius, color, color, color, color);
    }

    public static void drawGradientBlurredShadow1(Matrix3x2fc p, float x, float y, float w, float h, int radius,
                                                  Color bl, Color br, Color tr, Color tl) {
        drawGradientBlurredShadow(p, x, y, w, h, radius, bl, br, tr, tl);
    }

    public static void drawGradientBlurredShadow(Matrix3x2fc p, float x, float y, float w, float h, int radius,
                                                 Color bl, Color br, Color tr, Color tl) {
        if (!HudEditor.glow.getValue()) return;
        for (int i = 4; i >= 1; i--) {
            float spread = i * radius / 6f;
            float alpha = (5 - i) * .055f;
            renderRoundedGradientRect(p, applyOpacity(bl,alpha), applyOpacity(br,alpha), applyOpacity(tr,alpha),
                    applyOpacity(tl,alpha), x - spread, y - spread, w + 2 * spread, h + 2 * spread, spread + 1);
        }
    }

    public static void blit(Identifier id, int x, int y, int u, int v, int width, int height, int texW, int texH) {
        blit(id, x, y, width, height, u, v, width, height, texW, texH);
    }

    public static void blit(Identifier id, int x, int y, int width, int height, int u, int v, int sourceW, int sourceH, int texW, int texH) {
        if (id != null) graphics().blit(RenderPipelines.GUI_TEXTURED, id, x, y, u, v, width, height, sourceW, sourceH, texW, texH, tint);
    }

    public static void renderTexture(Matrix3x2fc p, double x, double y, double w, double h, float u, float v,
                                     double sourceW, double sourceH, double texW, double texH) {
        Color c = new Color(tint, true);
        renderGradientTexture(p, x, y, w, h, u, v, sourceW, sourceH, texW, texH, c, c, c, c);
    }

    public static void renderGradientTexture(Matrix3x2fc p, double x, double y, double w, double h, float u, float v,
                                             double sourceW, double sourceH, double texW, double texH,
                                             Color bl, Color br, Color tr, Color tl) {
        if (texture == null || texW <= 0 || texH <= 0) return;
        float l = (float)x, t = (float)y, r = (float)(x + w), b = (float)(y + h);
        float u0 = (float)(u / texW), v0 = (float)(v / texH);
        float u1 = (float)((u + sourceW) / texW), v1 = (float)((v + sourceH) / texH);
        submit(p, l, t, r, b, texture, (out, matrix) -> {
            out.addVertexWith2DPose(matrix, l, b).setUv(u0, v1).setColor(bl.getRGB());
            out.addVertexWith2DPose(matrix, r, b).setUv(u1, v1).setColor(br.getRGB());
            out.addVertexWith2DPose(matrix, r, t).setUv(u1, v0).setColor(tr.getRGB());
            out.addVertexWith2DPose(matrix, l, t).setUv(u0, v0).setColor(tl.getRGB());
        });
    }

    public static void drawLine(float x, float y, float x1, float y1, int color) {
        drawLine(x, y, x1, y1, 1f, color);
    }

    public static void drawLine(float x, float y, float x1, float y1, float width, int color) {
        float len = (float)Math.hypot(x1-x, y1-y);
        if (len <= 0 || width <= 0) return;
        Matrix3x2f p = new Matrix3x2f(graphics().pose()).translate(x, y).rotate((float)Math.atan2(y1-y, x1-x));
        drawRect(p, 0, -width/2, len, width, new Color(color, true));
    }

    public static void drawTracerPointer(Matrix3x2fc p, float x, float y, float size, float width, float notch, boolean down, boolean glow, int color) {
        if (HudEditor.arrowsStyle.getValue() == HudEditor.arrowsStyle.getValue().getDeclaringClass().getEnumConstants()[0])
            drawDefaultArrow(p, x, y, size, width, notch, down, glow, color);
        else drawNewArrow(p, x, y, size + 8, new Color(color, true));
    }

    public static void drawNewArrow(Matrix3x2fc p, float x, float y, float size, Color c) {
        setTexture(TextureStorage.arrow);
        renderGradientTexture(p, x - size/2, y, size, size, 0, 0, 1, 1, 1, 1, c, c, c, c);
    }

    public static void drawDefaultArrow(Matrix3x2fc p, float x, float y, float size, float width, float notch, boolean down, boolean glow, int color) {
        float half = size * width;
        if (glow) drawBlurredShadow(p, x - half, y, 2 * half, size, 10, injectAlpha(new Color(color), 140));
        int right = darker(new Color(color, true), .8f).getRGB();
        submit(p, x - half, y, x + half, y + size, null, (out, matrix) -> {
            out.addVertexWith2DPose(matrix, x, y).setColor(color);
            out.addVertexWith2DPose(matrix, x - half, y + size).setColor(color);
            out.addVertexWith2DPose(matrix, x, y + size - notch).setColor(color);
            out.addVertexWith2DPose(matrix, x, y).setColor(color);
            out.addVertexWith2DPose(matrix, x, y).setColor(right);
            out.addVertexWith2DPose(matrix, x, y + size - notch).setColor(right);
            out.addVertexWith2DPose(matrix, x + half, y + size).setColor(right);
            out.addVertexWith2DPose(matrix, x, y).setColor(right);
            if (down) quad(out, matrix, x - half, x + half, x, x, y + size - notch, y + size, right, right, right, right);
        });
    }

    public static void drawArc(Matrix3x2fc p, float x, float y, float w, float h, float radius, float thickness,
                               float start, float end, Color first, Color last) {
        float cx = x + w/2, cy = y + h/2, rad = (radius + thickness / 2) * Math.min(w, h);
        float inner = Math.max(0, rad - thickness * Math.min(w,h) / 4);
        int segments = Math.clamp((int)Math.ceil(Math.abs(end - start)/8), 1, 100);
        submit(p, x, y, x + w, y + h, null, (out, matrix) -> {
            for (int i = 0; i < segments; i++) {
                float t = (float)i / segments, t2 = (float)(i+1) / segments;
                double a = Math.toRadians(start + (end-start)*t - 90), b = Math.toRadians(start + (end-start)*t2 - 90);
                float s = (float)Math.sin(a), c = (float)Math.cos(a), s2 = (float)Math.sin(b), c2 = (float)Math.cos(b);
                int col = net.minecraft.util.ARGB.srgbLerp(t, first.getRGB(), last.getRGB());
                int col2 = net.minecraft.util.ARGB.srgbLerp(t2, first.getRGB(), last.getRGB());
                out.addVertexWith2DPose(matrix, cx + c * inner, cy + s * inner).setColor(col);
                out.addVertexWith2DPose(matrix, cx + c2 * inner, cy + s2 * inner).setColor(col2);
                out.addVertexWith2DPose(matrix, cx + c2 * rad, cy + s2 * rad).setColor(col2);
                out.addVertexWith2DPose(matrix, cx + c * rad, cy + s * rad).setColor(col);
            }
        });
    }

    public static void drawRect(Matrix3x2fc p, float x, float y, float w, float h, float radius, float alpha) {
        drawRect(p, x, y, w, h, radius, alpha, HudEditor.getColor(270), HudEditor.getColor(0), HudEditor.getColor(180), HudEditor.getColor(90));
    }

    public static void drawRect(Matrix3x2fc p, float x, float y, float w, float h, float radius,
                                float alpha, Color a, Color b, Color c, Color d) {
        renderRoundedGradientRect(p, applyOpacity(a,alpha), applyOpacity(b,alpha), applyOpacity(c,alpha), applyOpacity(d,alpha), x, y, w, h, radius);
    }

    public static void drawHudBase(Matrix3x2fc p, float x, float y, float w, float h, float radius) {
        if (HudEditor.hudStyle.is(HudEditor.HudStyle.Blurry))
            drawRoundedBlur(p, x, y, w, h, radius, HudEditor.blurColor.getValue().getColorObject());
        else drawHudBase(p, x, y, w, h, radius, HudEditor.alpha.getValue());
    }

    public static void drawHudBase(Matrix3x2fc p, float x, float y, float w, float h, float radius, boolean hud) {
        drawHudBase(p, x, y, w, h, radius, HudEditor.alpha.getValue());
    }

    public static void drawHudBase(Matrix3x2fc p, float x, float y, float w, float h, float radius, float alpha) {
        Color base = applyOpacity(HudEditor.plateColor.getValue().getColorObject(), alpha);
        drawRect(p, x, y, w, h, radius, alpha);
        drawRound(p, x + .5f, y + .5f, w - 1, h - 1, Math.max(0, radius - .5f), base);
    }

    /** Flat panel for menus that must not inherit the HUD blur and glow effects. */
    public static void drawFlatHudBase(Matrix3x2fc p, float x, float y, float w, float h, float radius) {
        float alpha = HudEditor.alpha.getValue();
        Color base = applyOpacity(HudEditor.plateColor.getValue().getColorObject(), alpha);
        drawRect(p, x, y, w, h, radius, alpha);
        drawRound(p, x + .5f, y + .5f, w - 1, h - 1, Math.max(0, radius - .5f), base);
    }

    public static void drawHudBase2(Matrix3x2fc p, float x, float y, float w, float h, float radius, float strength, float opacity, float factor) {
        if (HudEditor.hudStyle.is(HudEditor.HudStyle.Blurry))
            drawRoundedBlur(p, x, y, w, h, radius, HudEditor.blurColor.getValue().getColorObject(), strength * factor, opacity * factor);
        else drawHudBase(p, x, y, w, h, radius, HudEditor.alpha.getValue());
    }

    public static void drawRoundedBlur(Matrix3x2fc p, float x, float y, float w, float h, float radius, Color c) {
        drawRoundedBlur(p, x, y, w, h, radius, c, HudEditor.blurStrength.getValue(), HudEditor.blurOpacity.getValue());
    }

    public static void drawRoundedBlur(Matrix3x2fc p, float x, float y, float w, float h, float radius,
                                       Color c, float strength, float opacity) {
        // Use a translucent plate and soft edge. A world-framebuffer read is not
        // valid during deferred GUI extraction.
        drawBlurredShadow(p, x, y, w, h, Math.round(strength / 2), applyOpacity(c, opacity));
        drawRound(p, x, y, w, h, radius, applyOpacity(c, opacity));
    }

    public static void drawGuiBase(Matrix3x2fc p, float x, float y, float w, float h, float radius, float opacity) {
        drawRound(p, x, y, w, h, radius, interpolateColorC(new Color(0x70000000, true), HudEditor.getColor(0), opacity * .45f));
    }

    public static void drawMainMenuShader(Matrix3x2fc p, float x, float y, float w, float h) {
        setRectPoints(p, x, y, x + w, y + h, new Color(0x1d152b), new Color(0x090d19), new Color(0x172540), new Color(0x121322));
    }

    public static void drawBloom(Matrix3x2fc p, Color c, float scale) {
        setTexture(TextureStorage.firefly);
        renderGradientTexture(p, 0, 0, scale, scale, 0, 0, 1, 1, 1, 1, c, c, c, c);
    }
    public static float scrollAnimate(float endPoint, float current, float speed) {
        boolean shouldContinueAnimation = endPoint > current;
        if (speed < 0.0f) {
            speed = 0.0f;
        } else if (speed > 1.0f) {
            speed = 1.0f;
        }

        float dif = Math.max(endPoint, current) - Math.min(endPoint, current);
        float factor = dif * speed;
        return current + (shouldContinueAnimation ? factor : -factor);
    }

    public static Color injectAlpha(final Color color, final int alpha) {
        return new Color(color.getRed(), color.getGreen(), color.getBlue(), Mth.clamp(alpha, 0, 255));
    }

    public static Color TwoColoreffect(Color cl1, Color cl2, double speed, double count) {
        int angle = (int) (((System.currentTimeMillis()) / speed + count) % 360);
        angle = (angle >= 180 ? 360 - angle : angle) * 2;
        return interpolateColorC(cl1, cl2, angle / 360f);
    }

    public static Color astolfo(boolean clickgui, int yOffset) {
        float speed = clickgui ? 35 * 100 : 30 * 100;
        float hue = (System.currentTimeMillis() % (int) speed) + yOffset;
        if (hue > speed) {
            hue -= speed;
        }
        hue /= speed;
        if (hue > 0.5F) {
            hue = 0.5F - (hue - 0.5F);
        }
        hue += 0.5F;
        return Color.getHSBColor(hue, 0.4F, 1F);
    }

    public static Color rainbow(int delay, float saturation, float brightness) {
        double rainbow = Math.ceil((System.currentTimeMillis() + delay) / 16f);
        rainbow %= 360;
        return Color.getHSBColor((float) (rainbow / 360), saturation, brightness);
    }

    public static Color skyRainbow(int speed, int index) {
        int angle = (int) ((System.currentTimeMillis() / speed + index) % 360);
        return Color.getHSBColor((double) ((float) ((angle %= 360) / 360.0)) < 0.5 ? -((float) (angle / 360.0)) : (float) (angle / 360.0), 0.5F, 1.0F);
    }

    public static Color fade(int speed, int index, Color color, float alpha) {
        float[] hsb = Color.RGBtoHSB(color.getRed(), color.getGreen(), color.getBlue(), null);
        int angle = (int) ((System.currentTimeMillis() / speed + index) % 360);
        angle = (angle > 180 ? 360 - angle : angle) + 180;

        Color colorHSB = new Color(Color.HSBtoRGB(hsb[0], hsb[1], angle / 360f));

        return new Color(colorHSB.getRed(), colorHSB.getGreen(), colorHSB.getBlue(), Math.max(0, Math.min(255, (int) (alpha * 255))));
    }

    public static Color getAnalogousColor(Color color) {
        float[] hsb = Color.RGBtoHSB(color.getRed(), color.getGreen(), color.getBlue(), null);
        float degree = 0.84f;
        float newHueSubtracted = hsb[0] - degree;
        return new Color(Color.HSBtoRGB(newHueSubtracted, hsb[1], hsb[2]));
    }

    public static Color applyOpacity(Color color, float opacity) {
        opacity = Math.min(1, Math.max(0, opacity));
        return new Color(color.getRed(), color.getGreen(), color.getBlue(), (int) (color.getAlpha() * opacity));
    }

    public static int applyOpacity(int color_int, float opacity) {
        opacity = Math.min(1, Math.max(0, opacity));
        Color color = new Color(color_int);
        return new Color(color.getRed(), color.getGreen(), color.getBlue(), (int) (color.getAlpha() * opacity)).getRGB();
    }

    public static Color darker(Color color, float factor) {
        return new Color(Math.max((int) (color.getRed() * factor), 0), Math.max((int) (color.getGreen() * factor), 0), Math.max((int) (color.getBlue() * factor), 0), color.getAlpha());
    }

    public static Color rainbow(int speed, int index, float saturation, float brightness, float opacity) {
        int angle = (int) ((System.currentTimeMillis() / speed + index) % 360);
        float hue = angle / 360f;
        Color color = new Color(Color.HSBtoRGB(hue, saturation, brightness));
        return new Color(color.getRed(), color.getGreen(), color.getBlue(), Math.max(0, Math.min(255, (int) (opacity * 255))));
    }

    public static Color interpolateColorsBackAndForth(int speed, int index, Color start, Color end, boolean trueColor) {
        int angle = (int) (((System.currentTimeMillis()) / speed + index) % 360);
        angle = (angle >= 180 ? 360 - angle : angle) * 2;
        return trueColor ? interpolateColorHue(start, end, angle / 360f) : interpolateColorC(start, end, angle / 360f);
    }

    public static Color interpolateColorC(Color color1, Color color2, float amount) {
        amount = Math.min(1, Math.max(0, amount));
        return new Color(interpolateInt(color1.getRed(), color2.getRed(), amount), interpolateInt(color1.getGreen(), color2.getGreen(), amount), interpolateInt(color1.getBlue(), color2.getBlue(), amount), interpolateInt(color1.getAlpha(), color2.getAlpha(), amount));
    }

    public static Color interpolateColorHue(Color color1, Color color2, float amount) {
        amount = Math.min(1, Math.max(0, amount));

        float[] color1HSB = Color.RGBtoHSB(color1.getRed(), color1.getGreen(), color1.getBlue(), null);
        float[] color2HSB = Color.RGBtoHSB(color2.getRed(), color2.getGreen(), color2.getBlue(), null);

        Color resultColor = Color.getHSBColor(interpolateFloat(color1HSB[0], color2HSB[0], amount), interpolateFloat(color1HSB[1], color2HSB[1], amount), interpolateFloat(color1HSB[2], color2HSB[2], amount));

        return new Color(resultColor.getRed(), resultColor.getGreen(), resultColor.getBlue(), interpolateInt(color1.getAlpha(), color2.getAlpha(), amount));
    }

    public static double interpolate(double oldValue, double newValue, double interpolationValue) {
        return (oldValue + (newValue - oldValue) * interpolationValue);
    }

    public static float interpolateFloat(float oldValue, float newValue, double interpolationValue) {
        return (float) interpolate(oldValue, newValue, (float) interpolationValue);
    }

    public static int interpolateInt(int oldValue, int newValue, double interpolationValue) {
        return (int) interpolate(oldValue, newValue, (float) interpolationValue);
    }

    public static boolean isDark(Color color) {
        return isDark(color.getRed() / 255.0f, color.getGreen() / 255.0f, color.getBlue() / 255.0f);
    }

    public static boolean isDark(float r, float g, float b) {
        return colorDistance(r, g, b, 0f, 0f, 0f) < colorDistance(r, g, b, 1f, 1f, 1f);
    }

    public static float colorDistance(float r1, float g1, float b1, float r2, float g2, float b2) {
        float a = r2 - r1;
        float b = g2 - g1;
        float c = b2 - b1;
        return (float) Math.sqrt(a * a + b * b + c * c);
    }

    public static @NotNull Color getColor(@NotNull Color start, @NotNull Color end, float progress, boolean smooth) {
        if (!smooth)
            return progress >= 0.95 ? end : start;

        final int rDiff = end.getRed() - start.getRed();
        final int gDiff = end.getGreen() - start.getGreen();
        final int bDiff = end.getBlue() - start.getBlue();
        final int aDiff = end.getAlpha() - start.getAlpha();

        return new Color(
                fixColorValue(start.getRed() + (int) (rDiff * progress)),
                fixColorValue(start.getGreen() + (int) (gDiff * progress)),
                fixColorValue(start.getBlue() + (int) (bDiff * progress)),
                fixColorValue(start.getAlpha() + (int) (aDiff * progress)));
    }

    private static int fixColorValue(int colorVal) {
        return colorVal > 255 ? 255 : Math.max(colorVal, 0);
    }

    public record Rectangle(float x, float y, float x1, float y1) {
        public boolean contains(double x, double y) {
            return x >= this.x && x <= x1 && y >= this.y && y <= y1;
        }
    }
}
