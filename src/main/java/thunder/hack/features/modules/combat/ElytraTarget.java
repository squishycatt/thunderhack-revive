package thunder.hack.features.modules.combat;

import meteordevelopment.orbit.EventHandler;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket;
import net.minecraft.world.entity.projectile.FireworkRocketEntity;
import net.minecraft.network.protocol.game.ServerboundUseItemPacket;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import thunder.hack.core.Managers;
import thunder.hack.core.manager.client.ModuleManager;
import thunder.hack.events.impl.EventPostTick;
import thunder.hack.features.modules.Module;
import thunder.hack.setting.Setting;
import thunder.hack.utility.player.InventoryUtility;


public final class ElytraTarget extends Module {
    public ElytraTarget() {
        super("ElytraTarget", Category.COMBAT);
    }

    public final Setting<Float> range = new Setting<>("Range", 64f, 8f, 128f);
    public final Setting<Integer> fov = new Setting<>("FOV", 180, 1, 180);
    public final Setting<Boolean> targetPlayers = new Setting<>("Players", true);
    public final Setting<Boolean> targetMobs = new Setting<>("Mobs", false);
    public final Setting<Boolean> ignoreInvisible = new Setting<>("IgnoreInvisible", true);
    public final Setting<Integer> hurtTime = new Setting<>("HurtTime", 10, 0, 10);
    public final Setting<Boolean> onlyVisible = new Setting<>("OnlyVisible", true);
    public final Setting<Boolean> lockTarget = new Setting<>("LockTarget", true);

    public final Setting<Boolean> rotate = new Setting<>("Rotate", true);
    public final Setting<Boolean> sharp = new Setting<>("Sharp", false, v -> rotate.getValue());
    public final Setting<Float> yawSpeed = new Setting<>("YawSpeed", 45f, 5f, 180f, v -> rotate.getValue());
    public final Setting<Float> pitchSpeed = new Setting<>("PitchSpeed", 35f, 5f, 180f, v -> rotate.getValue());
    public final Setting<Boolean> microAdjust = new Setting<>("MicroAdjust", true, v -> rotate.getValue());
    public final Setting<Boolean> look = new Setting<>("Look", false, v -> rotate.getValue());
    public final Setting<Boolean> ignoreKillAuraRotation = new Setting<>("IgnoreKillAuraRotation", true, v -> rotate.getValue());
    public final Setting<Boolean> autoDistance = new Setting<>("AutoDistance", true, v -> rotate.getValue());
    public final Setting<Float> idealDistance = new Setting<>("IdealDistance", 10f, 3f, 30f, v -> rotate.getValue() && autoDistance.getValue());
    public final Setting<Boolean> prediction = new Setting<>("Prediction", true, v -> rotate.getValue());
    public final Setting<PredictionMode> predictionMode = new Setting<>("PredictionMode", PredictionMode.Simple, v -> rotate.getValue() && prediction.getValue());
    public final Setting<Float> predictionMultiplier = new Setting<>("PredictionMultiplier", 1.9f, 0.5f, 3f, v -> rotate.getValue() && prediction.getValue());
    public final Setting<Boolean> glidingOnly = new Setting<>("GlidingOnly", true, v -> rotate.getValue() && prediction.getValue());
    public final Setting<RotateAt> rotateAt = new Setting<>("RotateAt", RotateAt.Eyes, v -> rotate.getValue());

    public final Setting<Boolean> safe = new Setting<>("Safe", true);
    public final Setting<Boolean> alwaysGlide = new Setting<>("AlwaysGlide", false);

