package thunder.hack.features.modules.render;

import thunder.hack.utility.render.WorldBatch;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import net.minecraft.client.Camera;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.arrow.Arrow;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownEnderpearl;
import net.minecraft.world.entity.projectile.throwableitemprojectile.ThrownExperienceBottle;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.joml.Matrix4f;
import thunder.hack.core.Managers;
import thunder.hack.features.modules.Module;
import thunder.hack.features.modules.client.HudEditor;
import thunder.hack.setting.Setting;
import thunder.hack.setting.impl.ColorSetting;
import thunder.hack.utility.interfaces.IEntity;
import thunder.hack.utility.math.MathUtility;
import thunder.hack.utility.render.Render2DEngine;
import thunder.hack.utility.render.Render3DEngine;
import thunder.hack.utility.render.TextureStorage;

import java.awt.*;
import java.util.ArrayList;
import java.util.List;

import static thunder.hack.utility.render.Render2DEngine.applyOpacity;

public class Trails extends Module {
    public Trails() {
        super("Trails", Category.RENDER);
    }

    private final Setting<Boolean> xp = new Setting<>("Xp", false);
    private final Setting<Particles> pearls = new Setting<>("Pearls", Particles.Particles);
    private final Setting<Particles> arrows = new Setting<>("Arrows", Particles.Particles);
    private final Setting<Players> players = new Setting<>("Players", Players.Particles);
    private final Setting<Boolean> onlySelf = new Setting<>("OnlySelf", false, v -> players.getValue() != Players.None);
    private final Setting<ColorSetting> color = new Setting<>("Color", new ColorSetting(0x8800FF00));
    private final Setting<Float> down = new Setting<>("Down", 0.5F, 0.0F, 2.0F);
    private final Setting<Float> width = new Setting<>("Height", 1.3F, 0.1F, 2.0F);
    private final Setting<Integer> speed = new Setting<>("Speed", 2, 1, 20, v -> players.is(Players.Particles) || arrows.is(Particles.Particles) || pearls.is(Particles.Particles));
    private final Setting<HitParticles.Mode> mode = new Setting<>("Mode", HitParticles.Mode.Stars);
    private final Setting<HitParticles.Physics> physics = new Setting<>("Physics", HitParticles.Physics.Fall, v -> players.is(Players.Particles) || arrows.is(Particles.Particles) || pearls.is(Particles.Particles));
    private final Setting<Integer> starsScale = new Setting<>("Scale", 3, 1, 10, v -> players.is(Players.Particles) || arrows.is(Particles.Particles) || pearls.is(Particles.Particles));
    private final Setting<Integer> amount = new Setting<>("Amount", 2, 1, 5, v -> players.is(Players.Particles) || arrows.is(Particles.Particles) || pearls.is(Particles.Particles));
    private final Setting<Integer> lifeTime = new Setting<>("LifeTime", 2, 1, 10, v -> players.is(Players.Particles) || arrows.is(Particles.Particles) || pearls.is(Particles.Particles));
    private final Setting<Mode> lmode = new Setting<>("ColorMode", Mode.Sync);
    private final Setting<ColorSetting> lcolor = new Setting<>("Color2", new ColorSetting(0x2250b4b4), v -> lmode.getValue() == Mode.Custom);

    private List<Particle> particles = new ArrayList<>();
    private static final int MAX_PARTICLES = 2048;

