// Packet, Place and AirPlace adapted from Meteor Client, copyright (c) Meteor Development, GPL-3.0.
package thunder.hack.features.modules.movement;

import meteordevelopment.orbit.EventHandler;
import meteordevelopment.orbit.EventPriority;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.LiquidBlockContainer;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import thunder.hack.core.manager.client.ModuleManager;
import thunder.hack.events.impl.EventPostSync;
import thunder.hack.events.impl.EventSync;
import thunder.hack.events.impl.EventTick;
import thunder.hack.events.impl.PacketEvent;
import thunder.hack.features.modules.Module;
import thunder.hack.injection.accesors.IPlayerMoveC2SPacket;
import thunder.hack.setting.Setting;
import thunder.hack.utility.player.InteractionUtility;
import thunder.hack.utility.player.InventoryUtility;

public class NoFall extends Module {
    public NoFall() {
        super("NoFall", Category.MOVEMENT);
    }

    public final Setting<Mode> mode = new Setting<>("Mode", Mode.Packet);
    public enum PlaceMode { BeforeDamage, BeforeDeath }
    public enum PlacedItem {
        Bucket(Items.WATER_BUCKET), PowderSnow(Items.POWDER_SNOW_BUCKET), HayBale(Items.HAY_BLOCK),
        Cobweb(Items.COBWEB), SlimeBlock(Items.SLIME_BLOCK);
        final Item item;
        PlacedItem(Item item) { this.item = item; }
    }

    public final Setting<PlacedItem> placedItem = new Setting<>("PlacedItem", PlacedItem.Bucket, v -> mode.is(Mode.Place));
    public final Setting<PlaceMode> airPlaceMode = new Setting<>("AirPlaceMode", PlaceMode.BeforeDeath, v -> mode.is(Mode.AirPlace));
    public final Setting<Boolean> anchor = new Setting<>("Anchor", true, v -> mode.is(Mode.Place) || mode.is(Mode.AirPlace));
    public final Setting<Boolean> antiBounce = new Setting<>("AntiBounce", true);
    public final Setting<Boolean> pauseOnMace = new Setting<>("PauseOnMace", true);
    public final Setting<FallDistance> fallDistance = new Setting<>("FallDistance", FallDistance.Calc, v -> !mode.is(Mode.Packet) && !mode.is(Mode.AirPlace));
    public final Setting<Integer> fallDistanceValue = new Setting<>("FallDistanceVal", 10, 2, 100, v -> fallDistance.isVisible() && fallDistance.getValue() == FallDistance.Custom);
    public final Setting<Boolean> inventory = new Setting<>("Inventory", false, v -> usesItems());
    private final Setting<Boolean> powderSnowBucket = new Setting<>("PowderSnowBucket", true, v -> mode.getValue() == Mode.Items);
    private final Setting<Boolean> waterBucket = new Setting<>("WaterBucket", true, v -> mode.getValue() == Mode.Items);
    private final Setting<Boolean> retrieve = new Setting<>("Retrieve", true, v -> mode.getValue() == Mode.Items && waterBucket.getValue());
    private final Setting<Boolean> enderPearl = new Setting<>("EnderPearl", true, v -> mode.getValue() == Mode.Items);
    private final Setting<Boolean> cobweb = new Setting<>("Cobweb", true, v -> mode.getValue() == Mode.Items);
    private final Setting<Boolean> twistingVines = new Setting<>("TwistingVines", true, v -> mode.getValue() == Mode.Items);

    private final thunder.hack.utility.Timer pearlCooldown = new thunder.hack.utility.Timer();

    private record WaterPickup(ClientLevel level, BlockPos pos, int slot, int tick) {}
    private WaterPickup pickup;
    private boolean cancelGround;
    private boolean spoofGroundPending;
    private boolean fallPacketSent;
    private boolean rescueUsedThisFall;
    private boolean polarSpoof;

