package thunder.hack.utility.mapart;

import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;
import thunder.hack.features.modules.Module;
import thunder.hack.features.modules.player.MapArt;
import thunder.hack.utility.player.InteractionUtility;
import thunder.hack.utility.player.InventoryUtility;

import static thunder.hack.features.modules.Module.mc;

final class ArtPlacement {
    enum Result { Correct, Sent, Unloaded, Limits, Occupied, Reach, Face, Missing, Turning, Unsafe,
        Unknown, Permission, Inventory, Mining, State }

    private final MapArt options;
    private BlockPos mining, aiming;
    private int miningTicks, sideIndex;
    private static final Direction[] SIDES = Direction.values();
    private int originalSlot = -1;

    ArtPlacement(MapArt options) {
        this.options = options;
    }

    void release() {
        aiming = null;
        stopMining();
        if (originalSlot >= 0 && mc.player != null && mc.gameMode != null && mc.getConnection() != null)
            InventoryUtility.switchTo(originalSlot);
        originalSlot = -1;
    }

    private void stopMining() {
        if (mining != null && mc.gameMode != null && mc.player != null && mc.level != null)
            mc.gameMode.stopDestroyBlock();
        mining = null;
        miningTicks = 0;
    }

    static Result check(BlockPos pos) {
        if (!mc.level.isInWorldBounds(pos) || !mc.level.getWorldBorder().isWithinBounds(pos)) return Result.Limits;
        return mc.level.hasChunkAt(pos) ? null : Result.Unloaded;
    }

    static int available(Item item) {
        int count = 0;
        for (int i = 0; i < 36; i++) {
            var stack = mc.player.getInventory().getItem(i);
            if (stack.is(item)) count += stack.getCount();
        }
        return count;
    }

    private Result select(Item item) {
        if (!(item instanceof BlockItem) || item == Items.AIR) return Result.Unknown;
        var inv = mc.player.getInventory();
        if (inv.getSelectedItem().is(item)) return null;
        if (mc.player.containerMenu != mc.player.inventoryMenu || !mc.player.containerMenu.getCarried().isEmpty())
            return Result.Inventory;
        if (originalSlot == -1) originalSlot = inv.getSelectedSlot();
        for (int i = 0; i < 36; i++) {
            if (!inv.getItem(i).is(item)) continue;
            if (i < 9) InventoryUtility.switchTo(i);
            else {
                if (!options.refill.getValue()) return Result.Inventory;
                Module.clickSlot(i, inv.getSelectedSlot(), ContainerInput.SWAP);
            }
            return inv.getSelectedItem().is(item) ? null : Result.Inventory;
        }
        if (creative()) {
            for (int i = 0; i < 9; i++) {
                if (!inv.getItem(i).isEmpty()) continue;
                inv.setItem(i, item.getDefaultInstance());
                mc.gameMode.handleCreativeModeItemAdd(inv.getItem(i), 36 + i);
                InventoryUtility.switchTo(i);
                return null;
            }
            return Result.Inventory;
        }
        return Result.Missing;
    }

    boolean creative() {
        return options.creative.getValue() && mc.player.isCreative();
    }

