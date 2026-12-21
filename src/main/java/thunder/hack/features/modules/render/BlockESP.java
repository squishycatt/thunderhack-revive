package thunder.hack.features.modules.render;

import com.mojang.blaze3d.vertex.PoseStack;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientChunkEvents;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.SectionPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BarrierBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CommandBlock;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import thunder.hack.features.modules.Module;
import thunder.hack.setting.Setting;
import thunder.hack.setting.impl.BooleanSettingGroup;
import thunder.hack.setting.impl.ColorSetting;
import thunder.hack.setting.impl.ItemSelectSetting;
import thunder.hack.utility.render.Render3DEngine;

import java.util.ArrayList;
import java.util.BitSet;
import java.util.Comparator;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

public class BlockESP extends Module {
    public BlockESP() {
        super("BlockESP", Category.RENDER);
        ClientChunkEvents.CHUNK_LOAD.register((world, chunk) -> invalidateChunk(world, chunk, true));
        ClientChunkEvents.CHUNK_UNLOAD.register((world, chunk) -> invalidateChunk(world, chunk, false));
    }

    public final Setting<ItemSelectSetting> selectedBlocks = new Setting<>("SelectedBlocks", new ItemSelectSetting(new ArrayList<>()));
    private final Setting<Integer> range = new Setting<>("Range", 100, 1, 128);
    private final Setting<BooleanSettingGroup> limit = new Setting<>("Limit", new BooleanSettingGroup(true));
    private final Setting<Integer> limitCount = new Setting<>("LimitCount", 50, 1, 2048).addToGroup(limit);
    private final Setting<ColorSetting> color = new Setting<>("Color", new ColorSetting(0xFF00FFFF));
    private final Setting<Boolean> illegals = new Setting<>("Illegals", true);
    private final Setting<Boolean> tracers = new Setting<>("Tracers", false);
    private final Setting<Boolean> fill = new Setting<>("Fill", true);
    private final Setting<Boolean> outline = new Setting<>("Outline", true);

    private static final int PALETTE_CHECKS_PER_TICK = 48;
    private static final int SECTION_SCANS_PER_TICK = 2;
    private final Map<Long, BitSet> indexed = new LinkedHashMap<>();
    private final Set<Long> emptySections = new HashSet<>();
    private final LinkedHashSet<Long> pending = new LinkedHashSet<>();
    private ClientLevel indexedWorld;
    private SectionRegion region;
    private Set<String> selectedIds = Set.of();
    private Set<Block> selected = Set.of();
    private boolean showSpecialBlocks;

    @Override public void onEnable() { clearIndex(); }
    @Override public void onDisable() { clearIndex(); }
    @Override public void onLogout() { clearIndex(); }

    private void clearIndex() {
        indexed.clear();
        emptySections.clear();
        pending.clear();
        indexedWorld = null;
        region = null;
    }

    @Override
    public void onUpdate() {
        if (fullNullCheck()) return;
        ClientLevel world = mc.level;
        Set<String> ids = Set.copyOf(selectedBlocks.getValue().getItemsById());
        boolean special = illegals.getValue();
        if (indexedWorld != world || showSpecialBlocks != special || !ids.equals(selectedIds)) {
            clearIndex();
            indexedWorld = world;
            showSpecialBlocks = special;
            selectedIds = ids;
            selected = BuiltInRegistries.BLOCK.stream()
                    .filter(block -> ids.contains(block.getDescriptionId().replace("block.minecraft.", "")))
                    .collect(Collectors.toUnmodifiableSet());
        }
        if (selected.isEmpty() && !showSpecialBlocks) return;

        BlockPos center = mc.player.blockPosition();
        int radius = range.getValue();
        var current = new SectionRegion((center.getX() - radius) >> 4, (center.getX() + radius) >> 4,
                Math.max(world.getMinSectionY(), (center.getY() - radius) >> 4),
                Math.min(world.getMaxSectionY(), (center.getY() + radius) >> 4),
                (center.getZ() - radius) >> 4, (center.getZ() + radius) >> 4);
        if (!current.equals(region)) updateRegion(current, SectionPos.of(center));
        scanPending(world);
    }

    private void updateRegion(SectionRegion current, SectionPos center) {
        region = current;
        indexed.keySet().removeIf(key -> !current.contains(key));
        emptySections.removeIf(key -> !current.contains(key));
        pending.removeIf(key -> !current.contains(key));

        var keys = new ArrayList<Long>();
        for (int x = current.minX; x <= current.maxX; x++) {
            for (int z = current.minZ; z <= current.maxZ; z++) {
                for (int y = current.minY; y <= current.maxY; y++) {
                    long key = SectionPos.asLong(x, y, z);
                    if (!indexed.containsKey(key) && !emptySections.contains(key) && !pending.contains(key)) keys.add(key);
                }
            }
        }
        keys.sort(Comparator.comparingInt(key -> Math.abs(SectionPos.x(key) - center.x())
                + Math.abs(SectionPos.y(key) - center.y()) + Math.abs(SectionPos.z(key) - center.z())));
        pending.addAll(keys);
    }

