package thunder.hack.features.modules.movement;

import meteordevelopment.orbit.EventHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec2;
import thunder.hack.core.Managers;
import thunder.hack.core.manager.client.ModuleManager;
import thunder.hack.events.impl.EventKeyboardInput;
import thunder.hack.events.impl.EventMove;
import thunder.hack.features.modules.Module;
import thunder.hack.features.modules.combat.Aura;
import thunder.hack.features.modules.combat.LiquidAura;
import thunder.hack.setting.Setting;
import thunder.hack.utility.player.MovementUtility;

public final class LiquidTargetStrafe extends Module {
    public LiquidTargetStrafe() {
        super("LiquidTargetStrafe", Category.MOVEMENT);
    }

    private final Setting<Mode> mode = new Setting<>("Mode", Mode.Motion);
    private final Setting<Float> range = new Setting<>("Range", 4.2f, 1.0f, 8.0f);
    private final Setting<Float> radius = new Setting<>("Radius", 1.0f, 0.2f, 5.0f);
    private final Setting<Float> speed = new Setting<>("Speed", 0.3f, 0.1f, 1.0f, v -> mode.getValue() == Mode.Input);
    private final Setting<Boolean> onlySpeed = new Setting<>("OnlySpeed", false);
    private final Setting<Boolean> onlyOnGround = new Setting<>("OnlyOnGround", false);
    private final Setting<Boolean> controlDirection = new Setting<>("ControlDirection", true);
    private final Setting<Boolean> edgeCheck = new Setting<>("EdgeCheck", true);
    private final Setting<Float> maxFallHeight = new Setting<>("MaxFallHeight", 1.2f, 0.1f, 4.0f, v -> edgeCheck.getValue());
    private final Setting<Boolean> voidCheck = new Setting<>("VoidCheck", true);
    private final Setting<Boolean> adaptiveRange = new Setting<>("AdaptiveRange", false);
    private final Setting<Boolean> requireSpace = new Setting<>("RequireSpace", false);
    private final Setting<Boolean> requireSpeed = new Setting<>("RequireSpeed", false);
    private final Setting<Boolean> requireKillAura = new Setting<>("RequireKillAura", false);
    private final Setting<Boolean> requireGround = new Setting<>("RequireGround", false);

    private Entity target;
    private boolean direction = true;

    @Override
    public void onDisable() {
        target = null;
    }

    @Override
    public void onUpdate() {
        if (fullNullCheck()) return;
        target = findTarget();
        if (mc.player.horizontalCollision)
            direction = !direction;
        if (controlDirection.getValue()) {
            boolean left = mc.options.keyLeft.isDown();
            boolean right = mc.options.keyRight.isDown();
            if (left && !right) direction = false;
            else if (right && !left) direction = true;
        }
    }

    private Entity findTarget() {
        Entity candidate = null;
        if (ModuleManager.liquidAura.isEnabled() && LiquidAura.target != null)
            candidate = LiquidAura.target;
        else if (ModuleManager.aura.isEnabled() && Aura.target != null)
            candidate = Aura.target;
        if (candidate != null && mc.player.distanceToSqr(candidate) <= range.getValue() * range.getValue())
            return candidate;
        return Managers.COMBAT.getNearestTarget(range.getValue());
    }

    private boolean canStrafe() {
        if (mc.player.isShiftKeyDown() || mc.player.isInLava() || mc.player.isUnderWater()) return false;
        if (ModuleManager.scaffold.isEnabled()) return false;
        if (onlySpeed.getValue() && !ModuleManager.speed.isEnabled()) return false;
        if (onlyOnGround.getValue() && !mc.player.onGround()) return false;
        if (requireSpace.getValue() && !mc.options.keyJump.isDown()) return false;
        if (requireSpeed.getValue() && !ModuleManager.speed.isEnabled()) return false;
        if (requireKillAura.getValue() && !ModuleManager.aura.isEnabled() && !ModuleManager.liquidAura.isEnabled()) return false;
        if (requireGround.getValue() && !mc.player.onGround()) return false;
        return !mc.player.getAbilities().flying;
    }