    public final Setting<Boolean> autoFirework = new Setting<>("AutoFirework", true);
    public final Setting<FireworkMode> fireworkMode = new Setting<>("FireworkMode", FireworkMode.Normal, v -> autoFirework.getValue());
    public final Setting<Float> extraDistance = new Setting<>("ExtraDistance", 50f, 5f, 100f, v -> autoFirework.getValue());
    public final Setting<Integer> fireworkMinCooldown = new Setting<>("CooldownMin", 8, 1, 50, v -> autoFirework.getValue());
    public final Setting<Integer> fireworkMaxCooldown = new Setting<>("CooldownMax", 10, 1, 50, v -> autoFirework.getValue());
    public final Setting<Integer> slotResetDelay = new Setting<>("SlotResetDelay", 0, 0, 20, v -> autoFirework.getValue() && fireworkMode.getValue() == FireworkMode.Normal);

    private int fireworkTicks;
    private Entity target;
    private float rotationYaw;
    private float rotationPitch;
    private float prevYaw;
    private float prevPitch;
    private boolean rotationInitialized;
    private boolean steering;
    private int rocketSlot = -1;
    private int restoreSlot = -1;
    private int restoreTicks;

    @Override
    public void onEnable() {
        target = null;
        rotationInitialized = false;
        restoreSlot = -1;
        restoreTicks = 0;
        fireworkTicks = fireworkDelay(false);
    }

    private void restoreHand() {
        // Do not undo a manual scroll while the configurable switch delay is running.
        if (restoreSlot >= 0 && mc.player != null && mc.player.getInventory().getSelectedSlot() == rocketSlot)
            InventoryUtility.switchTo(restoreSlot);
        restoreSlot = rocketSlot = -1;
    }

    private void release() {
        target = null;
        rotationInitialized = false;
        restoreHand();
    }

    @Override public void onDisable() {
        restoreView();
        release();
    }

    @Override public void onLogout() {
        steering = rotationInitialized = false;
        restoreSlot = rocketSlot = -1;
        target = null;
    }

    @Override public void onUnload() {
        onDisable();
    }

    @Override
    public void onUpdate() {
        if (fullNullCheck()) {
            onLogout();
            return;
        }
        restoreView();
        if (fireworkTicks > 0) fireworkTicks--;
        if (restoreSlot >= 0 && --restoreTicks <= 0) restoreHand();
        var player = mc.player;
        if (ModuleManager.elytraAuraFlying() || mc.gui.screen() != null || !player.isAlive()
                || player.isPassenger() || player.isSpectator() || player.isInLiquid() || player.isShiftKeyDown()
                || !player.isFallFlying() && (!alwaysGlide.getValue() || player.onGround())) {
            release();
            return;
        }
        Entity next = findTarget();
        if (next != target) rotationInitialized = false;
        target = next;
        if (target == null) {
            restoreHand();
            return;
        }
        if (!player.isFallFlying()) {
            if (!player.getItemBySlot(EquipmentSlot.CHEST).is(Items.ELYTRA) || !player.tryToStartFallFlying()) {
                release();
                return;
            }
            player.connection.send(new ServerboundPlayerCommandPacket(player, ServerboundPlayerCommandPacket.Action.START_FALL_FLYING));
        }

        boolean blocked = safe.getValue() && !mc.level.noCollision(player,
                player.getBoundingBox().expandTowards(player.getDeltaMovement().scale(3)));
        if (rotate.getValue()) {
            updateRotation();
            if (blocked) rotationPitch = Math.min(rotationPitch, -35);
            // LocalPlayer.tick posts PlayerUpdate before travel, then EventPostTick
            // after the rocket also reads our look vector. The old travel event is not emitted.
            prevYaw = player.getYRot();
            prevPitch = player.getXRot();
            steering = !look.getValue();
            player.setYRot(rotationYaw);
            player.setXRot(rotationPitch);
        } else rotationInitialized = false;
        if (autoFirework.getValue() && !blocked && !player.isUsingItem() && mc.gameMode != null)
            updateFirework();
    }

    @EventHandler
    public void afterTravel(EventPostTick event) {
        restoreView();
    }

    private void restoreView() {
        if (steering && mc.player != null) {
            mc.player.setYRot(prevYaw);
            mc.player.setXRot(prevPitch);
        }
        steering = false;
    }