    public void onRender3D(PoseStack stack) {
        for (Entity en : Managers.ASYNC.getAsyncEntities()) {
            if (en instanceof ThrownEnderpearl && pearls.is(Particles.Trail))
                calcTrajectory(en);

            if (en instanceof Arrow && arrows.is(Particles.Trail))
                calcTrajectory(en);

            if (en instanceof ThrownExperienceBottle && xp.getValue())
                calcTrajectory(en);
        }
        if (players.getValue() == Players.Trail) {
            for (Player entity : mc.level.players()) {
                if (entity != mc.player && onlySelf.getValue())
                    continue;

                float alpha = color.getValue().getAlpha() / 255f;
                if (!((IEntity) entity).getTrails().isEmpty()) {
                    stack.pushPose();

                    WorldBatch bufferBuilder = WorldBatch.strip();

                    for (int i = 0; i < ((IEntity) entity).getTrails().size(); i++) {
                        Trail ctx = ((IEntity) entity).getTrails().get(i);
                        Vec3 pos = ctx.interpolate(Render3DEngine.getTickDelta());
                        bufferBuilder.addVertex(stack.last().pose(), (float) pos.x, (float) pos.y + down.getValue(), (float) pos.z).setColor(Render2DEngine.injectAlpha(((IEntity) entity).getTrails().get(i).color(), (int) ((alpha * ctx.animation(Render3DEngine.getTickDelta())) * 255)).getRGB());
                        bufferBuilder.addVertex(stack.last().pose(), (float) pos.x, (float) pos.y + width.getValue() + down.getValue(), (float) pos.z).setColor(Render2DEngine.injectAlpha(((IEntity) entity).getTrails().get(i).color(), (int) ((alpha * ctx.animation(Render3DEngine.getTickDelta())) * 255)).getRGB());
                    }

                    bufferBuilder.finish();

                    stack.popPose();
                }
            }
        } else if (players.getValue() == Players.Tail) {
            for (Player entity : mc.level.players()) {
                if (entity != mc.player && onlySelf.getValue())
                    continue;
                float alpha = color.getValue().getAlpha();
                Camera camera = mc.gameRenderer.mainCamera();
                stack.pushPose();
                WorldBatch bufferBuilder = WorldBatch.quads(TextureStorage.firefly);

                int size = ((IEntity) entity).getTrails().size();
                if (!((IEntity) entity).getTrails().isEmpty()) {
                    for (int i = 0; i < size; i++) {
                        Trail ctx = ((IEntity) entity).getTrails().get(i);
                        PoseStack matrices = new PoseStack();

                        Vec3 pos = ctx.interpolate(Render3DEngine.getTickDelta());
                        matrices.translate(pos.x, pos.y + 0.9f, pos.z);

                        matrices.mulPose(camera.rotation());
                        Matrix4f matrix = matrices.last().pose();

                        Color col = ctx.color();

                        float sc = 0.6f;

                        float colorFactor = (float) i / (float) size;
                        col = Render2DEngine.interpolateColorC(col, Color.WHITE, (float) Math.pow(1f - colorFactor, 2f));
                        float animPow = (float) ctx.animation(Render3DEngine.getTickDelta());
                        int animatedAlpha = (int) (alpha * animPow);

                        bufferBuilder.addVertex(matrix, -sc, sc, 0).setUv(0f, 1f).setColor(Render2DEngine.injectAlpha(col, animatedAlpha).getRGB());
                        bufferBuilder.addVertex(matrix, sc, sc, 0).setUv(1f, 1f).setColor(Render2DEngine.injectAlpha(col, animatedAlpha).getRGB());
                        bufferBuilder.addVertex(matrix, sc, -sc, 0).setUv(1f, 0).setColor(Render2DEngine.injectAlpha(col, animatedAlpha).getRGB());
                        bufferBuilder.addVertex(matrix, -sc, -sc, 0).setUv(0, 0).setColor(Render2DEngine.injectAlpha(col, animatedAlpha).getRGB());
                    }
                }
                bufferBuilder.finish();
                stack.popPose();
            }
        } else if (players.getValue() == Players.Cute) {
            for (Player entity : mc.level.players()) {
                if (entity != mc.player && onlySelf.getValue())
                    continue;

                float alpha = color.getValue().getAlpha() / 255f;
                if (!((IEntity) entity).getTrails().isEmpty()) {
                    stack.pushPose();

                    float step = (float) (mc.player.getBoundingBox().getYsize() / 5f);

                    WorldBatch bufferBuilder = WorldBatch.strip();


                    for (int i = 0; i < ((IEntity) entity).getTrails().size(); i++) {
                        Trail ctx = ((IEntity) entity).getTrails().get(i);
                        Vec3 pos = ctx.interpolate(Render3DEngine.getTickDelta());
                        bufferBuilder.addVertex(stack.last().pose(), (float) pos.x, (float) pos.y, (float) pos.z).setColor(Render2DEngine.injectAlpha(new Color(69, 221, 255), (int) ((alpha * ctx.animation(Render3DEngine.getTickDelta())) * 255)).getRGB());
                        bufferBuilder.addVertex(stack.last().pose(), (float) pos.x, (float) pos.y + step, (float) pos.z).setColor(Render2DEngine.injectAlpha(new Color(69, 221, 255), (int) ((alpha * ctx.animation(Render3DEngine.getTickDelta())) * 255)).getRGB());
                    }
                    bufferBuilder.finish();

                    bufferBuilder = WorldBatch.strip();
                    for (int i = 0; i < ((IEntity) entity).getTrails().size(); i++) {
                        Trail ctx = ((IEntity) entity).getTrails().get(i);
                        Vec3 pos = ctx.interpolate(Render3DEngine.getTickDelta());
                        bufferBuilder.addVertex(stack.last().pose(), (float) pos.x, (float) pos.y + step, (float) pos.z).setColor(Render2DEngine.injectAlpha(new Color(248, 139, 160), (int) ((alpha * ctx.animation(Render3DEngine.getTickDelta())) * 255)).getRGB());
                        bufferBuilder.addVertex(stack.last().pose(), (float) pos.x, (float) pos.y + step * 2, (float) pos.z).setColor(Render2DEngine.injectAlpha(new Color(248, 139, 160), (int) ((alpha * ctx.animation(Render3DEngine.getTickDelta())) * 255)).getRGB());
                    }
                    bufferBuilder.finish();

                    bufferBuilder = WorldBatch.strip();
                    for (int i = 0; i < ((IEntity) entity).getTrails().size(); i++) {
                        Trail ctx = ((IEntity) entity).getTrails().get(i);
                        Vec3 pos = ctx.interpolate(Render3DEngine.getTickDelta());
                        bufferBuilder.addVertex(stack.last().pose(), (float) pos.x, (float) pos.y + step * 2, (float) pos.z).setColor(Render2DEngine.injectAlpha(new Color(255, 255, 255), (int) ((alpha * ctx.animation(Render3DEngine.getTickDelta())) * 255)).getRGB());
                        bufferBuilder.addVertex(stack.last().pose(), (float) pos.x, (float) pos.y + step * 3, (float) pos.z).setColor(Render2DEngine.injectAlpha(new Color(255, 255, 255), (int) ((alpha * ctx.animation(Render3DEngine.getTickDelta())) * 255)).getRGB());
                    }
                    bufferBuilder.finish();

                    bufferBuilder = WorldBatch.strip();
                    for (int i = 0; i < ((IEntity) entity).getTrails().size(); i++) {
                        Trail ctx = ((IEntity) entity).getTrails().get(i);
                        Vec3 pos = ctx.interpolate(Render3DEngine.getTickDelta());
                        bufferBuilder.addVertex(stack.last().pose(), (float) pos.x, (float) pos.y + step * 3, (float) pos.z).setColor(Render2DEngine.injectAlpha(new Color(248, 139, 160), (int) ((alpha * ctx.animation(Render3DEngine.getTickDelta())) * 255)).getRGB());
                        bufferBuilder.addVertex(stack.last().pose(), (float) pos.x, (float) pos.y + step * 4, (float) pos.z).setColor(Render2DEngine.injectAlpha(new Color(248, 139, 160), (int) ((alpha * ctx.animation(Render3DEngine.getTickDelta())) * 255)).getRGB());
                    }
                    bufferBuilder.finish();

                    bufferBuilder = WorldBatch.strip();
                    for (int i = 0; i < ((IEntity) entity).getTrails().size(); i++) {
                        Trail ctx = ((IEntity) entity).getTrails().get(i);
                        Vec3 pos = ctx.interpolate(Render3DEngine.getTickDelta());
                        bufferBuilder.addVertex(stack.last().pose(), (float) pos.x, (float) pos.y + step * 4, (float) pos.z).setColor(Render2DEngine.injectAlpha(new Color(69, 221, 255), (int) ((alpha * ctx.animation(Render3DEngine.getTickDelta())) * 255)).getRGB());
                        bufferBuilder.addVertex(stack.last().pose(), (float) pos.x, (float) pos.y + step * 5, (float) pos.z).setColor(Render2DEngine.injectAlpha(new Color(69, 221, 255), (int) ((alpha * ctx.animation(Render3DEngine.getTickDelta())) * 255)).getRGB());
                    }
                    bufferBuilder.finish();

                    stack.popPose();
                }
            }
        }

        if (!particles.isEmpty()) {


            var texture = switch (mode.getValue()) {
                case Stars -> TextureStorage.star;
                case Hearts -> TextureStorage.heart;
                default -> TextureStorage.firefly;
            };
            WorldBatch bufferBuilder = WorldBatch.quads(texture);

            if (mc.player != null && mc.level != null)
                particles.forEach(p -> p.render(stack, bufferBuilder));

            bufferBuilder.finish();
        }
    }

