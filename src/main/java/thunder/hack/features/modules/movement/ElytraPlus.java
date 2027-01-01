/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */

// Adapted for ThunderHack Revive, Fabric 26.2. GPL-3.0.
package thunder.hack.features.modules.movement;

import meteordevelopment.orbit.EventHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.protocol.game.*;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.*;
import thunder.hack.core.manager.client.ModuleManager;
import thunder.hack.events.impl.*;
import thunder.hack.features.modules.Module;
import thunder.hack.setting.Setting;
import thunder.hack.utility.player.InventoryUtility;

public class ElytraPlus extends Module {
    public enum ElytraFlightModes { Vanilla, Packet, Pitch40, Bounce }
    public enum LockMode { None, Smart, Simple }
    public enum ChestSwapMode { Always, Never, WaitForGround }

    public final Setting<ElytraFlightModes> flightMode = new Setting<>("FlightMode", ElytraFlightModes.Vanilla);
    public final Setting<Boolean> autoTakeOff = new Setting<>("AutoTakeOff", false, v -> flightMode.getValue() != ElytraFlightModes.Pitch40 && flightMode.getValue() != ElytraFlightModes.Bounce);
    public final Setting<Float> fallMultiplier = new Setting<>("FallMultiplier", 0.01f, 0.0f, 20.0f, v -> flightMode.getValue() != ElytraFlightModes.Pitch40 && flightMode.getValue() != ElytraFlightModes.Bounce);
    public final Setting<Float> horizontalSpeed = new Setting<>("HorizontalSpeed", 1.0f, 0.0f, 20.0f, v -> flightMode.getValue() != ElytraFlightModes.Pitch40 && flightMode.getValue() != ElytraFlightModes.Bounce);
    public final Setting<Float> verticalSpeed = new Setting<>("VerticalSpeed", 1.0f, 0.0f, 20.0f, v -> flightMode.getValue() != ElytraFlightModes.Pitch40 && flightMode.getValue() != ElytraFlightModes.Bounce);
    public final Setting<Boolean> acceleration = new Setting<>("Acceleration", false, v -> flightMode.getValue() != ElytraFlightModes.Pitch40 && flightMode.getValue() != ElytraFlightModes.Bounce);
    public final Setting<Float> accelerationStep = new Setting<>("AccelerationStep", 1.0f, 0.1f, 5.0f, v -> flightMode.getValue() != ElytraFlightModes.Pitch40 && acceleration.getValue() && flightMode.getValue() != ElytraFlightModes.Bounce);
    public final Setting<Float> accelerationMin = new Setting<>("AccelerationMin", 0.0f, 0.0f, 20.0f, v -> flightMode.getValue() != ElytraFlightModes.Pitch40 && acceleration.getValue() && flightMode.getValue() != ElytraFlightModes.Bounce);
    public final Setting<Boolean> stopInWater = new Setting<>("StopInWater", true, v -> flightMode.getValue() != ElytraFlightModes.Bounce);
    public final Setting<Boolean> dontGoIntoUnloadedChunks = new Setting<>("DontGoIntoUnloadedChunks", true);
    public final Setting<Boolean> autoHover = new Setting<>("AutoHover", false, v -> flightMode.getValue() != ElytraFlightModes.Bounce);
    public final Setting<Boolean> noCrash = new Setting<>("NoCrash", false, v -> flightMode.getValue() != ElytraFlightModes.Bounce);
    public final Setting<Integer> crashLookAhead = new Setting<>("CrashLookAhead", 5, 1, 15, v -> noCrash.getValue() && flightMode.getValue() != ElytraFlightModes.Bounce);
    public final Setting<Boolean> instaDrop = new Setting<>("InstaDrop", false, v -> flightMode.getValue() != ElytraFlightModes.Bounce);
    public final Setting<Float> pitch40lowerBounds = new Setting<>("Pitch40lowerBounds", 180.0f, -128.0f, 360.0f, v -> flightMode.getValue() == ElytraFlightModes.Pitch40);
    public final Setting<Float> pitch40upperBounds = new Setting<>("Pitch40upperBounds", 220.0f, -128.0f, 360.0f, v -> flightMode.getValue() == ElytraFlightModes.Pitch40);
    public final Setting<Float> pitch40rotationSpeedUp = new Setting<>("Pitch40rotationSpeedUp", 5.45f, 1.0f, 20.0f, v -> flightMode.getValue() == ElytraFlightModes.Pitch40);
    public final Setting<Float> pitch40rotationSpeedDown = new Setting<>("Pitch40rotationSpeedDown", 0.9f, 0.5f, 2.0f, v -> flightMode.getValue() == ElytraFlightModes.Pitch40);
    public final Setting<Boolean> autoJump = new Setting<>("AutoJump", true, v -> flightMode.getValue() == ElytraFlightModes.Bounce);
    public final Setting<LockMode> yawLockMode = new Setting<>("YawLockMode", LockMode.Smart, v -> flightMode.getValue() == ElytraFlightModes.Bounce);
    public final Setting<Float> yaw = new Setting<>("Yaw", 0.0f, 0.0f, 360.0f, v -> flightMode.getValue() == ElytraFlightModes.Bounce && yawLockMode.getValue() == LockMode.Simple);
    public final Setting<Boolean> lockPitch = new Setting<>("LockPitch", true, v -> flightMode.getValue() == ElytraFlightModes.Bounce);
    public final Setting<Float> pitch = new Setting<>("Pitch", 85.0f, 0.0f, 90.0f, v -> flightMode.getValue() == ElytraFlightModes.Bounce && lockPitch.getValue());
    public final Setting<Boolean> restart = new Setting<>("Restart", true, v -> flightMode.getValue() == ElytraFlightModes.Bounce);
    public final Setting<Integer> restartDelay = new Setting<>("RestartDelay", 7, 0, 20, v -> flightMode.getValue() == ElytraFlightModes.Bounce && restart.getValue());
    public final Setting<Boolean> sprint = new Setting<>("Sprint", true, v -> flightMode.getValue() == ElytraFlightModes.Bounce);
    public final Setting<Boolean> manualTakeoff = new Setting<>("ManualTakeoff", false, v -> flightMode.getValue() == ElytraFlightModes.Bounce);
    public final Setting<Boolean> replace = new Setting<>("Replace", false);
    public final Setting<Integer> replaceDurability = new Setting<>("ReplaceDurability", 2, 1, 500, v -> replace.getValue());
    public final Setting<ChestSwapMode> chestSwap = new Setting<>("ChestSwap", ChestSwapMode.Never);
    public final Setting<Boolean> autoReplenish = new Setting<>("AutoReplenish", false);
    public final Setting<Integer> replenishSlot = new Setting<>("ReplenishSlot", 9, 1, 9, v -> autoReplenish.getValue());
    public final Setting<Boolean> autoPilot = new Setting<>("AutoPilot", false, v -> flightMode.getValue() != ElytraFlightModes.Pitch40 && flightMode.getValue() != ElytraFlightModes.Bounce);
    public final Setting<Boolean> useFireworks = new Setting<>("UseFireworks", false, v -> autoPilot.getValue() && flightMode.getValue() != ElytraFlightModes.Pitch40 && flightMode.getValue() != ElytraFlightModes.Bounce);
    public final Setting<Float> autoPilotFireworkDelay = new Setting<>("AutoPilotFireworkDelay", 8.0f, 1.0f, 20.0f, v -> useFireworks.getValue() && flightMode.getValue() != ElytraFlightModes.Pitch40 && flightMode.getValue() != ElytraFlightModes.Bounce);
    public final Setting<Float> autoPilotMinimumHeight = new Setting<>("AutoPilotMinimumHeight", 120.0f, -128.0f, 260.0f, v -> autoPilot.getValue() && flightMode.getValue() != ElytraFlightModes.Pitch40 && flightMode.getValue() != ElytraFlightModes.Bounce);
    private ElytraFlightMode currentMode;
    private boolean started;
    private int restoreChest = -1;
    private float oldSpeed;
    private boolean oldFlying;
    private final Landing landing = new Landing();

