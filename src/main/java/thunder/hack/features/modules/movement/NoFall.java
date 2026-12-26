package thunder.hack.features.modules.movement;

import meteordevelopment.orbit.EventHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Items;
import thunder.hack.events.impl.EventSync;
import thunder.hack.events.impl.EventTick;
import thunder.hack.events.impl.PacketEvent;
import thunder.hack.features.modules.Module;
import thunder.hack.injection.accesors.IPlayerMoveC2SPacket;
import thunder.hack.setting.Setting;
import thunder.hack.utility.player.InteractionUtility;
import thunder.hack.utility.player.InventoryUtility;
import thunder.hack.utility.player.SearchInvResult;

public class NoFall extends Module {
    public NoFall() {
        super("NoFall", Category.MOVEMENT);
    }

    public final Setting<Mode> mode = new Setting<>("Mode", Mode.Rubberband);
    public final Setting<FallDistance> fallDistance = new Setting<>("FallDistance", FallDistance.Calc);
    public final Setting<Integer> fallDistanceValue = new Setting<>("FallDistanceVal", 10, 2, 100, v -> fallDistance.getValue() == FallDistance.Custom);
    private final Setting<Boolean> powderSnowBucket = new Setting<>("PowderSnowBucket", true, v -> mode.getValue() == Mode.Items);
    private final Setting<Boolean> waterBucket = new Setting<>("WaterBucket", true, v -> mode.getValue() == Mode.Items);
    private final Setting<Boolean> retrieve = new Setting<>("Retrieve", true, v -> mode.getValue() == Mode.Items && waterBucket.getValue());
    private final Setting<Boolean> enderPearl = new Setting<>("EnderPearl", true, v -> mode.getValue() == Mode.Items);
    private final Setting<Boolean> cobweb = new Setting<>("Cobweb", true, v -> mode.getValue() == Mode.Items);
    private final Setting<Boolean> twistingVines = new Setting<>("TwistingVines", true, v -> mode.getValue() == Mode.Items);

    private final thunder.hack.utility.Timer pearlCooldown = new thunder.hack.utility.Timer();

    private boolean retrieveFlag;
    private boolean cancelGround;
    private boolean spoofGroundPending;
    private boolean fallPacketSent;
    private boolean rescueUsedThisFall;
    private boolean polarSpoof;

    @EventHandler
    public void onSync(EventSync e) {
        if (fullNullCheck())
            return;

        if (mode.is(Mode.Polar)) {
            if (mc.player.fallDistance - mc.player.getDeltaMovement().y > 2.5f) {
                mc.player.setDeltaMovement(mc.player.getDeltaMovement().x, 0.0, mc.player.getDeltaMovement().z);
                mc.player.resetFallDistance();
                polarSpoof = true;
            }
            if (retrieveFlag) retrieveWaterBucket();
            return;
        }
        if (!isFalling()) {
            cancelGround = false;
            spoofGroundPending = false;
            if (mc.player.onGround() || mc.player.fallDistance <= 0.0f || mc.player.isInWater()) {
                fallPacketSent = false;
                rescueUsedThisFall = false;
            }
            if (retrieveFlag) retrieveWaterBucket();
            return;
        }

        switch (mode.getValue()) {
            case MatrixOffGround, Vanilla -> {
                cancelGround = true;
                spoofGroundPending = false;
            }
            case Rubberband -> {
                cancelGround = false;
                spoofGroundPending = false;
                if (!fallPacketSent) {
                    sendPacket(new ServerboundMovePlayerPacket.StatusOnly(true, mc.player.horizontalCollision));
                    fallPacketSent = true;
                }
            }
            case SpoofGround -> {
                cancelGround = false;
                if (!fallPacketSent) spoofGroundPending = true;
            }
            case FunTime -> {
                cancelGround = false;
                if (!fallPacketSent) spoofGroundPending = true;
            }
            case MLGAssist -> {
                cancelGround = false;
                spoofGroundPending = false;
                if (!fallPacketSent && mc.player.getDeltaMovement().y < -0.6) {
                    sendPacket(new ServerboundMovePlayerPacket.StatusOnly(true, mc.player.horizontalCollision));
                    fallPacketSent = true;
                }
            }
            case Items -> {
                cancelGround = false;
                if (!rescueUsedThisFall) rescueUsedThisFall = tryRescueItem();
            }
            case Grim2b2t -> {
                cancelGround = false;
                spoofGroundPending = false;
            }
            case Vulcan, Verus -> {
                cancelGround = false;
                spoofGroundPending = false;
            }
        }
    }

    @EventHandler
    public void onTick(EventTick e) {
        if (mode.is(Mode.Grim2b2t) && isFalling()) {
            sendPacket(new ServerboundMovePlayerPacket.PosRot(mc.player.getX(), mc.player.getY() + 0.000000001, mc.player.getZ(), mc.player.getYRot(), mc.player.getXRot(), false, mc.player.horizontalCollision));
            mc.player.resetFallDistance();
        }
    }

    private boolean tryRescueItem() {
        BlockPos playerPos = BlockPos.containing(mc.player.position());
        BlockPos placePos = getRescuePlacePosition(playerPos);

        SearchInvResult waterResult = InventoryUtility.findItemInHotBar(Items.WATER_BUCKET);
        if (waterResult.found() && waterBucket.getValue() && placePos != null && useItem(waterResult, true)) {
            retrieveFlag = retrieve.getValue();
            return true;
        }

        SearchInvResult pearlResult = InventoryUtility.findItemInHotBar(Items.ENDER_PEARL);
        if (pearlResult.found() && enderPearl.getValue() && pearlCooldown.passedMs(5000) && useItem(pearlResult, true)) {
            pearlCooldown.reset();
            return true;
        }

        if (placePos == null) return false;

        SearchInvResult webResult = InventoryUtility.findItemInHotBar(Items.COBWEB);
        if (webResult.found() && cobweb.getValue() && placeItem(webResult, placePos)) return true;

        SearchInvResult vinesResult = InventoryUtility.findItemInHotBar(Items.TWISTING_VINES);
        if (vinesResult.found() && twistingVines.getValue() && placeItem(vinesResult, placePos)) return true;

        SearchInvResult snowResult = InventoryUtility.findItemInHotBar(Items.POWDER_SNOW_BUCKET);
        return snowResult.found() && powderSnowBucket.getValue() && placeItem(snowResult, placePos);
    }

