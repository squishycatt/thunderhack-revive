package thunder.hack.utility.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import net.minecraft.client.renderer.SubmitNodeCollector;
import net.minecraft.client.renderer.rendertype.RenderTypes;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.Identifier;
import org.joml.Matrix4fc;
import org.joml.Vector3f;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;

/**
 * Captures camera-relative geometry on the extraction thread. Each finished batch belongs
 * to exactly one level state. No client, camera, entity or texture-manager access during submission.
 */
public final class WorldBatch {
    // These legacy sprites have an opaque black matte and were drawn with SRC_ALPHA, ONE.
    // Alpha blending makes that matte appear as a black square after the renderer port.
    private static final Set<Identifier> ADDITIVE_SPRITES = Set.of(
        TextureStorage.firefly, TextureStorage.star, TextureStorage.heart, TextureStorage.dollar,
        TextureStorage.snowflake, TextureStorage.bubble, TextureStorage.default_circle, TextureStorage.capture
    );

    private final List<Vertex> vertices = new ArrayList<>();
    private final boolean strip;
    private final Identifier texture;
    private final Vector3f pos = new Vector3f();
    private float u, v;

    private record Vertex(float x, float y, float z, float u, float v, int color) {
        void emit(VertexConsumer out, PoseStack.Pose pose, boolean textured) {
            out.addVertex(pose, x, y, z).setColor(color);
            if (textured) out.setUv(u, v).setOverlay(OverlayTexture.NO_OVERLAY).setLight(0xf000f0)
                .setNormal(pose, 0, 0, 1);
        }
    }

    private WorldBatch(Identifier texture, boolean strip) {
        this.texture = texture;
        this.strip = strip;
    }

    public static WorldBatch quads(Identifier texture) {
        return new WorldBatch(texture, false);
    }

    public static WorldBatch strip() {
        return new WorldBatch(null, true);
    }

    public WorldBatch addVertex(Matrix4fc matrix, float x, float y, float z) {
        matrix.transformPosition(x, y, z, pos);
        return this;
    }

    public WorldBatch setUv(float u, float v) {
        this.u = u;
        this.v = v;
        return this;
    }

    public void setColor(int color) {
        vertices.add(new Vertex(pos.x, pos.y, pos.z, u, v, color));
    }

    public void finish() {
        if (vertices.size() >= 4) Render3DEngine.queue(this);
    }

    void submit(SubmitNodeCollector collector, PoseStack stack) {
        var type = texture == null ? RenderTypes.debugQuads()
            : ADDITIVE_SPRITES.contains(texture) ? RenderTypes.energySwirl(texture, 0f, 0f)
            : RenderTypes.entityTranslucentEmissive(texture, false);
        collector.submitCustomGeometry(stack, type, (pose, out) -> {
            boolean textured = texture != null;
            for (int i = 0; i + 3 < vertices.size(); i += strip ? 2 : 4) {
                vertices.get(i).emit(out, pose, textured);
                vertices.get(i + 1).emit(out, pose, textured);
                vertices.get(i + (strip ? 3 : 2)).emit(out, pose, textured);
                vertices.get(i + (strip ? 2 : 3)).emit(out, pose, textured);
            }
        });
    }

    public static void sprite(PoseStack stack, Identifier texture, float radius, int color) {
        WorldBatch batch = quads(texture);
        var m = stack.last().pose();
        batch.addVertex(m, -radius, radius, 0).setUv(0, 1).setColor(color);
        batch.addVertex(m, radius, radius, 0).setUv(1, 1).setColor(color);
        batch.addVertex(m, radius, -radius, 0).setUv(1, 0).setColor(color);
        batch.addVertex(m, -radius, -radius, 0).setUv(0, 0).setColor(color);
        batch.finish();
    }
}
