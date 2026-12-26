package thunder.hack.features.modules.combat;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.network.protocol.game.ServerboundUseItemPacket;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import thunder.hack.core.Managers;
import thunder.hack.features.modules.Module;
import thunder.hack.setting.Setting;
import thunder.hack.utility.Timer;
import thunder.hack.utility.player.PlayerUtility;

public final class LiquidAura extends Module {
    public LiquidAura() {
        super("LiquidAura", Category.COMBAT);
    }

    public static Entity target;

    public final Setting<Float> range = new Setting<>("Range", 3.0f, 1.0f, 6.0f);
    public final Setting<Float> wallRange = new Setting<>("WallRange", 3.0f, 0.0f, 6.0f);
    public final Setting<Integer> fov = new Setting<>("FOV", 180, 1, 180);
    public final Setting<Integer> hurtTime = new Setting<>("HurtTime", 10, 0, 10);
    public final Setting<Boolean> targetPlayers = new Setting<>("Players", true);
    public final Setting<Boolean> targetMobs = new Setting<>("Mobs", false);
    public final Setting<Boolean> ignoreInvisible = new Setting<>("IgnoreInvisible", true);
    public final Setting<Boolean> ignoreShield = new Setting<>("IgnoreShield", true);
    public final Setting<Sort> sort = new Setting<>("TargetSort", Sort.Distance);
    public final Setting<Boolean> rotate = new Setting<>("Rotate", true);
    public final Setting<RotationMode> rotationMode = new Setting<>("RotationMode", RotationMode.Smooth, v -> rotate.getValue());
    public final Setting<Float> rotationSpeed = new Setting<>("RotationSpeed", 180f, 10f, 180f, v -> rotate.getValue());
    public final Setting<Integer> minCps = new Setting<>("MinCPS", 5, 1, 20);
    public final Setting<Integer> maxCps = new Setting<>("MaxCPS", 8, 1, 20);
    public final Setting<Boolean> attackCooldown = new Setting<>("AttackCooldown", false);
    public final Setting<Boolean> criticals = new Setting<>("Criticals", false);
    public final Setting<Boolean> keepSprint = new Setting<>("KeepSprint", true);
    public final Setting<Boolean> autoJump = new Setting<>("AutoJump", false);
    public final Setting<Boolean> autoBlock = new Setting<>("AutoBlock", false);
    public final Setting<Boolean> unpressShield = new Setting<>("UnpressShield", true);
    public final Setting<Boolean> pauseWhileUsing = new Setting<>("PauseWhileUsing", false);
    public final Setting<Boolean> pauseInInventory = new Setting<>("PauseInInventory", true);

    private final Timer attackTimer = new Timer();
    private long nextAttackDelay = 0;
    private boolean autoBlocking;

    @Override
    public void onEnable() {
        target = null;
        nextAttackDelay = randomDelay();
        attackTimer.reset();
        autoBlocking = false;
    }

    @Override
    public void onDisable() {
        target = null;
        if (autoBlocking && mc.player != null && mc.player.isUsingItem() && mc.player.getUseItem().getItem() == Items.SHIELD)
            releaseShield();
        autoBlocking = false;
    }

    @Override
    public void onUpdate() {
        if (fullNullCheck() || mc.gameMode == null) return;
        if (pauseInInventory.getValue() && mc.gui.screen() != null) return;
        if (pauseWhileUsing.getValue() && mc.player.isUsingItem() && mc.player.getUseItem().getItem() != Items.SHIELD) return;

        target = findTarget();
        if (target == null) {
            if (autoBlocking) stopAutoBlocking();
            return;
        }

        if (autoJump.getValue() && mc.player.onGround() && !mc.options.keyJump.isDown())
            mc.player.jumpFromGround();

        if (rotate.getValue()) {
            Vec3 point = target.getEyePosition();
            float[] angle = Managers.PLAYER.calcAngle(point);
            if (angle != null) {
                if (rotationMode.getValue() == RotationMode.Snap) {
                    mc.player.setYRot(angle[0]);
                    mc.player.setXRot(angle[1]);
                } else {
                    float step = rotationSpeed.getValue();
                    mc.player.setYRot(approach(mc.player.getYRot(), angle[0], step));
                    mc.player.setXRot(approach(mc.player.getXRot(), angle[1], step));
                }
            }
        }

        boolean click = attackTimer.passedMs(nextAttackDelay);
        if (click) {
            double distance = mc.player.distanceTo(target);
            boolean visible = PlayerUtility.canSee(target.getEyePosition());
            if (distance > (visible ? range.getValue() : wallRange.getValue())) click = false;
            if (click && attackCooldown.getValue() && mc.player.getAttackStrengthScale(0.5f) < 0.9f) click = false;
        }

        if (!click) {
            if (autoBlock.getValue()) startAutoBlocking();
            return;
        }

        boolean shieldUsed = mc.player.isUsingItem() && mc.player.getUseItem().getItem() == Items.SHIELD;
        if (shieldUsed && unpressShield.getValue())
            releaseShield();

        if (criticals.getValue() && mc.player.onGround())
            mc.player.jumpFromGround();

        mc.gameMode.attack(mc.player, target);
        mc.player.swing(InteractionHand.MAIN_HAND);
        if (keepSprint.getValue())
            mc.player.setSprinting(true);

        nextAttackDelay = randomDelay();
        attackTimer.reset();

        if (autoBlock.getValue())
            startAutoBlocking();
        else if (shieldUsed && unpressShield.getValue())
            useShield(findShieldHand());
    }