    private double[] strafePoint(double moveSpeed, double orbitRadius) {
        double distance = Math.sqrt(mc.player.distanceToSqr(target));
        if (distance < 0.01) return new double[]{mc.player.getX(), mc.player.getZ()};
        double angular = moveSpeed / Math.max(distance, 0.05);
        double wrap = Math.atan2(mc.player.getZ() - target.getZ(), mc.player.getX() - target.getX());
        wrap += direction ? angular : -angular;
        double x = target.getX() + orbitRadius * Math.cos(wrap);
        double z = target.getZ() + orbitRadius * Math.sin(wrap);
        return new double[]{x, z};
    }

    private double[] resolveStrafePoint(double moveSpeed) {
        double[] point = strafePoint(moveSpeed, radius.getValue());
        if (validPoint(point)) return point;

        if (adaptiveRange.getValue()) {
            double currentRadius = radius.getValue() * 0.75;
            while (currentRadius >= 0.2) {
                point = strafePoint(moveSpeed, currentRadius);
                if (validPoint(point)) return point;
                currentRadius *= 0.75;
            }
        }

        direction = !direction;
        point = strafePoint(moveSpeed, radius.getValue());
        return validPoint(point) ? point : null;
    }

    private boolean validPoint(double[] point) {
        AABB box = mc.player.getBoundingBox().move(point[0] - mc.player.getX(), 0.0, point[1] - mc.player.getZ());
        if (!mc.level.noCollision(mc.player, box)) return false;
        if (!mc.player.onGround()) return true;
        if (edgeCheck.getValue() && !hasGroundBelow(point[0], point[1], (int) Math.ceil(maxFallHeight.getValue())))
            return false;
        return !voidCheck.getValue() || hasGroundBelow(point[0], point[1], 64);
    }

    private boolean hasGroundBelow(double x, double z, int depth) {
        int startY = (int) Math.floor(mc.player.getY());
        for (int i = 0; i < depth; i++) {
            if (mc.level.getBlockState(BlockPos.containing(x, startY - i, z)).blocksMotion())
                return true;
        }
        return false;
    }

    private double angleTo(double x, double z) {
        return Math.toDegrees(Math.atan2(z - mc.player.getZ(), x - mc.player.getX())) - 90.0;
    }

    @EventHandler
    public void onMove(EventMove event) {
        if (mode.getValue() != Mode.Motion || target == null || !canStrafe() || !MovementUtility.isMoving()) return;

        double moveSpeed = Math.hypot(mc.player.getDeltaMovement().x, mc.player.getDeltaMovement().z);
        if (moveSpeed <= 0.0) return;
        double[] point = resolveStrafePoint(moveSpeed);
        if (point == null) return;
        double angle = angleTo(point[0], point[1]);
        event.setX(moveSpeed * -Math.sin(Math.toRadians(angle)));
        event.setZ(moveSpeed * Math.cos(Math.toRadians(angle)));
        event.cancel();
    }

    @EventHandler
    public void onKeyboardInput(EventKeyboardInput event) {
        if (mode.getValue() != Mode.Input || target == null || !canStrafe() || !MovementUtility.isMoving()) return;

        double[] point = resolveStrafePoint(speed.getValue());
        if (point == null) return;
        double dx = point[0] - mc.player.getX();
        double dz = point[1] - mc.player.getZ();
        double length = Math.hypot(dx, dz);
        if (length < 0.001) return;
        dx /= length;
        dz /= length;

        double yaw = Math.toRadians(mc.player.getYRot());
        float forward = (float) (-dx * Math.sin(yaw) + dz * Math.cos(yaw));
        float left = (float) (dx * Math.cos(yaw) + dz * Math.sin(yaw));
        mc.player.input.moveVector = new Vec2(left, forward);
    }

    public enum Mode {
        Motion, Input
    }
}