    @Override
    public void onUpdate() {
        Color c = lmode.getValue() == Mode.Sync ? HudEditor.getColor(mc.player.tickCount % 360) : lcolor.getValue().getColorObject();

        for (Player player : mc.level.players()) {
            if (onlySelf.getValue() && player != mc.player) continue;
            if (player.position().z() != player.zo || player.position().x() != player.xo) {
                ((IEntity) player).getTrails().add(new Trail(new Vec3(player.xo, player.yo, player.zo), player.position(), c));
                if (players.is(Players.Particles)) {
                    for (int i = 0; i < amount.getValue(); i++) {
                        particles.add(new Particle(player.getX(), MathUtility.random((float) (player.getY() + player.getBbHeight()), (float) player.getY()), player.getZ(), c));
                    }
                }
            }
            ((IEntity) player).getTrails().removeIf(Trail::update);

        }

        for (Entity en : Managers.ASYNC.getAsyncEntities()) {
            if (en instanceof Arrow ae && (ae.yo != ae.getY()) && arrows.is(Particles.Particles))
                for (int i = 0; i < 5; i++)
                    particles.add(new Particle(en.getX(), en.getY(), en.getZ(), HudEditor.getColor(mc.player.tickCount)));

            if (en instanceof ThrownEnderpearl && pearls.is(Particles.Particles))
                for (int i = 0; i < 5; i++)
                    particles.add(new Particle(en.getX(), en.getY(), en.getZ(), HudEditor.getColor(mc.player.tickCount)));
        }

        if (Managers.PLAYER.currentPlayerSpeed != 0) {
            ((IEntity) mc.player).getTrails().add(new Trail(new Vec3(mc.player.xo, mc.player.yo, mc.player.zo), mc.player.position(), c));
            if (players.is(Players.Particles)) {
                for (int i = 0; i < amount.getValue(); i++) {
                    particles.add(new Particle(mc.player.getX(), MathUtility.random((float) (mc.player.getY() + mc.player.getBbHeight()), (float) mc.player.getY()), mc.player.getZ(), c));
                }
            }
        }
        particles.removeIf(particle -> System.currentTimeMillis() - particle.time > 1000f * lifeTime.getValue());
        if (particles.size() > MAX_PARTICLES)
            particles.subList(0, particles.size() - MAX_PARTICLES).clear();
    }

