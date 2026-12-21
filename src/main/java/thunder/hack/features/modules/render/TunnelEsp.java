package thunder.hack.features.modules.render;

import thunder.hack.features.modules.Module;
import thunder.hack.setting.Setting;
import thunder.hack.setting.impl.ColorSetting;
import net.minecraft.client.multiplayer.ClientLevel;
import java.util.Comparator;
import thunder.hack.utility.render.Render2DEngine;
import thunder.hack.utility.render.Render3DEngine;
import com.mojang.blaze3d.vertex.PoseStack;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;

public class TunnelEsp extends Module {
    public TunnelEsp() {
        super("TunnelEsp", Category.RENDER);
    }

    private final Setting<ColorSetting> color = new Setting<>("Color", new ColorSetting(new Color(0xAE8A8AF6, true)));
    public Setting<Boolean> box = new Setting<>("Box", true);
    public Setting<Boolean> outline = new Setting<>("Outline", true);
    private final List<AABB> renderBoxes = new ArrayList<>();
    private final List<BlockPos> chunks = new ArrayList<>();
    private final List<AABB> nextBoxes = new ArrayList<>();
    private ClientLevel world;
    private BlockPos origin;
    private int chunkIndex;
    private int column;
    private int nextScan;

    @Override
    public void onRender3D(PoseStack stack) {
        if (world != mc.level || (!box.getValue() && !outline.getValue())) return;
        Color tint = color.getValue().getColorObject();
        Color border = Render2DEngine.injectAlpha(tint, 255);
        for (AABB bounds : renderBoxes) {
            if (box.getValue()) Render3DEngine.drawFilledBox(stack, bounds, tint);
            if (outline.getValue()) Render3DEngine.drawBoxOutline(bounds, border, 2);
        }
    }

    @Override
    public void onDisable() {
        renderBoxes.clear();
        chunks.clear();
        nextBoxes.clear();
        world = null;
        nextScan = 0;
    }

    @Override
    public void onLogout() {
        onDisable();
    }

    private void beginScan() {
        world = mc.level;
        origin = mc.player.blockPosition();
        chunkIndex = column = 0;
        chunks.clear();
        nextBoxes.clear();
        for (int x = (origin.getX() - 128) >> 4; x <= (origin.getX() + 127) >> 4; x++) {
            for (int z = (origin.getZ() - 128) >> 4; z <= (origin.getZ() + 127) >> 4; z++) {
                chunks.add(new BlockPos(x << 4, origin.getY(), z << 4));
            }
        }
        chunks.sort(Comparator.comparingDouble(pos -> pos.distSqr(origin)));
    }

    @Override
    public void onUpdate() {
        if (fullNullCheck()) return;
        if (world != mc.level || origin.distSqr(mc.player.blockPosition()) > 128 * 128) onDisable();
        if (chunks.isEmpty()) {
            if (mc.player.tickCount < nextScan) return;
            beginScan();
        }
        long deadline = System.nanoTime() + 1_000_000L;
        var pos = new BlockPos.MutableBlockPos();
        for (int budget = 96; budget > 0 && chunkIndex < chunks.size(); budget--) {
            BlockPos start = chunks.get(chunkIndex);
            var chunk = world.getChunkSource().getChunkNow(start.getX() >> 4, start.getZ() >> 4);
            if (chunk != null) {
                int x = start.getX() + (column & 15);
                int z = start.getZ() + (column >> 4);
                if (x >= origin.getX() - 128 && x < origin.getX() + 128
                        && z >= origin.getZ() - 128 && z < origin.getZ() + 128) {
                    for (int y = Math.max(0, world.getMinY()); y <= Math.min(120, world.getMaxY()); y++) {
                        var section = chunk.getSection(world.getSectionIndex(y));
                        if (section.hasOnlyAir() && (y & 15) != 0) {
                            y |= 15;
                            continue;
                        }
                        if (!section.getBlockState(x & 15, y & 15, z & 15).isAir()) continue;
                        pos.set(x, y, z);
                        int height = one_two(pos) ? 2 : one_one(pos) ? 1 : 0;
                        if (height == 0) continue;
                        var bounds = new AABB(x, y, z, x + 1, y + height, z + 1);
                        if (alreadyIn(bounds)) continue;
                        var tunnel = getFullBox(bounds, x, y, z, height - 1);
                        if (tunnel.getXsize() >= 5 || tunnel.getZsize() >= 5) {
                            nextBoxes.add(tunnel);
                            if (!renderBoxes.contains(tunnel)) renderBoxes.add(tunnel);
                        }
                    }
                }
            }
            if (chunk == null || ++column == 256) {
                chunkIndex++;
                column = 0;
            }
            if (System.nanoTime() >= deadline) break;
        }
        if (chunkIndex == chunks.size()) {
            renderBoxes.clear();
            renderBoxes.addAll(nextBoxes);
            nextBoxes.clear();
            chunks.clear();
            nextScan = mc.player.tickCount + 40;
        }
    }

