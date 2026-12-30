package thunder.hack.features.modules.render;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.world.level.block.entity.BlockEntityTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.decoration.ItemFrame;
import net.minecraft.world.entity.vehicle.minecart.MinecartChest;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import net.minecraft.world.level.block.entity.AbstractFurnaceBlockEntity;
import net.minecraft.world.level.block.entity.BarrelBlockEntity;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;
import net.minecraft.world.level.block.entity.EnderChestBlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.entity.ShulkerBoxBlockEntity;
import net.minecraft.world.level.block.entity.TrappedChestBlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import org.jetbrains.annotations.Nullable;
import thunder.hack.core.Managers;
import thunder.hack.features.modules.Module;
import thunder.hack.setting.Setting;
import thunder.hack.setting.impl.ColorSetting;
import thunder.hack.utility.render.Render2DEngine;
import thunder.hack.utility.render.Render3DEngine;
import com.mojang.blaze3d.vertex.PoseStack;
import java.awt.*;
import java.util.ArrayList;
import java.util.List;

public class StorageEsp extends Module {
    public StorageEsp() {
        super("StorageEsp", Category.RENDER);
    }

    public final Setting<Boolean> outline = new Setting<>("Outline", true);
    public final Setting<Boolean> fill = new Setting<>("Fill", true);
    public final Setting<Float> range = new Setting<>("Range", 256f, 16f, 512f);
    public final Setting<Float> outlineWidth = new Setting<>("OutlineWidth", 1f, 0.5f, 5f, v -> outline.getValue());
    public final Setting<Boolean> distanceFade = new Setting<>("DistanceFade", false);

    public final Setting<Boolean> chest = new Setting<>("Chest", true);
    public final Setting<Boolean> trappedChest = new Setting<>("Trapped Chest", true);
    public final Setting<Boolean> dispenser = new Setting<>("Dispenser", false);
    public final Setting<Boolean> shulker = new Setting<>("Shulker", true);
    public final Setting<Boolean> echest = new Setting<>("Ender Chest", true);
    public final Setting<Boolean> furnace = new Setting<>("Furnace", false);
    public final Setting<Boolean> hopper = new Setting<>("Hopper", false);
    public final Setting<Boolean> barrels = new Setting<>("Barrel", false);

    public final Setting<Boolean> cart = new Setting<>("Minecart", false);
    public final Setting<Boolean> frame = new Setting<>("ItemFrame", false);
    private final Setting<ColorSetting> chestColor = new Setting<>("ChestColor", new ColorSetting(0x8800FF00));
    private final Setting<ColorSetting> trappedChestColor = new Setting<>("TrappedChestColor", new ColorSetting(0x8800FF00));
    private final Setting<ColorSetting> shulkColor = new Setting<>("ShulkerColor", new ColorSetting(0x8800FF00));
    private final Setting<ColorSetting> echestColor = new Setting<>("EChestColor", new ColorSetting(0x8800FF00));
    private final Setting<ColorSetting> frameColor = new Setting<>("FrameColor", new ColorSetting(0x8800FF00));
    private final Setting<ColorSetting> shulkerframeColor = new Setting<>("ShulkFrameColor", new ColorSetting(0x8800FF00));
    private final Setting<ColorSetting> furnaceColor = new Setting<>("FurnaceColor", new ColorSetting(0x8800FF00));
    private final Setting<ColorSetting> hopperColor = new Setting<>("HopperColor", new ColorSetting(0x8800FF00));
    private final Setting<ColorSetting> dispenserColor = new Setting<>("DispenserColor", new ColorSetting(0x8800FF00));
    private final Setting<ColorSetting> barrelColor = new Setting<>("BarrelColor", new ColorSetting(0x8800FF00));
    private final Setting<ColorSetting> minecartColor = new Setting<>("MinecartColor", new ColorSetting(0x8800FF00));
    private ClientLevel snapshotWorld;
    private List<BlockEntity> snapshot = List.of();
    private int snapshotTick;

    @Override
    public void onEnable() {
        refreshSnapshot();
    }

    @Override
    public void onUpdate() {
        if (!fullNullCheck() && (snapshotWorld != mc.level || mc.player.tickCount < snapshotTick
                || mc.player.tickCount - snapshotTick >= 10)) {
            refreshSnapshot();
        }
    }

    @Override
    public void onDisable() {
        snapshotWorld = null;
        snapshot = List.of();
    }

    @Override
    public void onLogout() {
        onDisable();
    }

    public static List<BlockEntity> renderSnapshot() {
        var storage = thunder.hack.core.manager.client.ModuleManager.storageEsp;
        if (fullNullCheck()) return List.of();
        storage.onUpdate();
        return storage.snapshot;
    }

    private void refreshSnapshot() {
        if (fullNullCheck()) return;
        snapshotWorld = mc.level;
        snapshotTick = mc.player.tickCount;
        List<BlockEntity> found = getBlockEntities();
        double max = range.getValue();
        found.removeIf(be -> be.getBlockPos().distSqr(mc.player.blockPosition()) > max * max);
        snapshot = found;
    }