    public ElytraPlus() {
        super("Elytra+", Category.MOVEMENT);
    }

    private boolean equipped() {
        return !fullNullCheck() && mc.player.getItemBySlot(EquipmentSlot.CHEST).has(DataComponents.GLIDER);
    }

    private boolean swapChest(int index) {
        if (index < 0 || mc.gameMode == null || mc.player.containerMenu != mc.player.inventoryMenu
                || !mc.player.inventoryMenu.getCarried().isEmpty()) return false;
        int chest = InventoryMenu.ARMOR_SLOT_START + 1;
        var menu = mc.player.inventoryMenu;
        var slot = menu.getSlot(chest);
        var stored = mc.player.getInventory().getItem(index);
        if (!slot.mayPickup(mc.player) || !stored.isEmpty() && !slot.mayPlace(stored)) return false;
        var before = slot.getItem().copy();
        if (index < 9) clickSlot(chest, index, ContainerInput.SWAP);
        else {
            if (!stored.isEmpty()) clickSlot(index);
            clickSlot(chest);
            if (!menu.getCarried().isEmpty()) clickSlot(index);
        }
        return menu.getCarried().isEmpty() && net.minecraft.world.item.ItemStack.matches(before, mc.player.getInventory().getItem(index));
    }

    private int wings(int damage) {
        for (int i = 0; i < 36; i++) {
            var stack = mc.player.getInventory().getItem(i);
            if (stack.is(Items.ELYTRA) && stack.getMaxDamage() - stack.getDamageValue() > damage) return i;
        }
        return -1;
    }