    @Override
    public void onDisable() {
        clearTrails();
    }

    @Override
    public void onLogout() {
        clearTrails();
    }

    private void clearTrails() {
        particles.clear();
        if (mc.level != null)
            for (Player player : mc.level.players())
                ((IEntity) player).getTrails().clear();
    }

    public static class Trail {
        private final Vec3 from;
        private final Vec3 to;
        private final Color color;
        private int ticks, prevTicks;

        public Trail(Vec3 from, Vec3 to, Color color) {
            this.from = from;
            this.to = to;
            this.ticks = 10;
            this.color = color;
        }

        public Vec3 interpolate(float pt) {
            double x = from.x + ((to.x - from.x) * pt) - mc.gameRenderer.mainCamera().position().x();
            double y = from.y + ((to.y - from.y) * pt) - mc.gameRenderer.mainCamera().position().y();
            double z = from.z + ((to.z - from.z) * pt) - mc.gameRenderer.mainCamera().position().z();
            return new Vec3(x, y, z);
        }

        public double animation(float pt) {
            return (this.prevTicks + (this.ticks - this.prevTicks) * pt) / 10.;
        }

        public boolean update() {
            this.prevTicks = this.ticks;
            return this.ticks-- <= 0;
        }

        public Color color() {
            return color;
        }
    }

    private void calcTrajectory(Entity e) {
        double motionX = e.getDeltaMovement().x;
        double motionY = e.getDeltaMovement().y;
        double motionZ = e.getDeltaMovement().z;
        double x = e.getX();
        double y = e.getY();
        double z = e.getZ();
        Vec3 lastPos = new Vec3(x, y, z);
        for (int i = 0; i < 300; i++) {
            lastPos = new Vec3(x, y, z);
            x += motionX;
            y += motionY;
            z += motionZ;
            if (mc.level.getBlockState(new BlockPos((int) x, (int) y, (int) z)).getBlock() == Blocks.WATER) {
                motionX *= 0.8;
                motionY *= 0.8;
                motionZ *= 0.8;
            } else {
                motionX *= 0.99;
                motionY *= 0.99;
                motionZ *= 0.99;
            }
            if (e instanceof Arrow) {
                motionY -= 0.05000000074505806;
            } else {
                motionY -= 0.03f;
            }
            Vec3 pos = new Vec3(x, y, z);

            HitResult hit = mc.level.clip(new ClipContext(lastPos, pos, ClipContext.Block.OUTLINE, ClipContext.Fluid.NONE, mc.player));
            if (hit != null && (hit.getType() == HitResult.Type.ENTITY || hit.getType() == HitResult.Type.BLOCK)) break;

            if (y <= -65) break;
            if (e.getDeltaMovement().x == 0 && e.getDeltaMovement().y == 0 && e.getDeltaMovement().z == 0) continue;

            int alpha = (int) MathUtility.clamp((255f * (i / 8f)), 0, 255);

            Render3DEngine.drawLine(lastPos, pos, lmode.getValue() == Mode.Sync ? Render2DEngine.injectAlpha(HudEditor.getColor(i * 5), alpha) : Render2DEngine.injectAlpha(lcolor.getValue().getColorObject(), alpha));
        }
    }