    private Entity findTarget() {
        Entity candidate = null;
        if (ModuleManager.aura.isEnabled() && Aura.target != null) candidate = Aura.target;
        else if (ModuleManager.liquidAura.isEnabled() && LiquidAura.target != null) candidate = LiquidAura.target;

        if (lockTarget.getValue() && target != null && validTarget(target)) return target;
        if (candidate != null && validTarget(candidate)) return candidate;

        Entity best = null;
        double bestDistance = Double.MAX_VALUE;
        Iterable<? extends LivingEntity> nearby = targetMobs.getValue()
                ? mc.level.getEntitiesOfClass(LivingEntity.class, mc.player.getBoundingBox().inflate(range.getValue()))
                : mc.level.players();
        for (LivingEntity living : nearby) {
            double distance = mc.player.distanceToSqr(living);
            if (distance < bestDistance && validTarget(living)) {
                bestDistance = distance;
                best = living;
            }
        }
        return best;
    }

    private boolean validTarget(Entity entity) {
        if (!(entity instanceof LivingEntity living) || entity == mc.player
                || entity.level() != mc.level || entity.isRemoved() || entity.isSpectator() || !entity.isAttackable()
                || living.isDeadOrDying() || living.getHealth() <= 0)
            return false;
        if (entity instanceof Player player) {
            if (!targetPlayers.getValue()
                    || Managers.FRIEND.isFriend(player.getName().getString())
                    || player.isCreative() || !mc.player.canHarmPlayer(player) || mc.player.isAlliedTo(player)
                    || ModuleManager.antiBot.isEnabled() && AntiBot.bots.contains(player))
                return false;
        } else if (!targetMobs.getValue()) {
            return false;
        }
        if (ignoreInvisible.getValue() && living.isInvisible()) return false;
        if (living.hurtTime > hurtTime.getValue()) return false;
        if (mc.player.distanceToSqr(living) > range.getValue() * range.getValue()) return false;
        if (getFovAngle(living) > fov.getValue()) return false;
        return !onlyVisible.getValue() || mc.player.hasLineOfSight(living);
    }

    private float getFovAngle(LivingEntity entity) {
        float yaw = (float) Mth.wrapDegrees(Math.toDegrees(Math.atan2(entity.getZ() - mc.player.getZ(), entity.getX() - mc.player.getX())) - 90.0);
        return Math.abs(Mth.wrapDegrees(yaw - mc.player.getYRot()));
    }

    private void updateRotation() {
        if (!(target instanceof LivingEntity living)) return;

        Vec3 point = rotateAt.getValue() == RotateAt.Eyes ? living.getEyePosition()
                : living.position().add(0.0, living.getBbHeight() / 2.0, 0.0);

        if (prediction.getValue() && (!glidingOnly.getValue() || living.isFallFlying())) {
            double multiplier = predictionMultiplier.getValue();
            Vec3 velocity = living.position().subtract(living.xo, living.yo, living.zo);
            // A teleport or a newly tracked entity is not a velocity sample.
            if (velocity.lengthSqr() < 36) point = point.add(velocity.scale(multiplier));
            if (predictionMode.getValue() == PredictionMode.WithGravity)
                point = point.add(0.0, -0.5 * 0.05 * multiplier * multiplier, 0.0);
        }

        if (autoDistance.getValue()) {
            // Aim along a tangent inside the follow radius instead of overshooting the target.
            Vec3 delta = point.subtract(mc.player.getEyePosition());
            double distance = delta.horizontalDistance();
            if (distance > 0.01 && distance < idealDistance.getValue()) {
                double offset = Math.acos(distance / idealDistance.getValue());
                Vec3 tangent = delta.yRot((float) offset);
                point = mc.player.getEyePosition().add(tangent);
            }
        }

        float[] angle = Managers.PLAYER.calcAngle(point);
        if (angle == null) return;

        if (!rotationInitialized) {
            rotationYaw = mc.player.getYRot();
            rotationPitch = mc.player.getXRot();
            rotationInitialized = true;
        }

        float speedMultiplier = sharp.getValue() ? 1.5f : 1.0f;
        float yawLimit = yawSpeed.getValue() * speedMultiplier;
        float pitchLimit = pitchSpeed.getValue() * speedMultiplier;
        float deltaYaw = Mth.wrapDegrees(angle[0] - rotationYaw);
        float deltaPitch = angle[1] - rotationPitch;
        float moveYaw = Mth.clamp(deltaYaw, -yawLimit, yawLimit);
        float movePitch = Mth.clamp(deltaPitch, -pitchLimit, pitchLimit);

        if (microAdjust.getValue() && Math.abs(deltaYaw) + Math.abs(deltaPitch) < 5.0f) {
            long now = System.currentTimeMillis();
            float jitter = (float) (Math.sin(now / 80.0) * 0.08 + Math.cos(now / 120.0) * 0.05);
            moveYaw += jitter * 0.2f;
            movePitch += jitter * 0.8f;
        }

        rotationYaw = Mth.wrapDegrees(rotationYaw + moveYaw);
        rotationPitch = Mth.clamp(rotationPitch + movePitch, -90.0f, 90.0f);
    }