    public void onRender3D(PoseStack stack) {
        if (mc.gui.hud.isHidden() || snapshotWorld != mc.level || (!fill.getValue() && !outline.getValue())) return;
        for (BlockEntity blockEntity : snapshot) {
            if (blockEntity.isRemoved()) continue;
            Color color = getColor(blockEntity);

            if (color == null) continue;

            AABB box = blockEntity instanceof ChestBlockEntity || blockEntity instanceof EnderChestBlockEntity ? new AABB(
                    blockEntity.getBlockPos().getX() + 0.06,
                    blockEntity.getBlockPos().getY(),
                    blockEntity.getBlockPos().getZ() + 0.06,
                    (blockEntity.getBlockPos().getX() + 0.94),
                    (blockEntity.getBlockPos().getY() - 0.125 + 1),
                    (blockEntity.getBlockPos().getZ() + 0.94)
            ) : new AABB(blockEntity.getBlockPos());
            Color rendered = fadeColor(color, box.getCenter());
            if (fill.getValue()) Render3DEngine.drawFilledBox(stack, box, rendered);
            if (outline.getValue()) {
                Color outlineColor = distanceFade.getValue() ? rendered : Render2DEngine.injectAlpha(rendered, 255);
                Render3DEngine.drawBoxOutline(box, outlineColor, outlineWidth.getValue());
            }
        }

        if (!frame.getValue() && !cart.getValue()) return;
        for (Entity ent : Managers.ASYNC.getAsyncEntities()) {
            if (ent instanceof ItemFrame iframe && frame.getValue() && inRange(iframe)) {
                Color frameColor1 = frameColor.getValue().getColorObject();
                if (iframe.getItem().getItem() instanceof BlockItem bitem && bitem.getBlock() instanceof ShulkerBoxBlock)
                    frameColor1 = shulkerframeColor.getValue().getColorObject();
                frameColor1 = fadeColor(frameColor1, iframe.getBoundingBox().getCenter());

                if (fill.getValue())
                    Render3DEngine.drawFilledBox(stack, iframe.getBoundingBox(), frameColor1);

                if (outline.getValue())
                    Render3DEngine.drawBoxOutline(iframe.getBoundingBox(), distanceFade.getValue() ? frameColor1 : Render2DEngine.injectAlpha(frameColor1, 255), outlineWidth.getValue());
            }

            if (ent instanceof MinecartChest mcart && cart.getValue() && inRange(mcart)) {
                Color cartColor = fadeColor(minecartColor.getValue().getColorObject(), mcart.getBoundingBox().getCenter());
                if (fill.getValue())
                    Render3DEngine.drawFilledBox(stack, mcart.getBoundingBox(), cartColor);

                if (outline.getValue())
                    Render3DEngine.drawBoxOutline(mcart.getBoundingBox(), distanceFade.getValue() ? cartColor : Render2DEngine.injectAlpha(cartColor, 255), outlineWidth.getValue());
            }
        }
    }

    private Color fadeColor(Color color, net.minecraft.world.phys.Vec3 pos) {
        if (!distanceFade.getValue()) return color;
        double distance = mc.player.position().distanceTo(pos);
        double factor = Math.max(0.15, Math.min(1.0, 1.0 - distance / range.getValue()));
        return Render2DEngine.injectAlpha(color, (int) (color.getAlpha() * factor));
    }

    private boolean inRange(Entity entity) {
        double max = range.getValue();
        return mc.player.distanceToSqr(entity) <= max * max;
    }

    @Nullable
    private Color getColor(BlockEntity bEnt) {
        Color color = null;

        if (bEnt instanceof TrappedChestBlockEntity && trappedChest.getValue())
            color = trappedChestColor.getValue().getColorObject();
        else if (bEnt instanceof ChestBlockEntity && chest.getValue() && bEnt.getType() != BlockEntityTypes.TRAPPED_CHEST)
            color = chestColor.getValue().getColorObject();
        else if (bEnt instanceof EnderChestBlockEntity && echest.getValue())
            color = echestColor.getValue().getColorObject();
        else if (bEnt instanceof BarrelBlockEntity && barrels.getValue())
            color = barrelColor.getValue().getColorObject();
        else if (bEnt instanceof ShulkerBoxBlockEntity && shulker.getValue())
            color = shulkColor.getValue().getColorObject();
        else if (bEnt instanceof AbstractFurnaceBlockEntity && furnace.getValue())
            color = furnaceColor.getValue().getColorObject();
        else if (bEnt instanceof DispenserBlockEntity && dispenser.getValue())
            color = dispenserColor.getValue().getColorObject();
        else if (bEnt instanceof HopperBlockEntity && hopper.getValue())
            color = hopperColor.getValue().getColorObject();

        return color;
    }

    public static List<BlockEntity> getBlockEntities() {
        List<BlockEntity> list = new ArrayList<>();
        for (LevelChunk chunk : getLoadedChunks())
            list.addAll(chunk.getBlockEntities().values());

        return list;
    }

    public static List<LevelChunk> getLoadedChunks() {
        List<LevelChunk> chunks = new ArrayList<>();
        if (fullNullCheck()) return chunks;
        int viewDist = mc.options.renderDistance().get();
        var center = mc.player.chunkPosition();
        for (int x = -viewDist; x <= viewDist; x++) {
            for (int z = -viewDist; z <= viewDist; z++) {
                LevelChunk chunk = mc.level.getChunkSource().getChunkNow(center.x() + x, center.z() + z);

                if (chunk != null) chunks.add(chunk);
            }
        }
        return chunks;
    }
}
