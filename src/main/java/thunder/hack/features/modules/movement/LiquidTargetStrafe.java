package thunder.hack.features.modules.movement;

import meteordevelopment.orbit.EventHandler;
import net.minecraft.world.entity.Entity;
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
    }

    private Entity findTarget() {
        if (ModuleManager.liquidAura.isEnabled() && LiquidAura.target != null)
            return LiquidAura.target;
        if (ModuleManager.aura.isEnabled() && Aura.target != null)
            return Aura.target;
        return Managers.COMBAT.getNearestTarget(range.getValue());
    }

    private boolean canStrafe() {
        if (mc.player.isShiftKeyDown() || mc.player.isInLava() || mc.player.isUnderWater()) return false;
        if (ModuleManager.scaffold.isEnabled()) return false;
        if (onlySpeed.getValue() && !ModuleManager.speed.isEnabled()) return false;
        if (onlyOnGround.getValue() && !mc.player.onGround()) return false;
        return !mc.player.getAbilities().flying;
    }

    private double[] strafePoint(double moveSpeed) {
        double distance = Math.sqrt(mc.player.distanceToSqr(target));
        if (distance < 0.01) return new double[]{mc.player.getX(), mc.player.getZ()};
        double angular = moveSpeed / Math.max(distance, 0.05);
        double wrap = Math.atan2(mc.player.getZ() - target.getZ(), mc.player.getX() - target.getX());
        wrap += direction ? angular : -angular;
        double x = target.getX() + radius.getValue() * Math.cos(wrap);
        double z = target.getZ() + radius.getValue() * Math.sin(wrap);
        return new double[]{x, z};
    }

    private double angleTo(double x, double z) {
        return Math.toDegrees(Math.atan2(z - mc.player.getZ(), x - mc.player.getX())) - 90.0;
    }

    @EventHandler
    public void onMove(EventMove event) {
        if (mode.getValue() != Mode.Motion || target == null || !canStrafe() || !MovementUtility.isMoving()) return;

        double moveSpeed = Math.hypot(mc.player.getDeltaMovement().x, mc.player.getDeltaMovement().z);
        if (moveSpeed <= 0.0) return;
        double[] point = strafePoint(moveSpeed);
        double angle = angleTo(point[0], point[1]);
        event.setX(moveSpeed * -Math.sin(Math.toRadians(angle)));
        event.setZ(moveSpeed * Math.cos(Math.toRadians(angle)));
        event.cancel();
    }

    @EventHandler
    public void onKeyboardInput(EventKeyboardInput event) {
        if (mode.getValue() != Mode.Input || target == null || !canStrafe() || !MovementUtility.isMoving()) return;

        double[] point = strafePoint(speed.getValue());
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