    private Entity findTarget() {
        Entity best = null;
        double bestScore = Double.MAX_VALUE;
        for (Entity entity : mc.level.entitiesForRendering()) {
            if (!(entity instanceof LivingEntity living) || entity == mc.player
                    || living.isDeadOrDying() || living.getHealth() <= 0)
                continue;

            if (entity instanceof Player player) {
                if (!targetPlayers.getValue()
                        || Managers.FRIEND.isFriend(player.getName().getString())
                        || AntiBot.bots.contains(player))
                    continue;
            } else if (!targetMobs.getValue()) {
                continue;
            }

            if (ignoreInvisible.getValue() && living.isInvisible()) continue;
            if (living.hurtTime > hurtTime.getValue()) continue;
            if (entity instanceof Player player && !ignoreShield.getValue() && player.isUsingItem()
                    && (player.getOffhandItem().getItem() == Items.SHIELD || player.getMainHandItem().getItem() == Items.SHIELD))
                continue;

            double distance = mc.player.distanceTo(living);
            boolean visible = PlayerUtility.canSee(living.getEyePosition());
            if (distance > (visible ? range.getValue() : wallRange.getValue())) continue;
            if (getFovAngle(living) > fov.getValue()) continue;

            double score = switch (sort.getValue()) {
                case Distance -> distance;
                case FOV -> getFovAngle(living);
                case Health -> living.getHealth() + living.getAbsorptionAmount();
            };
            if (score < bestScore) {
                bestScore = score;
                best = living;
            }
        }
        return best;
    }

    private float getFovAngle(LivingEntity entity) {
        float yaw = (float) Mth.wrapDegrees(Math.toDegrees(Math.atan2(entity.getZ() - mc.player.getZ(), entity.getX() - mc.player.getX())) - 90.0);
        return Math.abs(yaw - Mth.wrapDegrees(mc.player.getYRot()));
    }

    private float approach(float current, float target, float step) {
        float delta = Mth.wrapDegrees(target - current);
        if (Math.abs(delta) <= step) return target;
        return current + Math.signum(delta) * step;
    }

    private long randomDelay() {
        float cps = minCps.getValue() + (float) Math.random() * Math.max(1, maxCps.getValue() - minCps.getValue());
        return Math.max(50L, (long) (1000.0f / cps));
    }

    private InteractionHand findShieldHand() {
        if (mc.player == null) return null;
        if (mc.player.getOffhandItem().getItem() == Items.SHIELD) return InteractionHand.OFF_HAND;
        if (mc.player.getMainHandItem().getItem() == Items.SHIELD) return InteractionHand.MAIN_HAND;
        return null;
    }

    private void startAutoBlocking() {
        if (mc.player.isUsingItem()) return;
        InteractionHand hand = findShieldHand();
        if (hand == null) return;
        useShield(hand);
        autoBlocking = true;
    }

    private void stopAutoBlocking() {
        if (autoBlocking && mc.player != null && mc.player.isUsingItem() && mc.player.getUseItem().getItem() == Items.SHIELD)
            releaseShield();
        autoBlocking = false;
    }

    private void useShield(InteractionHand hand) {
        if (hand == null) return;
        sendSequencedPacket(id -> new ServerboundUseItemPacket(hand, id, mc.player.getYRot(), mc.player.getXRot()));
    }

    private void releaseShield() {
        sendPacket(new ServerboundPlayerActionPacket(ServerboundPlayerActionPacket.Action.RELEASE_USE_ITEM, BlockPos.ZERO, Direction.DOWN));
    }

    @Override
    public String getDisplayInfo() {
        return target == null ? null : target.getName().getString();
    }

    public enum Sort {
        Distance, FOV, Health
    }

    public enum RotationMode {
        Smooth, Snap
    }
}