    Result tryPlace(BlockPos pos, BlockState wanted) {
        if (mining != null && (!pos.equals(mining) || !options.replace.getValue())) stopMining();
        Result blocked = check(pos);
        if (blocked != null) return blocked;
        if (wanted == null) return Result.Unknown;
        BlockState actual = mc.level.getBlockState(pos);
        if (actual == wanted) return Result.Correct;
        if (mc.player.getBoundingBox().inflate(0.05).intersects(new AABB(pos))) return Result.Unsafe;
        boolean occupied = !actual.canBeReplaced();
        if (occupied && !options.replace.getValue()) return Result.Occupied;
        if (occupied && (mc.player.getBoundingBox().move(0, -0.5, 0).intersects(new AABB(pos))
                || actual.hasBlockEntity() || actual.getDestroySpeed(mc.level, pos) < 0)) return Result.Unsafe;
        if (creative() && options.commands.getValue()) {
            // The server only sends available command nodes to the client.
            if (mc.player.connection.getCommands().getRoot().getChild("setblock") == null) return Result.Permission;
            mc.player.connection.sendCommand("setblock " + pos.getX() + " " + pos.getY() + " " + pos.getZ()
                    + " " + BlockStateParser.serialize(wanted) + (options.replace.getValue() ? " replace" : " keep"));
            return Result.Sent;
        }
        if (!mc.player.isWithinBlockInteractionRange(pos, 0)) return Result.Reach;
        if (occupied) {
            if (mining != null && ++miningTicks > 240) {
                stopMining();
                return Result.Occupied;
            }
            // Never remove an obstacle for a material we cannot put back.
            if (!(wanted.getBlock().asItem() instanceof BlockItem)) return Result.Unknown;
            if (!creative() && available(wanted.getBlock().asItem()) == 0) return Result.Missing;
            BlockHitResult hit = InteractionUtility.visibleFace(pos, null);
            if (hit == null) return Result.Face;
            if (!turn(hit)) return Result.Turning;
            if (!pos.equals(mining)) {
                if (!mc.gameMode.startDestroyBlock(pos, hit.getDirection())) return Result.Occupied;
                mining = pos;
            } else mc.gameMode.continueDestroyBlock(pos, hit.getDirection());
            mc.player.swing(InteractionHand.MAIN_HAND);
            if (mc.level.getBlockState(pos).canBeReplaced()) stopMining();
            return Result.Mining;
        }
        if (!wanted.canSurvive(mc.level, pos) || !mc.level.isUnobstructed(wanted, pos,
                net.minecraft.world.phys.shapes.CollisionContext.empty())) return Result.Face;
        boolean wrongState = false;
        // Continue a smoothed turn on its chosen face. Restarting at DOWN each tick can
        // oscillate forever between two faces when the first predicts the wrong state.
        int start = pos.equals(aiming) ? sideIndex : 0;
        aiming = null;
        for (int i = start; i < SIDES.length; i++) {
            Direction side = SIDES[i];
            BlockPos neighbor = pos.relative(side);
            if (check(neighbor) != null || mc.level.getBlockState(neighbor).canBeReplaced()) continue;
            BlockHitResult hit = InteractionUtility.visibleFace(neighbor, side.getOpposite());
            if (hit == null) continue;
            Result selection = select(wanted.getBlock().asItem());
            if (selection != null) return selection;
            if (!turn(hit)) {
                aiming = pos;
                sideIndex = i;
                return Result.Turning;
            }
            var hand = InteractionHand.MAIN_HAND;
            var context = new BlockPlaceContext(mc.player, hand, mc.player.getMainHandItem(), hit);
            if (!context.canPlace() || !context.getClickedPos().equals(pos)) continue;
            if (wanted.getBlock().getStateForPlacement(context) != wanted) {
                wrongState = true;
                continue;
            }
            boolean sneak = !mc.player.isShiftKeyDown() &&
                    (InteractionUtility.needSneak(mc.level.getBlockState(neighbor).getBlock())
                            || mc.level.getBlockState(neighbor).hasBlockEntity());
            try {
                if (sneak) {
                    InteractionUtility.setSneaking(true);
                    mc.player.setShiftKeyDown(true);
                }
                if (!mc.gameMode.useItemOn(mc.player, hand, hit).consumesAction()) return Result.Face;
                mc.player.swing(hand);
                return Result.Sent;
            } finally {
                if (sneak) {
                    mc.player.setShiftKeyDown(false);
                    InteractionUtility.setSneaking(false);
                }
            }
        }
        return wrongState ? Result.State : Result.Face;
    }

    private boolean turn(BlockHitResult hit) {
        float[] angle = InteractionUtility.calculateAngle(hit.getLocation());
        float yaw = mc.player.getYRot(), pitch = mc.player.getXRot();
        float step = options.angleStep.getValue();
        if (!options.silent.getValue()) {
            mc.player.setYRot(Mth.approachDegrees(yaw, angle[0], step));
            mc.player.setXRot(Mth.approachDegrees(pitch, angle[1], step));
            if (Math.abs(Mth.wrapDegrees(yaw - angle[0])) > step || Math.abs(pitch - angle[1]) > step)
                return false;
        }
        mc.player.connection.send(new ServerboundMovePlayerPacket.Rot(angle[0], angle[1],
                mc.player.onGround(), mc.player.horizontalCollision));
        return true;
    }
}