    private void restore() {
        if (restoreChest < 0 || !equipped()) { restoreChest = -1; return; }
        var original = mc.player.getInventory().getItem(restoreChest);
        if ((!original.isEmpty() && !original.is(net.minecraft.tags.ItemTags.CHEST_ARMOR)) || swapChest(restoreChest)) restoreChest = -1;
    }

    @Override public void onEnable() {
        if (fullNullCheck() || started) return;
        landing.stop();
        started = true;
        if (!chestSwap.is(ChestSwapMode.Never) && !equipped()) {
            int index = wings(1);
            if (index >= 0 && swapChest(index)) restoreChest = index;
        }
        changeMode();
    }

    private void changeMode() {
        if (currentMode != null) currentMode.onDeactivate();
        oldSpeed = mc.player.getAbilities().getFlyingSpeed();
        oldFlying = mc.player.getAbilities().flying;
        currentMode = switch (flightMode.getValue()) {
            case Vanilla -> new ElytraFlightMode(ElytraFlightModes.Vanilla);
            case Pitch40 -> new Pitch40();
            case Bounce -> new Bounce();
            case Packet -> new Packet();
        };
        currentMode.onActivate();
    }

    @Override public void onDisable() {
        if (!started) return;
        started = false;
        if (currentMode != null) currentMode.onDeactivate();
        currentMode = null;
        if (chestSwap.is(ChestSwapMode.Always) || mc.player.onGround()) restore();
        if (restoreChest >= 0 || instaDrop.getValue() && mc.player.isFallFlying()) landing.start();
    }

    @Override public void onLogout() {
        landing.stop();
        if (currentMode != null && (mc.player != null || !(currentMode instanceof Packet))) currentMode.onDeactivate();
        currentMode = null;
        started = false;
        restoreChest = -1;
    }

    @Override public void onUnload() { if (!isEnabled() && !fullNullCheck()) onDisable(); }

    private final class Landing {
        private boolean listening;
        void start() {
            if (!listening) thunder.hack.ThunderHack.EVENT_BUS.subscribe(this);
            listening = true;
        }
        void stop() {
            if (listening) thunder.hack.ThunderHack.EVENT_BUS.unsubscribe(this);
            listening = false;
        }
        @EventHandler public void tick(EventPostTick event) {
            if (fullNullCheck() || !mc.player.isAlive()) { stop(); restoreChest = -1; return; }
            if (mc.player.onGround()) restore();
            if (instaDrop.getValue() && mc.player.isFallFlying()) {
                mc.player.setDeltaMovement(Vec3.ZERO);
                sendPacket(new ServerboundMovePlayerPacket.StatusOnly(true, mc.player.horizontalCollision));
            } else if (restoreChest < 0) stop();
        }
    }

    @Override public void onUpdate() {
        if (!started) onEnable();
        else if (currentMode.type != flightMode.getValue()) changeMode();
        if (currentMode != null) currentMode.onPreTick();
    }

