package thunder.hack.features.modules.combat;

import meteordevelopment.orbit.EventHandler;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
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
import thunder.hack.events.impl.EventPlayerTravel;
import thunder.hack.features.modules.Module;
import thunder.hack.setting.Setting;
import thunder.hack.utility.Timer;
import thunder.hack.utility.player.InventoryUtility;
import thunder.hack.utility.player.SearchInvResult;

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

    private final Timer fireworkTimer = new Timer();
    private Entity target;
    private float rotationYaw;
    private float rotationPitch;
    private float prevYaw;
    private float prevPitch;
    private boolean rotationInitialized;
    private int restoreSlot = -1;
    private int restoreTicks;
    private long nextFireworkDelay;

    @Override
    public void onEnable() {
        target = null;
        rotationInitialized = false;
        restoreSlot = -1;
        restoreTicks = 0;
        nextFireworkDelay = fireworkDelay(false);
        fireworkTimer.reset();
    }

    @Override
    public void onDisable() {
        target = null;
        if (restoreSlot != -1 && mc.player != null) {
            InventoryUtility.switchTo(restoreSlot);
            restoreSlot = -1;
        }
    }

    @Override
    public void onUpdate() {
        if (fullNullCheck()) return;
        if (ModuleManager.elytraAuraFlying()) {
            target = null;
            rotationInitialized = false;
            return;
        }

        if (restoreSlot != -1) {
            if (restoreTicks-- <= 0) {
                InventoryUtility.switchTo(restoreSlot);
                restoreSlot = -1;
            }
        }

        if (!mc.player.isFallFlying() && !alwaysGlide.getValue()) {
            target = null;
            return;
        }

        target = findTarget();
        if (target == null) return;

        if (alwaysGlide.getValue() && !mc.player.isFallFlying()
                && !mc.player.onGround()
                && mc.player.getItemBySlot(EquipmentSlot.CHEST).getItem() == Items.ELYTRA)
            mc.player.startFallFlying();

        if (safe.getValue() && !mc.level.noCollision(mc.player, mc.player.getBoundingBox().move(mc.player.getDeltaMovement())))
            mc.player.setDeltaMovement(mc.player.getDeltaMovement().add(0.0, 0.1, 0.0));

        if (rotate.getValue() && mc.player.isFallFlying())
            updateRotation();

        if (autoFirework.getValue() && mc.player.isFallFlying())
            updateFirework();
    }

    private Entity findTarget() {
        Entity candidate = null;
        if (ModuleManager.aura.isEnabled() && Aura.target != null) candidate = Aura.target;
        else if (ModuleManager.liquidAura.isEnabled() && LiquidAura.target != null) candidate = LiquidAura.target;

        if (candidate != null && validTarget(candidate)) return candidate;
        if (lockTarget.getValue() && target != null && validTarget(target)) return target;

        Entity best = null;
        double bestDistance = Double.MAX_VALUE;
        for (Entity entity : mc.level.entitiesForRendering()) {
            if (!(entity instanceof LivingEntity living) || !validTarget(living)) continue;
            double distance = mc.player.distanceToSqr(living);
            if (distance < bestDistance) {
                bestDistance = distance;
                best = living;
            }
        }
        return best;
    }

    private boolean validTarget(Entity entity) {
        if (!(entity instanceof LivingEntity living) || entity == mc.player
                || living.isDeadOrDying() || living.getHealth() <= 0)
            return false;
        if (entity instanceof Player player) {
            if (!targetPlayers.getValue()
                    || Managers.FRIEND.isFriend(player.getName().getString())
                    || AntiBot.bots.contains(player))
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
        return Math.abs(yaw - Mth.wrapDegrees(mc.player.getYRot()));
    }

    private void updateRotation() {
        if (!(target instanceof LivingEntity living)) return;

        Vec3 point = rotateAt.getValue() == RotateAt.Eyes ? living.getEyePosition()
                : living.position().add(0.0, living.getBbHeight() / 2.0, 0.0);

        if (prediction.getValue() && (!glidingOnly.getValue() || living.isFallFlying())) {
            double multiplier = predictionMultiplier.getValue();
            point = point.add(living.getDeltaMovement().scale(multiplier));
            if (predictionMode.getValue() == PredictionMode.WithGravity)
                point = point.add(0.0, -0.5 * 0.05 * multiplier * multiplier, 0.0);
        }

        if (autoDistance.getValue()) {
            double distance = mc.player.position().distanceTo(point);
            if (distance < idealDistance.getValue() && distance > 0.01) {
                Vec3 direction = point.subtract(mc.player.position()).normalize();
                point = mc.player.position().add(direction.scale(idealDistance.getValue()));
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

    @EventHandler
    public void onPlayerTravel(EventPlayerTravel event) {
        if (!isEnabled() || target == null || ModuleManager.elytraAuraFlying()
                || !rotate.getValue() || !mc.player.isFallFlying()) return;

        if (event.isPre()) {
            prevYaw = mc.player.getYRot();
            prevPitch = mc.player.getXRot();
            mc.player.setYRot(rotationYaw);
            mc.player.setXRot(rotationPitch);
        } else if (!look.getValue()) {
            mc.player.setYRot(prevYaw);
            mc.player.setXRot(prevPitch);
        }
    }

    private void updateFirework() {
        if (target == null || !fireworkTimer.passedMs(nextFireworkDelay)) return;
        if (mc.player.isInWater() || mc.player.isInLava() || mc.player.isPassenger()) return;

        if (useFirework()) {
            fireworkTimer.reset();
            nextFireworkDelay = fireworkDelay(mc.player.distanceTo(target) > extraDistance.getValue());
        }
    }

    private boolean useFirework() {
        if (mc.player.getOffhandItem().getItem() == Items.FIREWORK_ROCKET) {
            useItem(InteractionHand.OFF_HAND);
            return true;
        }

        SearchInvResult result = InventoryUtility.findItemInHotBar(Items.FIREWORK_ROCKET);
        if (!result.found()) return false;

        if (fireworkMode.getValue() == FireworkMode.Packet) {
            int previous = mc.player.getInventory().getSelectedSlot();
            sendPacket(new ServerboundSetCarriedItemPacket(result.slot()));
            useItem(InteractionHand.MAIN_HAND);
            sendPacket(new ServerboundSetCarriedItemPacket(previous));
            return true;
        }

        if (!result.isHolding()) {
            restoreSlot = mc.player.getInventory().getSelectedSlot();
            restoreTicks = slotResetDelay.getValue();
            InventoryUtility.switchTo(result.slot());
        }
        useItem(InteractionHand.MAIN_HAND);
        return true;
    }

    private void useItem(InteractionHand hand) {
        sendSequencedPacket(id -> new ServerboundUseItemPacket(hand, id, mc.player.getYRot(), mc.player.getXRot()));
    }

    private long fireworkDelay(boolean far) {
        int min = Math.min(fireworkMinCooldown.getValue(), fireworkMaxCooldown.getValue());
        int max = Math.max(fireworkMinCooldown.getValue(), fireworkMaxCooldown.getValue());
        int ticks = far ? max : min;
        return Math.max(50L, ticks * 50L);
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