    @EventHandler
    public void onSync(EventSync e) {
        if (fullNullCheck())
            return;

        if (usesItems() || mode.is(Mode.Packet) || mode.is(Mode.AirPlace)) {
            cancelGround = spoofGroundPending = fallPacketSent = polarSpoof = false;
            return;
        }
        clearRescue();
        if (mode.is(Mode.Polar)) {
            if (mc.player.fallDistance - mc.player.getDeltaMovement().y > 2.5f) {
                mc.player.setDeltaMovement(mc.player.getDeltaMovement().x, 0.0, mc.player.getDeltaMovement().z);
                mc.player.resetFallDistance();
                polarSpoof = true;
            }
            return;
        }
        if (!isFalling()) {
            cancelGround = false;
            spoofGroundPending = false;
            if (mc.player.onGround() || mc.player.fallDistance <= 0.0f || mc.player.isInWater()) {
                fallPacketSent = false;
            }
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

    public boolean usesItems() {
        return mode.is(Mode.Items) || mode.is(Mode.Place);
    }

    // The bucket ray starts at the server's last eye position. Send this tick's descent
    // first or a fast fall can leave the floor out of reach for the entire use window.
    @EventHandler(priority = EventPriority.LOW)
    public void onPostSync(EventPostSync event) {
        if (!fullNullCheck() && pauseOnMace.getValue() && mc.player.getMainHandItem().is(Items.MACE)) return;
        if (mode.is(Mode.AirPlace) && !fullNullCheck() && !event.isCancelled()) {
            airPlace();
            return;
        }
        if (!usesItems() || fullNullCheck() || !mc.player.isAlive()) {
            clearRescue();
            return;
        }
        var player = mc.player;
        if (player.onGround() || player.isInLiquid() || player.fallDistance <= 0) rescueUsedThisFall = false;
        if (event.isCancelled() || mc.gameMode == null || mc.getConnection() == null || player.isSpectator()
                || player.getAbilities().flying || player.getAbilities().invulnerable || player.isPassenger()
                || player.isUsingItem() || player.containerMenu != player.inventoryMenu || !player.inventoryMenu.getCarried().isEmpty()
                || player.isFallFlying() || ModuleManager.maceAura.attackingInFlight()
                || ModuleManager.spearAura.attackingInFlight()) return;
        if (pickup != null) retrieveWaterBucket();
        if (rescueUsedThisFall || !isFalling() || player.onClimbable() || player.hasEffect(MobEffects.SLOW_FALLING)
                || player.isIgnoringFallDamageFromCurrentImpulse()) return;

        BlockHitResult hit = landingFace();
        if (hit == null) return;
        // The last downward movement is included in fall damage before onGround is set.
        double distance = player.fallDistance + Math.max(0, player.getY() - hit.getLocation().y);
        double damage = Math.floor((distance + 1e-6 - player.getAttributeValue(Attributes.SAFE_FALL_DISTANCE))
                * player.getAttributeValue(Attributes.FALL_DAMAGE_MULTIPLIER));
        if (fallDistance.is(FallDistance.Custom) ? distance <= fallDistanceValue.getValue() : damage < 1) return;
        rescueUsedThisFall = tryRescueItem(hit, damage);
    }

    private void center() {
        if (!anchor.getValue()) return;
        var p = mc.player;
        p.setPos(p.getBlockX() + 0.5, p.getY(), p.getBlockZ() + 0.5);
        p.setDeltaMovement(0, p.getDeltaMovement().y, 0);
    }

    private void airPlace() {
        var p = mc.player;
        if (p.onGround() || p.fallDistance <= 0) rescueUsedThisFall = false;
        if (rescueUsedThisFall || p.getAbilities().instabuild || !p.isAlive() || p.isUsingItem() || p.isFallFlying()
                || p.isPassenger() || p.isInLiquid() || ModuleManager.elytraAuraFlying() || mc.gameMode == null
                || p.fallDistance <= (airPlaceMode.is(PlaceMode.BeforeDamage) ? 2 : Math.max(2, p.getHealth() + p.getAbsorptionAmount()))) return;
        var block = InventoryUtility.findInHotBar(stack -> stack.getItem() instanceof net.minecraft.world.item.BlockItem);
        BlockPos target = p.blockPosition().below();
        if (!block.found() || !mc.level.hasChunkAt(target) || !mc.level.getBlockState(target).canBeReplaced()) return;
        center();
        var hit = new BlockHitResult(Vec3.atCenterOf(target).add(0, 0.5, 0), Direction.UP, target, false);
        rescueUsedThisFall = interact(block.slot(), hit, true);
    }

    private BlockHitResult landingFace() {
        var player = mc.player;
        Vec3 motion = player.getDeltaMovement();
        Vec3 start = player.position();
        double reach = player.blockInteractionRange() - player.getEyeHeight();
        if (reach <= 0) return null;
        // Trace the next few steps of the descent, including lateral drift off ledges.
        for (int tick = 0; tick < 5 && reach > 0; tick++) {
            double fraction = Math.min(1, reach / -motion.y);
            Vec3 end = start.add(motion.scale(fraction));
            if (!mc.level.hasChunkAt(BlockPos.containing(end))) return null;
            BlockHitResult hit = mc.level.clip(new ClipContext(start, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, player));
            if (hit.getType() == HitResult.Type.BLOCK) {
                BlockPos floor = hit.getBlockPos();
                if (hit.getDirection() != Direction.UP || !mc.level.getFluidState(floor).isEmpty()
                        || !mc.level.getBlockState(floor.above()).canBeReplaced()
                        || !mc.level.getFluidState(floor.above()).isEmpty()) return null;
                return InteractionUtility.visibleFace(floor, Direction.UP);
            }
            reach += motion.y;
            start = end;
            motion = motion.add(0, -player.getGravity(), 0).multiply(0.91, 0.98, 0.91);
        }
        return null;
    }

    private boolean tryRescueItem(BlockHitResult hit, double damage) {
        BlockPos floor = hit.getBlockPos();
        BlockPos placePos = floor.above();
        var support = mc.level.getBlockState(floor);
        if (mode.is(Mode.Place)) {
            var choice = placedItem.getValue();
            if (choice == PlacedItem.Bucket && mc.level.environmentAttributes().getValue(EnvironmentAttributes.WATER_EVAPORATES, placePos))
                choice = PlacedItem.PowderSnow;
            int slot = findItem(choice.item);
            if (slot < 0) return false;
            center();
            if (!interact(slot, hit, choice != PlacedItem.Bucket)) return false;
            if (choice == PlacedItem.Bucket || choice == PlacedItem.PowderSnow)
                pickup = new WaterPickup(mc.level, placePos, slot, mc.player.tickCount);
            return true;
        }
        // Waterlogging a support block doesn't create a source above it.
        if (waterBucket.getValue() && !(support.getBlock() instanceof LiquidBlockContainer)
                && !mc.level.environmentAttributes().getValue(EnvironmentAttributes.WATER_EVAPORATES, placePos)) {
            int slot = findItem(Items.WATER_BUCKET);
            if (slot != -1 && interact(slot, hit, false)) {
                if (retrieve.getValue()) pickup = new WaterPickup(mc.level, placePos, slot, mc.player.tickCount);
                return true;
            }
        }
        if (mc.player.isShiftKeyDown() || support.getMenuProvider(mc.level, floor) == null) {
            if (cobweb.getValue() && interact(findItem(Items.COBWEB), hit, true)) return true;
            if (twistingVines.getValue() && Blocks.TWISTING_VINES.defaultBlockState().canSurvive(mc.level, placePos)
                    && interact(findItem(Items.TWISTING_VINES), hit, true)) return true;
            if (powderSnowBucket.getValue() && interact(findItem(Items.POWDER_SNOW_BUCKET), hit, true)) return true;
        }
        // A pearl costs five health points even if the landing itself is harmless.
        if (enderPearl.getValue() && damage > 5 && mc.player.getHealth() + mc.player.getAbsorptionAmount() > 5
                && pearlCooldown.passedMs(5000) && interact(findItem(Items.ENDER_PEARL), hit, false)) {
            pearlCooldown.reset();
            return true;
        }
        return false;
    }

    private int findItem(Item item) {
        if (mc.player.getOffhandItem().is(item)) return Inventory.SLOT_OFFHAND;
        int slot = InventoryUtility.findItemInHotBar(item).slot();
        if (slot != -1 || !inventory.getValue() || mc.gui.screen() != null) return slot;
        for (int i = 9; i < 36; i++)
            if (mc.player.getInventory().getItem(i).is(item)) return i;
        return -1;
    }

    private boolean interact(int slot, BlockHitResult hit, boolean onBlock) {
        if (slot < 0) return false;
        var player = mc.player;
        boolean offhand = slot == Inventory.SLOT_OFFHAND;
        boolean swap = !offhand && slot >= 9;
        if (swap && (!inventory.getValue() || mc.gui.screen() != null)) return false;
        var stack = player.getInventory().getItem(slot);
        if (player.getCooldowns().isOnCooldown(stack)) return false;
        InteractionHand hand = offhand ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        int previous = player.getInventory().getSelectedSlot();
        float yaw = player.getYRot(), pitch = player.getXRot();
        float[] angle = InteractionUtility.calculateAngle(hit.getLocation());
        try {
            // Inventory slots 9..35 are also the player's menu slots. A direct swap
            // works with a full hotbar and keeps the offhand totem where it is.
            if (swap) clickSlot(slot, previous, ContainerInput.SWAP);
            else if (!offhand) InventoryUtility.switchTo(slot);
            if (!player.getItemInHand(hand).is(stack.getItem())) return false;
            player.setYRot(angle[0]);
            player.setXRot(angle[1]);
            InteractionResult result = onBlock ? mc.gameMode.useItemOn(player, hand, hit) : mc.gameMode.useItem(player, hand);
            if (result.consumesAction()) player.swing(hand);
            return result.consumesAction();
        } finally {
            player.setXRot(pitch);
            player.setYRot(yaw);
            if (swap) clickSlot(slot, previous, ContainerInput.SWAP);
            else if (!offhand) InventoryUtility.switchTo(previous);
        }
    }

    private void retrieveWaterBucket() {
        var player = mc.player;
        int age = player.tickCount - pickup.tick;
        if (mode.is(Mode.Items) && !retrieve.getValue() || pickup.level != mc.level || age < 0 || age > 40
                || !mc.level.hasChunkAt(pickup.pos)) {
            pickup = null;
            return;
        }
        // Wait for both the placed source and the empty bucket. Never scoop nearby water
        // or remove the landing cushion while the player is still descending.
        boolean snow = mc.level.getBlockState(pickup.pos).is(Blocks.POWDER_SNOW);
        if (age < 2 || !(player.onGround() || snow && player.fallDistance == 0)
                || !player.getInventory().getItem(pickup.slot).is(Items.BUCKET)
                || !snow && !mc.level.getFluidState(pickup.pos).isSourceOfType(Fluids.WATER)) return;
        Vec3 eyes = player.getEyePosition();
        Vec3 end = eyes.add(Vec3.atCenterOf(pickup.pos).subtract(eyes).normalize().scale(player.blockInteractionRange()));
        BlockHitResult hit = mc.level.clip(new ClipContext(eyes, end, ClipContext.Block.OUTLINE, ClipContext.Fluid.SOURCE_ONLY, player));
        if (hit.getType() == HitResult.Type.BLOCK && hit.getBlockPos().equals(pickup.pos)
                && interact(pickup.slot, hit, false)) pickup = null;
    }

    private void clearRescue() {
        pickup = null;
        rescueUsedThisFall = false;
    }

    @Override
    public void onLogout() {
        clearRescue();
    }

    public boolean isFalling() {
        if (mc == null || mc.player == null || mc.level == null)
            return false;

        if (mc.player.isFallFlying() || mc.player.isPassenger() || mc.player.isInWater() || mc.player.isInLava()
                || mc.player.onGround() || mc.player.fallDistance <= 0.0f || mc.player.getDeltaMovement().y >= 0.0)
            return false;

        if (usesItems()) {
            double maximum = mc.player.fallDistance + Math.max(0, mc.player.blockInteractionRange() - mc.player.getEyeHeight());
            return fallDistance.is(FallDistance.Custom) ? maximum > fallDistanceValue.getValue()
                    : maximum + 1e-6 > mc.player.getAttributeValue(Attributes.SAFE_FALL_DISTANCE);
        }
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
        if (mode.is(Mode.Packet)) {
            if (fullNullCheck() || mc.player.getAbilities().instabuild || ModuleManager.elytraAuraFlying()
                    || pauseOnMace.getValue() && mc.player.getMainHandItem().is(Items.MACE)) return;
            if (e.getPacket() instanceof ServerboundMovePlayerPacket movement && (ModuleManager.flight.isEnabled()
                    || !mc.player.isFallFlying() && mc.player.getDeltaMovement().y <= -0.5))
                ((IPlayerMoveC2SPacket) movement).setOnGround(true);
            return;
        }
        if (usesItems() || mode.is(Mode.AirPlace)) return;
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
        clearRescue();
        polarSpoof = false;
        pearlCooldown.setMs(5000);
    }

    @Override
    public void onDisable() {
        cancelGround = false;
        spoofGroundPending = false;
        fallPacketSent = false;
        clearRescue();
        polarSpoof = false;
    }

    public enum Mode {
        Packet, Place, AirPlace,
        Rubberband, SpoofGround, MLGAssist, Items, MatrixOffGround, Vanilla, Grim2b2t, Vulcan, Verus, Polar, FunTime
    }

    private enum FallDistance {
        Calc, Custom
    }
}