    @EventHandler public void post(EventPostTick event) {
        if (currentMode != null && !fullNullCheck()) currentMode.onTick();
    }
    @EventHandler public void send(PacketEvent.Send event) {
        if (currentMode != null && !fullNullCheck()) currentMode.onPacketSend(event);
    }
    @EventHandler public void receive(PacketEvent.Receive event) {
        if (currentMode == null || fullNullCheck()) return;
        if (event.getPacket() instanceof ClientboundPlayerPositionPacket) currentMode.zeroAcceleration();
        currentMode.onPacketReceive(event);
    }
    public boolean canPacketEfly() {
        return isEnabled() && flightMode.is(ElytraFlightModes.Packet) && equipped() && !mc.player.onGround();
    }
    public boolean bouncing() { return isEnabled() && flightMode.is(ElytraFlightModes.Bounce) && equipped(); }
    @Override public String getDisplayInfo() { return flightMode.getValue().name(); }

    private void move(EventMove event, double x, double y, double z) {
        event.setX(x);
        event.setY(y);
        event.setZ(z);
        event.cancel();
    }

    @EventHandler
    private void onPlayerMove(EventMove event) {
        if (currentMode == null) return;
        if (!equipped()) {
            if (currentMode.lastForwardPressed) mc.options.keyUp.setDown(false);
            currentMode.lastForwardPressed = false;
            return;
        }

        currentMode.autoTakeoff();

        if (mc.player.isFallFlying()) {
            currentMode.velX = event.x;
            currentMode.velY = event.y;
            currentMode.velZ = event.z;

            if (flightMode.getValue() != ElytraFlightModes.Bounce) {
                currentMode.velX = 0;
                currentMode.velY = event.y;
                currentMode.velZ = 0;
                currentMode.forward = Vec3.directionFromRotation(0, mc.player.getYRot()).scale(0.1);
                currentMode.right = Vec3.directionFromRotation(0, mc.player.getYRot() + 90).scale(0.1);

                // Handle stopInWater
                if (mc.player.isInWater() && stopInWater.getValue()) {
                    mc.getConnection().send(new ServerboundPlayerCommandPacket(mc.player, ServerboundPlayerCommandPacket.Action.START_FALL_FLYING));
                    return;
                }

                currentMode.handleFallMultiplier();
                currentMode.handleAutopilot();

                currentMode.handleAcceleration();
                currentMode.handleHorizontalSpeed(event);
                currentMode.handleVerticalSpeed(event);
            }

            int chunkX = Mth.floor(mc.player.getX() + currentMode.velX) >> 4;
            int chunkZ = Mth.floor(mc.player.getZ() + currentMode.velZ) >> 4;
            if (dontGoIntoUnloadedChunks.getValue()) {
                if (mc.level.getChunkSource().hasChunk(chunkX, chunkZ)) {
                    if (flightMode.getValue() != ElytraFlightModes.Bounce)
                        move(event, currentMode.velX, currentMode.velY, currentMode.velZ);
                } else {
                    currentMode.zeroAcceleration();
                    move(event, 0, currentMode.velY, 0);
                }
            } else if (flightMode.getValue() != ElytraFlightModes.Bounce)
                move(event, currentMode.velX, currentMode.velY, currentMode.velZ);

            if (flightMode.getValue() != ElytraFlightModes.Bounce) currentMode.onPlayerMove();
        } else {
            if (currentMode.lastForwardPressed && flightMode.getValue() != ElytraFlightModes.Bounce) {
                mc.options.keyUp.setDown(false);
                currentMode.lastForwardPressed = false;
            }
        }

        if (noCrash.getValue() && mc.player.isFallFlying() && flightMode.getValue() != ElytraFlightModes.Bounce) {
            Vec3 lookAheadPos = mc.player.position().add(mc.player.getDeltaMovement().normalize().scale(crashLookAhead.getValue()));
            ClipContext clipContext = new ClipContext(mc.player.position(), new Vec3(lookAheadPos.x(), mc.player.getY(), lookAheadPos.z()), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mc.player);
            BlockHitResult hitResult = mc.level.clip(clipContext);
            if (hitResult != null && hitResult.getType() == HitResult.Type.BLOCK) {
                move(event, 0, currentMode.velY, 0);
            }
        }

        if (autoHover.getValue() && mc.player.input.keyPresses.shift() && !ModuleManager.freeCam.isEnabled() && mc.player.isFallFlying() && flightMode.getValue() != ElytraFlightModes.Bounce) {
            BlockState underState = mc.level.getBlockState(mc.player.blockPosition().below());
            BlockState under2State = mc.level.getBlockState(mc.player.blockPosition().below().below());

            final boolean underCollidable = !underState.getCollisionShape(mc.level, mc.player.blockPosition().below()).isEmpty() || !underState.getFluidState().isEmpty();
            final boolean under2Collidable = !under2State.getCollisionShape(mc.level, mc.player.blockPosition().below(2)).isEmpty() || !under2State.getFluidState().isEmpty();

            if (!underCollidable && under2Collidable) {
                move(event, event.x, -0.1f, event.z);

                mc.player.setXRot(Mth.clamp(mc.player.getXRot(0), -50.f, 20.f)); // clamp between -50 and 20 (>= 30 will pop you off, but lag makes that threshold lower)
            }

            if (underCollidable) {
                move(event, event.x, -0.03f, event.z);

                mc.player.setXRot(Mth.clamp(mc.player.getXRot(0), -50.f, 20.f));

                if (mc.player.position().y <= mc.player.blockPosition().below().getY() + 1.34f) {
                    move(event, event.x, 0, event.z);
                    mc.player.setShiftKeyDown(false);
                }
            }
        }
    }