    private BlockPos getRescuePlacePosition(BlockPos playerPos) {
        if (mc.level.getBlockState(playerPos.below()).isSolid()) return playerPos;
        if (mc.level.getBlockState(playerPos.below().below()).isSolid()) return playerPos.below();
        return null;
    }

    private boolean useItem(SearchInvResult item, boolean lookDown) {
        if (!item.found() || mc.gameMode == null) return false;

        int previousSlot = mc.player.getInventory().getSelectedSlot();
        float previousPitch = mc.player.getXRot();
        try {
            item.switchTo();
            if (lookDown) mc.player.setXRot(90);
            InteractionResult result = mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
            if (result.consumesAction()) mc.player.swing(InteractionHand.MAIN_HAND);
            return result.consumesAction();
        } finally {
            mc.player.setXRot(previousPitch);
            InventoryUtility.switchTo(previousSlot);
        }
    }

    private boolean placeItem(SearchInvResult item, BlockPos placePos) {
        if (!item.found()) return false;

        float previousPitch = mc.player.getXRot();
        try {
            mc.player.setXRot(90);
            boolean placed = InteractionUtility.placeBlock(placePos, InteractionUtility.Rotate.None, InteractionUtility.Interact.Vanilla,
                    InteractionUtility.PlaceMode.Normal, item, true, true);
            if (placed) mc.player.swing(InteractionHand.MAIN_HAND);
            return placed;
        } finally {
            mc.player.setXRot(previousPitch);
        }
    }

    private void retrieveWaterBucket() {
        retrieveFlag = false;
        if (mc.gameMode == null) return;

        SearchInvResult waterResult = InventoryUtility.findItemInHotBar(Items.BUCKET);
        if (!waterResult.found()) return;
        useItem(waterResult, true);
    }

    public boolean isFalling() {
        if (mc == null || mc.player == null || mc.level == null)
            return false;

        if (mc.player.isFallFlying() || mc.player.isPassenger() || mc.player.isInWater() || mc.player.isInLava()
                || mc.player.onGround() || mc.player.fallDistance <= 0.0f || mc.player.getDeltaMovement().y >= 0.0)
            return false;

        if (mode.is(Mode.Grim2b2t))
            return mc.player.fallDistance > 3f;

        switch (fallDistance.getValue()) {
            case Custom -> {
                return mc.player.fallDistance > fallDistanceValue.getValue();
            }
            case Calc -> {
                return (((mc.player.fallDistance - 3) / 2F) + 3.5F) > mc.player.getHealth() / 3f;
            }
        }
        return false;
    }

    @Override
    public String getDisplayInfo() {
        return mode.getValue().toString() + " " + (isFalling() ? "Ready" : "");
    }

    @EventHandler
    public void onPacketSend(PacketEvent.Send e) {
        if (e.getPacket() instanceof ServerboundMovePlayerPacket pac) {
            if (cancelGround) {
                ((IPlayerMoveC2SPacket) pac).setOnGround(false);
            } else if (mode.is(Mode.SpoofGround) && spoofGroundPending) {
                ((IPlayerMoveC2SPacket) pac).setOnGround(true);
                spoofGroundPending = false;
                fallPacketSent = true;
            }

            if (mc.player != null && mode.is(Mode.Vulcan) && mc.player.fallDistance > 7.0f) {
                ((IPlayerMoveC2SPacket) pac).setOnGround(true);
                mc.player.resetFallDistance();
                mc.player.setDeltaMovement(mc.player.getDeltaMovement().x, 0.0, mc.player.getDeltaMovement().z);
            } else if (mc.player != null && mode.is(Mode.Verus) && mc.player.fallDistance > 3.35f) {
                ((IPlayerMoveC2SPacket) pac).setOnGround(true);
                mc.player.resetFallDistance();
                mc.player.setDeltaMovement(mc.player.getDeltaMovement().x, 0.0, mc.player.getDeltaMovement().z);
            } else if (mc.player != null && mode.is(Mode.Polar) && polarSpoof) {
                ((IPlayerMoveC2SPacket) pac).setOnGround(true);
                polarSpoof = false;
            } else if (mc.player != null && mode.is(Mode.FunTime) && spoofGroundPending) {
                ((IPlayerMoveC2SPacket) pac).setOnGround(true);
                spoofGroundPending = false;
                fallPacketSent = true;
                mc.player.resetFallDistance();
            }
        }
    }

    @Override
    public void onEnable() {
        cancelGround = false;
        spoofGroundPending = false;
        fallPacketSent = false;
        rescueUsedThisFall = false;
        retrieveFlag = false;
        polarSpoof = false;
        pearlCooldown.setMs(5000);
    }

    @Override
    public void onDisable() {
        cancelGround = false;
        spoofGroundPending = false;
        fallPacketSent = false;
        rescueUsedThisFall = false;
        retrieveFlag = false;
        polarSpoof = false;
    }

    private enum Mode {
        Rubberband, SpoofGround, MLGAssist, Items, MatrixOffGround, Vanilla, Grim2b2t, Vulcan, Verus, Polar, FunTime
    }

    private enum FallDistance {
        Calc, Custom
    }
}