    private AABB getFullBox(AABB raw, int x, int y, int z, int mode) {
        BlockPos rawCenter = new BlockPos(x, y, z);
        BlockPos checkBp1 = new BlockPos(x, y, z + 1);

        Function<BlockPos, Boolean> check = getCheckByMode(mode);

        while (checkBp1.distSqr(rawCenter) <= 256 * 256 && check.apply(checkBp1)) {
            raw = raw.setMaxZ(raw.maxZ + 1);
            checkBp1 = checkBp1.south();
        }

        BlockPos checkBp2 = new BlockPos(x + 1, y, z);
        while (checkBp2.distSqr(rawCenter) <= 256 * 256 && check.apply(checkBp2)) {
            raw = raw.setMaxX(raw.maxX + 1);
            checkBp2 = checkBp2.east();
        }

        BlockPos checkBp3 = new BlockPos(x, y, z - 1);
        while (checkBp3.distSqr(rawCenter) <= 256 * 256 && check.apply(checkBp3)) {
            raw = raw.setMinZ(raw.minZ - 1);
            checkBp3 = checkBp3.north();
        }

        BlockPos checkBp4 = new BlockPos(x - 1, y, z);
        while (checkBp4.distSqr(rawCenter) <= 256 * 256 && check.apply(checkBp4)) {
            raw = raw.setMinX(raw.minX - 1);
            checkBp4 = checkBp4.west();
        }

        return raw;
    }

    private Function<BlockPos, Boolean> getCheckByMode(int mode) {
        return switch (mode) {
            case 1 -> TunnelEsp::one_two;
            case 2 -> TunnelEsp::one_three;
            default -> TunnelEsp::one_one;
        };
    }

    private boolean alreadyIn(AABB box) {
        for (AABB box2 : nextBoxes) {
            if (box.intersects(box2))
                return true;
        }
        return false;
    }

    //1 x 2 check
    private static boolean one_three(BlockPos pos) {
        if (!isAir(pos) || !isAir(pos.above()) || !isAir(pos.above().above())) return false;
        if (isAir(pos.below()) || isAir(pos.above().above().above())) return false;

        if (isAir(pos.above().north()) && isAir(pos.above().south()))
            return !isAir(pos.above().east()) && !isAir(pos.above().west());

        if (isAir(pos.above().east()) && isAir(pos.above().west()))
            return !isAir(pos.above().north()) && !isAir(pos.above().south());

        return false;
    }

    //1 x 2 check
    private static boolean one_two(BlockPos pos) {
        if (!isAir(pos) || !isAir(pos.above())) return false;
        if (isAir(pos.below()) || isAir(pos.above().above())) return false;

        if (isAir(pos.north()) && isAir(pos.south()) && isAir(pos.above().north()) && isAir(pos.above().south()))
            return !isAir(pos.east()) && !isAir(pos.west()) && !isAir(pos.above().east()) && !isAir(pos.above().west());

        if (isAir(pos.east()) && isAir(pos.west()) && isAir(pos.above().east()) && isAir(pos.above().west()))
            return !isAir(pos.north()) && !isAir(pos.south()) && !isAir(pos.above().north()) && !isAir(pos.above().south());

        return false;
    }

    //1 x 1 check
    private static boolean one_one(BlockPos pos) {
        if (!isAir(pos)) return false;
        if (isAir(pos.below()) || isAir(pos.above())) return false;

        if (isAir(pos.north()) && isAir(pos.south()))
            return !isAir(pos.east()) && !isAir(pos.west()) && !isAir(pos.above().east()) && !isAir(pos.above().west());

        if (isAir(pos.east()) && isAir(pos.west()))
            return !isAir(pos.north()) && !isAir(pos.south());

        return false;
    }


    private static boolean isAir(BlockPos bp) {
        return mc.level.isEmptyBlock(bp);
    }
}