    private class ElytraFlightMode {
        private final ElytraFlightModes type;

        protected boolean lastJumpPressed;
        protected boolean incrementJumpTimer;
        protected boolean lastForwardPressed;
        protected int jumpTimer;
        protected double velX, velY, velZ;
        protected double ticksLeft;
        protected Vec3 forward, right;
        protected double acceleration;

        public ElytraFlightMode(ElytraFlightModes type) {
            this.type = type;
        }

        public void onTick() {
            var inv = mc.player.getInventory();
            if (mc.gameMode == null || mc.player.containerMenu != mc.player.inventoryMenu || !mc.player.inventoryMenu.getCarried().isEmpty()) return;
            if (autoReplenish.getValue() && !InventoryUtility.findItemInHotBar(Items.FIREWORK_ROCKET).found()) {
                for (int i = 9; i < 36; i++) if (inv.getItem(i).is(Items.FIREWORK_ROCKET)) {
                    clickSlot(i, replenishSlot.getValue() - 1, ContainerInput.SWAP);
                    break;
                }
            }
            var chest = mc.player.getItemBySlot(EquipmentSlot.CHEST);
            if (replace.getValue() && chest.is(Items.ELYTRA) && chest.getMaxDamage() - chest.getDamageValue() <= replaceDurability.getValue())
                swapChest(wings(replaceDurability.getValue()));
        }

        public void onPreTick() {
        }

        public void onPacketSend(PacketEvent.Send event) {
        }

        public void onPacketReceive(PacketEvent.Receive event) {
        }

        public void onPlayerMove() {
        }

        public void onActivate() {
            lastJumpPressed = false;
            jumpTimer = 0;
            ticksLeft = 0;
            acceleration = 0;
        }

        public void onDeactivate() {
            if (lastForwardPressed) mc.options.keyUp.setDown(false);
        }

        public void autoTakeoff() {
            if (incrementJumpTimer) jumpTimer++;

            boolean jumpPressed = mc.options.keyJump.isDown();

            if ((ElytraPlus.this.autoTakeOff.getValue() && ElytraPlus.this.flightMode.getValue() != ElytraFlightModes.Pitch40 && ElytraPlus.this.flightMode.getValue() != ElytraFlightModes.Bounce) ||
                (!ElytraPlus.this.manualTakeoff.getValue() && ElytraPlus.this.flightMode.getValue() == ElytraFlightModes.Bounce) && jumpPressed) {
                if (!lastJumpPressed && !incrementJumpTimer && !mc.player.isFallFlying()) {
                    jumpTimer = 0;
                    incrementJumpTimer = true;
                }

                if (jumpTimer >= 8 && !mc.player.isFallFlying()) {
                    jumpTimer = 0;
                    incrementJumpTimer = false;
                    mc.player.setJumping(false);
                    mc.player.setSprinting(true);
                    mc.player.jumpFromGround();
                    mc.getConnection().send(new ServerboundPlayerCommandPacket(mc.player, ServerboundPlayerCommandPacket.Action.START_FALL_FLYING));
                }
            }

            lastJumpPressed = jumpPressed;
        }

