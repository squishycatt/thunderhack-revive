package thunder.hack.utility.render;

import com.mojang.blaze3d.PrimitiveTopology;
import com.mojang.blaze3d.buffers.GpuBuffer;
import com.mojang.blaze3d.pipeline.*;
import com.mojang.blaze3d.shaders.UniformType;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.textures.FilterMode;
import com.mojang.blaze3d.textures.GpuTextureView;
import net.minecraft.client.Minecraft;
import net.minecraft.resources.Identifier;
import org.lwjgl.system.MemoryStack;
import thunder.hack.core.manager.client.ModuleManager;
import thunder.hack.features.modules.render.Shaders;

import java.nio.ByteBuffer;
import java.util.Optional;

public final class ShaderPass {
    private static final RenderPipeline PIPELINE = RenderPipeline.builder()
            .withLocation(Identifier.parse("thunderhack:revive"))
            .withVertexShader("core/screenquad")
            .withFragmentShader(Identifier.parse("thunderhack:core/revive"))
            .withPrimitiveTopology(PrimitiveTopology.TRIANGLES)
            .withCull(false)
            .withDepthStencilState(Optional.empty())
            .withColorTargetState(new ColorTargetState(BlendFunction.TRANSLUCENT))
            .withBindGroupLayout(BindGroupLayout.builder().withSampler("Mask")
                    .withUniform("Effect", UniformType.UNIFORM_BUFFER).build())
            .build();
    private static GpuBuffer settings;

    private static void color(ByteBuffer data, int argb) {
        data.putFloat((argb >> 16 & 255) / 255f).putFloat((argb >> 8 & 255) / 255f)
                .putFloat((argb & 255) / 255f).putFloat((argb >>> 24) / 255f);
    }

    public static void draw(GpuTextureView mask, boolean hands) {
        var module = ModuleManager.shaders;
        var mode = (hands ? module.handsMode : module.mode).getValue();
        var target = Minecraft.getInstance().gameRenderer.mainRenderTarget();
        var device = RenderSystem.getDevice();
        var encoder = device.createCommandEncoder();
        if (settings == null) settings = device.createBuffer(() -> "Revive effects",
                GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST, 144);
        try (var stack = MemoryStack.stackPush()) {
            var data = stack.malloc(144);
            color(data, module.outlineColor.getValue().getColor());
            color(data, module.outlineColor1.getValue().getColor());
            color(data, module.outlineColor2.getValue().getColor());
            color(data, module.fillColor.getValue().getColor());
            color(data, module.fillColor2.getValue().getColor());
            color(data, module.fillColor3.getValue().getColor());
            float time = (System.nanoTime() % 3600000000000L) / 1e9f;
            float alpha = (mode == Shaders.Mode.Gradient ? module.alpha2 : module.fillAlpha).getValue() / 255f;
            if (module.fill.is(Shaders.FillMode.Off)) alpha = 0;
            if (module.fill.is(Shaders.FillMode.Pulse)) alpha *= (float) (0.6 + 0.4 * Math.sin(time * 2.5));
            data.putFloat(time).putFloat(mode.ordinal()).putFloat(hands ? 1 : 0).putFloat(alpha);
            data.putFloat(module.factor.getValue()).putFloat(module.gradient.getValue())
                    .putFloat(module.octaves.getValue()).putFloat(module.glow.getValue() ? 1 : 0);
            data.putFloat(module.showOutline.getValue() ? module.lineWidth.getValue() : 0)
                    .putFloat(module.quality.getValue()).putFloat(target.width).putFloat(target.height);
            encoder.writeToBuffer(settings.slice(), data.flip());
        }
        try (var pass = encoder.createRenderPass(() -> "Revive silhouettes", target.getColorTextureView(), Optional.empty())) {
            pass.setPipeline(PIPELINE);
            pass.setUniform("Effect", settings);
            pass.bindTexture("Mask", mask, RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST));
            pass.draw(3, 1, 0, 0);
        }
    }

    public static void drawHandsTint(GpuTextureView mask, int tint) {
        var target = Minecraft.getInstance().gameRenderer.mainRenderTarget();
        var device = RenderSystem.getDevice();
        var encoder = device.createCommandEncoder();
        if (settings == null) settings = device.createBuffer(() -> "Revive effects", GpuBuffer.USAGE_UNIFORM | GpuBuffer.USAGE_COPY_DST, 144);
        try (var stack = MemoryStack.stackPush()) {
            var data = stack.malloc(144);
            for (int i = 0; i < 6; i++) color(data, tint);
            data.putFloat(0).putFloat(0).putFloat(1).putFloat(1);
            data.putFloat(1).putFloat(1).putFloat(1).putFloat(0);
            data.putFloat(0).putFloat(1).putFloat(target.width).putFloat(target.height);
            encoder.writeToBuffer(settings.slice(), data.flip());
        }
        try (var pass = encoder.createRenderPass(() -> "Revive hand tint", target.getColorTextureView(), Optional.empty())) {
            pass.setPipeline(PIPELINE);
            pass.setUniform("Effect", settings);
            pass.bindTexture("Mask", mask, RenderSystem.getSamplerCache().getClampToEdge(FilterMode.NEAREST));
            pass.draw(3, 1, 0, 0);
        }
    }

    public static void close() {
        if (settings != null) settings.close();
        settings = null;
    }
}