    public void invalidateBlock(ClientLevel world, BlockPos pos) {
        if (!isEnabled() || world != indexedWorld || region == null) return;
        long key = SectionPos.asLong(pos);
        if (!region.contains(key)) return;
        var bits = indexed.get(key);
        if (bits == null && !emptySections.contains(key)) {
            pending.addFirst(key);
            return;
        }
        var state = world.getBlockState(pos);
        Block block = state.getBlock();
        boolean matches = !state.isAir() && (selected.contains(block) || showSpecialBlocks
                && isSpecial(block, pos.getY(), world.dimension() == Level.NETHER));
        if (bits == null) {
            if (!matches) return;
            emptySections.remove(key);
            bits = new BitSet(4096);
            indexed.put(key, bits);
        }
        int index = ((pos.getY() & 15) << 8) | ((pos.getZ() & 15) << 4) | (pos.getX() & 15);
        bits.set(index, matches);
        if (bits.isEmpty()) {
            indexed.remove(key);
            emptySections.add(key);
        }
    }

    private void invalidateChunk(ClientLevel world, LevelChunk chunk, boolean loaded) {
        if (!isEnabled() || world != indexedWorld || region == null) return;
        var pos = chunk.getPos();
        for (int y = region.minY; y <= region.maxY; y++) {
            long key = SectionPos.asLong(pos.x(), y, pos.z());
            if (!region.contains(key)) continue;
            indexed.remove(key);
            emptySections.remove(key);
            if (loaded) pending.addFirst(key);
            else pending.remove(key);
        }
    }

    private void scanPending(ClientLevel world) {
        boolean nether = world.dimension() == Level.NETHER;
        int scans = 0;
        for (int checks = 0; checks < PALETTE_CHECKS_PER_TICK && !pending.isEmpty() && scans < SECTION_SCANS_PER_TICK; checks++) {
            long key = pending.removeFirst();
            int sectionY = SectionPos.y(key);
            var chunk = world.getChunkSource().getChunkNow(SectionPos.x(key), SectionPos.z(key));
            if (chunk == null) continue;
            var section = chunk.getSection(world.getSectionIndexFromSectionY(sectionY));
            int bottomY = SectionPos.sectionToBlockCoord(sectionY);
            boolean checkBedrock = showSpecialBlocks && (nether ? bottomY + 15 > 4 && (bottomY < 123 || bottomY + 15 > 127) : bottomY + 15 > 4);
            if (section.hasOnlyAir() || !section.maybeHas(state -> {
                Block block = state.getBlock();
                return selected.contains(block) || showSpecialBlocks
                        && (block instanceof CommandBlock || block instanceof BarrierBlock || checkBedrock && block == Blocks.BEDROCK);
            })) {
                emptySections.add(key);
                continue;
            }
            scans++;
            var hits = new BitSet(4096);
            for (int y = 0; y < 16; y++) {
                for (int z = 0; z < 16; z++) {
                    for (int x = 0; x < 16; x++) {
                        var state = section.getBlockState(x, y, z);
                        Block block = state.getBlock();
                        if (!state.isAir() && (selected.contains(block) || showSpecialBlocks && isSpecial(block, bottomY + y, nether))) {
                            hits.set((y << 8) | (z << 4) | x);
                        }
                    }
                }
            }
            if (hits.isEmpty()) emptySections.add(key);
            else indexed.put(key, hits);
        }
    }

    @Override
    public void onRender3D(PoseStack stack) {
        if (fullNullCheck() || indexedWorld != mc.level || (!fill.getValue() && !outline.getValue())) return;

        Vec3 center = mc.player.position();
        double rangeSquared = range.getPow2Value();
        var boxColor = color.getValue().getColorObject();
        int max = limit.getValue().isEnabled() ? limitCount.getValue() : Integer.MAX_VALUE;
        var camera = mc.gameRenderer.mainCamera();
        Vec3 traceStart = tracers.getValue() && mc.getCameraEntity() != null ? new Vec3(0, 0, 75)
                .xRot(-(float) Math.toRadians(camera.xRot()))
                .yRot(-(float) Math.toRadians(camera.yRot()))
                .add(mc.getCameraEntity().getEyePosition()) : null;

        for (var entry : indexed.entrySet()) {
            BitSet hits = entry.getValue();
            long key = entry.getKey();
            int baseX = SectionPos.sectionToBlockCoord(SectionPos.x(key));
            int baseY = SectionPos.sectionToBlockCoord(SectionPos.y(key));
            int baseZ = SectionPos.sectionToBlockCoord(SectionPos.z(key));
            for (int i = hits.nextSetBit(0); i >= 0; i = hits.nextSetBit(i + 1)) {
                int x = baseX + (i & 15);
                int y = baseY + (i >>> 8);
                int z = baseZ + ((i >>> 4) & 15);
                if (center.distanceToSqr(x + 0.5, y + 0.5, z + 0.5) > rangeSquared) continue;
                AABB box = new AABB(x, y, z, x + 1, y + 1, z + 1);
                if (fill.getValue()) Render3DEngine.drawFilledBox(stack, box, boxColor);
                if (outline.getValue()) Render3DEngine.drawBoxOutline(box, boxColor, 2f);
                if (traceStart != null) Render3DEngine.drawLineDebug(traceStart, box.getCenter(), boxColor);
                if (--max == 0) return;
            }
        }
    }

    private static boolean isSpecial(Block block, int y, boolean nether) {
        if (block instanceof CommandBlock || block instanceof BarrierBlock) return true;
        return block == Blocks.BEDROCK && (nether ? y > 127 || (y > 4 && y < 123) : y > 4);
    }

    private record SectionRegion(int minX, int maxX, int minY, int maxY, int minZ, int maxZ) {
        boolean contains(long key) {
            int x = SectionPos.x(key);
            int y = SectionPos.y(key);
            int z = SectionPos.z(key);
            return x >= minX && x <= maxX && y >= minY && y <= maxY && z >= minZ && z <= maxZ;
        }
    }
}