        public void handleAutopilot() {
            if (!mc.player.isFallFlying()) return;

            if (ElytraPlus.this.autoPilot.getValue() && mc.player.getY() > ElytraPlus.this.autoPilotMinimumHeight.getValue()) {
                mc.options.keyUp.setDown(true);
                lastForwardPressed = true;
            } else if (lastForwardPressed) {
                mc.options.keyUp.setDown(false);
                lastForwardPressed = false;
            }

            if (ElytraPlus.this.autoPilot.getValue() && ElytraPlus.this.useFireworks.getValue()) {
                if (ticksLeft <= 0) {
                    ticksLeft = ElytraPlus.this.autoPilotFireworkDelay.getValue() * 20;

                    var itemResult = InventoryUtility.findItemInHotBar(Items.FIREWORK_ROCKET);
                    if (mc.player.getOffhandItem().is(Items.FIREWORK_ROCKET)) {
                        mc.gameMode.useItem(mc.player, InteractionHand.OFF_HAND);
                        mc.player.swing(InteractionHand.OFF_HAND);
                    } else if (itemResult.found()) {
                        int slot = mc.player.getInventory().getSelectedSlot();
                        try {
                            itemResult.switchTo();
                            mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND);
                            mc.player.swing(InteractionHand.MAIN_HAND);
                        } finally {
                            InventoryUtility.switchTo(slot);
                        }
                    }
                }
                ticksLeft--;
            }
        }

        public void handleHorizontalSpeed(EventMove event) {
            boolean a = false;
            boolean b = false;

            if (mc.options.keyUp.isDown()) {
                velX += forward.x * getSpeed() * 10;
                velZ += forward.z * getSpeed() * 10;
                a = true;
            } else if (mc.options.keyDown.isDown()) {
                velX -= forward.x * getSpeed() * 10;
                velZ -= forward.z * getSpeed() * 10;
                a = true;
            }

            if (mc.options.keyRight.isDown()) {
                velX += right.x * getSpeed() * 10;
                velZ += right.z * getSpeed() * 10;
                b = true;
            } else if (mc.options.keyLeft.isDown()) {
                velX -= right.x * getSpeed() * 10;
                velZ -= right.z * getSpeed() * 10;
                b = true;
            }

            if (a && b) {
                double diagonal = 1 / Math.sqrt(2);
                velX *= diagonal;
                velZ *= diagonal;
            }
        }

        public void handleVerticalSpeed(EventMove event) {
            if (mc.options.keyJump.isDown()) velY += 0.5 * ElytraPlus.this.verticalSpeed.getValue();
            else if (mc.options.keyShift.isDown()) velY -= 0.5 * ElytraPlus.this.verticalSpeed.getValue();
        }

        public void handleFallMultiplier() {
            if (velY < 0) velY *= ElytraPlus.this.fallMultiplier.getValue();
            else if (velY > 0) velY = 0;
        }

        public void handleAcceleration() {
            if (ElytraPlus.this.acceleration.getValue()) {
                if (!thunder.hack.utility.player.MovementUtility.isMoving()) acceleration = 0;
                acceleration = Math.min(
                    acceleration + ElytraPlus.this.accelerationMin.getValue() + ElytraPlus.this.accelerationStep.getValue() * .1,
                    ElytraPlus.this.horizontalSpeed.getValue()
                );
            } else {
                acceleration = 0;
            }
        }

        public void zeroAcceleration() {
            acceleration = 0;
        }

        protected double getSpeed() {
            return ElytraPlus.this.acceleration.getValue() ? acceleration : ElytraPlus.this.horizontalSpeed.getValue();
        }