    private void updateFirework() {
        if (restoreSlot >= 0 || fireworkTicks > 0) return;
        double distance = mc.player.distanceTo(target);
        if (autoDistance.getValue() && distance <= idealDistance.getValue() + 1) return;
        Vec3 direction = target.position().subtract(mc.player.position()).normalize();
        if (mc.player.getLookAngle().dot(direction) < 0.65) return;
        // A boost lasts longer than the default cooldown. Do not stack rockets.
        if (!mc.level.getEntitiesOfClass(FireworkRocketEntity.class, mc.player.getBoundingBox().inflate(2),
                rocket -> rocket.getOwner() == mc.player).isEmpty()) return;
        if (useFirework()) {
            fireworkTicks = fireworkDelay(distance > extraDistance.getValue());
        }
    }

    private boolean useFirework() {
        if (MaceFlight.rocket(mc.player.getOffhandItem())) return mc.gameMode.useItem(mc.player, InteractionHand.OFF_HAND).consumesAction();
        int slot = -1;
        for (int i = 0; i < 9; i++) {
            if (MaceFlight.rocket(mc.player.getInventory().getItem(i))) {
                slot = i;
                break;
            }
        }
        if (slot < 0) return false;

        int previous = mc.player.getInventory().getSelectedSlot();
        if (fireworkMode.is(FireworkMode.Packet)) {
            try {
                sendPacket(new ServerboundSetCarriedItemPacket(slot));
                useItem(InteractionHand.MAIN_HAND);
                return true;
            } finally {
                sendPacket(new ServerboundSetCarriedItemPacket(previous));
            }
        }
        if (slot != previous) {
            restoreSlot = previous;
            rocketSlot = slot;
            restoreTicks = slotResetDelay.getValue();
            InventoryUtility.switchTo(slot);
        }
        try {
            return mc.gameMode.useItem(mc.player, InteractionHand.MAIN_HAND).consumesAction();
        } finally {
            if (restoreTicks == 0) restoreHand();
        }
    }

    private void useItem(InteractionHand hand) {
        sendSequencedPacket(id -> new ServerboundUseItemPacket(hand, id, mc.player.getYRot(), mc.player.getXRot()));
    }

    private int fireworkDelay(boolean far) {
        int min = Math.min(fireworkMinCooldown.getValue(), fireworkMaxCooldown.getValue());
        int max = Math.max(fireworkMinCooldown.getValue(), fireworkMaxCooldown.getValue());
        return far ? min : max;
    }

    public boolean hasTarget() {
        return target != null;
    }

    @Override
    public String getDisplayInfo() {
        return target == null ? null : target.getName().getString();
    }

    public enum PredictionMode {
        Simple, WithGravity
    }

    public enum RotateAt {
        Eyes, Center
    }

    public enum FireworkMode {
        Normal, Packet
    }
}