    public class Particle {
        double x;
        double y;
        double z;
        double motionX;
        double motionY;
        double motionZ;
        long time;
        Color color;

        public Particle(double x, double y, double z, Color color) {
            this.x = x;
            this.y = y;
            this.z = z;
            motionX = MathUtility.random(-(float) speed.getValue() / 200f, (float) speed.getValue() / 200f);
            motionY = MathUtility.random(-(float) speed.getValue() / 200f, (float) speed.getValue() / 200f);
            motionZ = MathUtility.random(-(float) speed.getValue() / 200f, (float) speed.getValue() / 200f);
            time = System.currentTimeMillis();
            this.color = color;
        }

        public void update() {
            double sp = starsScale.getValue() / 10f;
            x += motionX;
            y += motionY;
            z += motionZ;

            if (posBlock(x, y - starsScale.getValue() / 10f, z)) {
                motionY = -motionY / 1.1;
            } else {
                if (posBlock(x, y, z)
                        || posBlock(x - sp, y, z - sp)
                        || posBlock(x + sp, y, z + sp)
                        || posBlock(x + sp, y, z - sp)
                        || posBlock(x - sp, y, z + sp)
                        || posBlock(x + sp, y, z)
                        || posBlock(x - sp, y, z)
                        || posBlock(x, y, z - sp)
                        || posBlock(x, y, z + sp)
                ) {
                    motionX = -motionX;
                    motionZ = -motionZ;
                }
            }

            if (physics.getValue() == HitParticles.Physics.Fall) motionY -= 0.0005f;
            motionX /= 1.005;
            motionZ /= 1.005;
            motionY /= 1.005;
        }

        public void render(PoseStack matrixStack, WorldBatch bufferBuilder) {
            update();
            float scale = starsScale.getValue() / 10f;
            final double posX = x - mc.gameRenderer.mainCamera().position().x();
            final double posY = y - mc.gameRenderer.mainCamera().position().y();
            final double posZ = z - mc.gameRenderer.mainCamera().position().z();

            Camera camera = mc.gameRenderer.mainCamera();

            PoseStack matrices = new PoseStack();
            matrices.translate(posX, posY, posZ);
            matrices.mulPose(camera.rotation());

            Matrix4f matrix = matrices.last().pose();

            float colorAnim = (float) (System.currentTimeMillis() - time) / (1000f * lifeTime.getValue());

            Color c = lmode.getValue() == Mode.Sync ? HudEditor.getColor((int) (360 * colorAnim)) : lcolor.getValue().getColorObject();

            bufferBuilder.addVertex(matrix, -scale / 2, scale, 0).setUv(0, 1).setColor(applyOpacity(c, 1f - colorAnim).getRGB());
            bufferBuilder.addVertex(matrix, scale, scale, 0).setUv(1, 1).setColor(applyOpacity(c, 1f - colorAnim).getRGB());
            bufferBuilder.addVertex(matrix, scale, -scale / 2, 0).setUv(1, 0).setColor(applyOpacity(c, 1f - colorAnim).getRGB());
            bufferBuilder.addVertex(matrix, -scale / 2, -scale / 2, 0).setUv(0, 0).setColor(applyOpacity(c, 1f - colorAnim).getRGB());
        }

        private boolean posBlock(double x, double y, double z) {
            Block b = mc.level.getBlockState(BlockPos.containing(x, y, z)).getBlock();
            return b != Blocks.AIR && b != Blocks.WATER && b != Blocks.LAVA;
        }
    }

    private enum Mode {
        Custom, Sync
    }

    private enum Players {
        Trail, Particles, Cute, Tail, None
    }

    private enum Particles {
        Trail, Particles, None
    }
}