        public String getHudString() {
            return type.name();
        }
    }

    private class Packet extends ElytraFlightMode {


        public Packet() {
            super(ElytraFlightModes.Packet);
        }

        @Override
        public void onDeactivate() {
            super.onDeactivate();
            mc.player.getAbilities().flying = oldFlying;
            mc.player.getAbilities().setFlyingSpeed(oldSpeed);
        }

        @Override
        public void onTick() {
            super.onTick();

            if (!equipped() || mc.player.fallDistance <= 0.2 || mc.options.keyShift.isDown())
                return;

            Vec3 movement = Vec3.directionFromRotation(0, mc.player.getYRot())
                .scale((mc.options.keyUp.isDown() ? 1 : mc.options.keyDown.isDown() ? -1 : 0) * horizontalSpeed.getValue());
            mc.player.setDeltaMovement(movement.add(0, (mc.options.keyJump.isDown() ? 1 : -1) * verticalSpeed.getValue(), 0));
            mc.player.connection.send(new ServerboundPlayerCommandPacket(mc.player, ServerboundPlayerCommandPacket.Action.START_FALL_FLYING));
            mc.player.connection.send(new ServerboundMovePlayerPacket.StatusOnly(true, mc.player.horizontalCollision));
        }

        @Override
        public void onPacketSend(PacketEvent.Send event) {
            if (canPacketEfly() && event.getPacket() instanceof ServerboundMovePlayerPacket) {
                mc.player.connection.send(new ServerboundPlayerCommandPacket(mc.player, ServerboundPlayerCommandPacket.Action.START_FALL_FLYING));
            }
        }

        @Override
        public void onPlayerMove() {
            mc.player.getAbilities().flying = true;
            mc.player.getAbilities().setFlyingSpeed(ElytraPlus.this.horizontalSpeed.getValue().floatValue() / 20);
        }
    }

    private class Pitch40 extends ElytraFlightMode {
        private boolean pitchingDown = true;
        private float pitch;

        public Pitch40() {
            super(ElytraFlightModes.Pitch40);
        }

        @Override
        public void onActivate() {
            if (mc.player.getY() < ElytraPlus.this.pitch40upperBounds.getValue()) {
                disable("Player must be above upper bounds!");
                return;
            } else if (mc.player.getY() - 40 < ElytraPlus.this.pitch40lowerBounds.getValue()) {
                disable("Player must be at least 40 blocks above the lower bounds!");
                return;
            }

            pitch = 37.72F;
        }

        /**
         * Create a random pitch around `pitch` that is within +/- bound/2
         *
         * @param pitch the input pitch
         * @param bound the amount of variance
         * @return the changed pitch
         */
        private float randPitch(float pitch, float bound) {
            return (float) (pitch + (bound * (Math.random() - 0.5)));
        }

        @Override
        public void onTick() {
            super.onTick();

            /*
            When descending, look at 37.72 deg
            When ascending, look up at -54.77 at 5.45 degree/tick, then lower at 0.90 deg/tick until at 37.72
             */

            if (pitchingDown && mc.player.getY() <= ElytraPlus.this.pitch40lowerBounds.getValue()) {
                pitchingDown = false;
            } else if (!pitchingDown && mc.player.getY() >= ElytraPlus.this.pitch40upperBounds.getValue()) {
                pitchingDown = true;
            }

            // Pitch upwards
            if (!pitchingDown) {
                pitch -= randPitch(ElytraPlus.this.pitch40rotationSpeedUp.getValue().floatValue(), 1.0F);

                if (pitch < -54.77F) {
                    pitch = -54.77F;
                    pitchingDown = true;
                }
                // Pitch downwards
            } else if (pitch < 37.72F) {
                pitch += randPitch(ElytraPlus.this.pitch40rotationSpeedDown.getValue().floatValue(), 0.50F);
            }

            mc.player.setXRot(pitch);
        }

        @Override
        public void autoTakeoff() {
        }

        @Override
        public void handleHorizontalSpeed(EventMove event) {
            velX = event.x;
            velZ = event.z;
        }

        @Override
        public void handleVerticalSpeed(EventMove event) {
        }

        @Override
        public void handleFallMultiplier() {
        }

        @Override
        public void handleAutopilot() {
        }
    }

    private class Bounce extends ElytraFlightMode {

        public Bounce() {
            super(ElytraFlightModes.Bounce);
        }

        boolean rubberbanded, forcedJump, changedFov;

        int tickDelay = ElytraPlus.this.restartDelay.getValue();
        double prevFov;

        @Override
        public void onTick() {
            super.onTick();

            if (equipped() && mc.options.keyJump.isDown() && !mc.player.isFallFlying() && !ElytraPlus.this.manualTakeoff.getValue())
                mc.getConnection().send(new ServerboundPlayerCommandPacket(mc.player, ServerboundPlayerCommandPacket.Action.START_FALL_FLYING));

            if (!checkConditions(mc.player) || rubberbanded) unpress();
            if (checkConditions(mc.player)) {
                if (!rubberbanded) {
                    if (prevFov != 0 && !ElytraPlus.this.sprint.getValue() && !changedFov) {
                        mc.options.fovEffectScale().set(0.0);
                        changedFov = true;
                    }
                    if (forcedJump || autoJump.getValue()) mc.options.keyJump.setDown(autoJump.getValue());
                    forcedJump = autoJump.getValue();
                    mc.options.keyUp.setDown(true);
                    lastForwardPressed = true;
                    mc.player.setYRot(getYawDirection());
                    if (ElytraPlus.this.lockPitch.getValue()) mc.player.setXRot(ElytraPlus.this.pitch.getValue().floatValue());
                }

                if (!ElytraPlus.this.sprint.getValue()) {
                    // Sprinting all the time (when not on ground) makes it rubberband on certain anticheats.
                    if (mc.player.isFallFlying()) mc.player.setSprinting(mc.player.onGround());
                    else mc.player.setSprinting(true);
                }

                // Rubberbanding
                if (rubberbanded && ElytraPlus.this.restart.getValue()) {
                    if (tickDelay > 0) {
                        tickDelay--;
                    } else {
                        mc.getConnection().send(new ServerboundPlayerCommandPacket(mc.player, ServerboundPlayerCommandPacket.Action.START_FALL_FLYING));
                        rubberbanded = false;
                        tickDelay = ElytraPlus.this.restartDelay.getValue();
                    }
                }
            }
        }

        @Override
        public void onPreTick() {
            super.onPreTick();

            if (checkConditions(mc.player) && ElytraPlus.this.sprint.getValue()) mc.player.setSprinting(true);
        }

        private void unpress() {
            if (lastForwardPressed) mc.options.keyUp.setDown(false);
            if (forcedJump) mc.options.keyJump.setDown(false);
            lastForwardPressed = forcedJump = false;
            if (changedFov) mc.options.fovEffectScale().set(prevFov);
            changedFov = false;
        }

        @Override
        public void onPacketReceive(PacketEvent.Receive event) {
            if (event.getPacket() instanceof ClientboundPlayerPositionPacket) {
                rubberbanded = true;
                mc.player.stopFallFlying();
            }
        }

        @Override
        public void onPacketSend(PacketEvent.Send event) {
            if (event.getPacket() instanceof ServerboundPlayerCommandPacket playerCommandPacket && playerCommandPacket.getAction().equals(ServerboundPlayerCommandPacket.Action.START_FALL_FLYING) && !ElytraPlus.this.sprint.getValue()) {
                mc.player.setSprinting(true);
            }
        }

        private boolean checkConditions(net.minecraft.client.player.LocalPlayer player) {
            return equipped() && !player.getAbilities().flying && !player.isPassenger() && !player.onClimbable()
                    && !player.isInWater() && !player.hasEffect(net.minecraft.world.effect.MobEffects.LEVITATION);
        }

        private float getYawDirection() {
            return switch (ElytraPlus.this.yawLockMode.getValue()) {
                case None -> mc.player.getYRot();
                case Smart -> Math.round((mc.player.getYRot() + 1f) / 45f) * 45f;
                case Simple -> ElytraPlus.this.yaw.getValue().floatValue();
            };

        }

        @Override
        public void onActivate() {
            prevFov = mc.options.fovEffectScale().get();
        }

        @Override
        public void onDeactivate() {
            unpress();
            rubberbanded = false;
        }
    }
}
