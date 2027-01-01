package thunder.hack.features.modules.combat;

import net.minecraft.core.component.DataComponents;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import thunder.hack.core.manager.client.ModuleManager;
import thunder.hack.features.modules.player.ElytraSwap;
import thunder.hack.utility.player.InteractionUtility;

import java.util.Comparator;

import static thunder.hack.features.modules.Module.mc;
import static thunder.hack.features.modules.client.ClientSettings.isRu;

final class MaceFlight {
    private enum Phase { Idle, Jump, Boost, Climb, Dive, Fall, Landing, Cancelled }

    private final MaceAura aura;
    private final MaceGear gear = new MaceGear();
    private Phase phase = Phase.Idle;
    private LivingEntity target;
    private int ticks, cooldown;
    private double apex;
    private float yaw, pitch;
    private String reason;

    MaceFlight(MaceAura aura) {
        this.aura = aura;
    }

    boolean active() {
        return phase != Phase.Idle;
    }

    boolean canAttack() {
        return phase == Phase.Idle || phase == Phase.Fall;
    }

    LivingEntity target() {
        return target;
    }

    String status() {
        if (active()) return phase.name();
        if (cooldown > 0) return "Wait " + (cooldown + 19) / 20 + "s";
        return reason == null ? "Elytra" : reason;
    }

    void reset(boolean restore) {
        if (restore && mc.player != null && mc.player.isAlive()) {
            if (active() && phase != Phase.Cancelled) restoreView();
            // Never strip a gliding player of their wings on module disable.
            if (mc.player.onGround() || mc.player.isInLiquid()) gear.restore();
        }
        gear.clear();
        phase = Phase.Idle;
        target = null;
        cooldown = 0;
        reason = null;
    }

    private void enter(Phase next) {
        phase = next;
        ticks = 0;
    }

    private void restoreView() {
        mc.player.setYRot(yaw);
        mc.player.setXRot(pitch);
    }

    private void cancel() {
        restoreView();
        target = null;
        enter(Phase.Cancelled);
    }

    void onHit() {
        if (phase == Phase.Fall) enter(Phase.Landing);
    }

    void tick() {
        var p = mc.player;
        if (p == null || mc.level == null || mc.gameMode == null || mc.getConnection() == null
                || !p.isAlive() || target != null && target.level() != mc.level) {
            reset(false);
            return;
        }
        if (!active()) {
            if (!aura.mode.is(MaceAura.Mode.Elytra)) {
                cooldown = 0;
                reason = null;
            } else if (cooldown > 0) cooldown--;
            else if (p.tickCount % 4 == 0) launch();
            return;
        }

        ticks++;
        if (p.onGround() || p.isInLiquid()) {
            if (gear.active() && !gear.restore() && gear.active()) return;
            if (phase != Phase.Cancelled) restoreView();
            target = null;
            enter(Phase.Idle);
            cooldown = aura.delay.getValue();
            if (!aura.repeat.getValue() && aura.mode.is(MaceAura.Mode.Elytra)) aura.disable();
            return;
        }
        if (phase == Phase.Cancelled || phase == Phase.Landing) return;
        if (!aura.mode.is(MaceAura.Mode.Elytra) || interrupted() || !aura.valid(target)
                || p.distanceToSqr(target) > 40 * 40 || ticks > 45
                || phase != Phase.Fall && !p.getItemBySlot(EquipmentSlot.CHEST).is(Items.ELYTRA)) {
            cancel();
            return;
        }

        switch (phase) {
            case Jump -> {
                if (p.getDeltaMovement().y > 0.1) return;
                if (!p.isFallFlying() && p.tryToStartFallFlying()) {
                    p.connection.send(new ServerboundPlayerCommandPacket(p, ServerboundPlayerCommandPacket.Action.START_FALL_FLYING));
                }
                if (p.isFallFlying()) {
                    enter(Phase.Boost);
                    climb();
                }
            }
            case Boost -> {
                if (ticks > 3) cancel();
            }
            case Climb -> {
                if (!p.isFallFlying() || ticks > 8 && p.getDeltaMovement().y <= 0) cancel();
                else if (p.getY() >= apex) {
                    enter(Phase.Dive);
                    dive();
                } else climb();
            }
            case Dive -> dive();
            default -> { }
        }
    }

    private boolean interrupted() {
        var p = mc.player;
        return mc.gui.screen() != null || p.isShiftKeyDown() || p.isPassenger() || p.isSpectator()
                || p.isUsingItem() || mc.gameMode.isDestroying() || p.getAbilities().flying || p.onClimbable()
                || p.hasEffect(MobEffects.LEVITATION) || p.hasEffect(MobEffects.SLOW_FALLING)
                || p.getHealth() + p.getAbsorptionAmount() < aura.minHealth.getValue()
                || p.containerMenu != p.inventoryMenu || !p.inventoryMenu.getCarried().isEmpty();
    }

    private void launch() {
        var p = mc.player;
        if (aura.busy() || !p.onGround() || p.isInLiquid() || interrupted() || ElytraSwap.swapping) return;
        reason = null;
        boolean incompatibleNoFall = ModuleManager.noFall.isEnabled() && !ModuleManager.noFall.usesItems()
                && !ModuleManager.noFall.mode.is(thunder.hack.features.modules.movement.NoFall.Mode.Packet);
        if (ModuleManager.elytraPlus.isEnabled() || ModuleManager.elytraRecast.isEnabled() || incompatibleNoFall) {
            reason = incompatibleNoFall ? "NoFall" : "Elytra+ / Recast";
            return;
        }
        if (aura.maceSlot() < 0) {
            reason = aura instanceof SpearAura ? (isRu() ? "Нет копья" : "No spear") : (isRu() ? "Нет булавы" : "No mace");
            return;
        }
        if (rocketSlot() == -1) {
            reason = isRu() ? "Нет ракет без звёзд" : "No plain rockets";
            return;
        }

        double range = aura.flightRange.getValue();
        LivingEntity preferred = aura.lockTarget.getValue() ? aura.preferredTarget() : null;
        var candidates = mc.level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(range, 4, range),
                entity -> p.distanceToSqr(entity) <= range * range && aura.valid(entity)
                        && InteractionUtility.isVecInFOV(entity.position(), aura.fov.getValue()));
        candidates.sort(Comparator.comparingDouble(entity -> entity == preferred ? -1 : aura.score(entity, p.distanceToSqr(entity))));
        LivingEntity best = null;
        for (int i = 0; i < Math.min(candidates.size(), 8); i++) {
            LivingEntity candidate = candidates.get(i);
            if (!p.hasLineOfSight(candidate)) continue;
            apex = Math.max(p.getY(), candidate.getY()) + aura.height.getValue();
            if (aura.minFall.getValue() + 3 > apex - candidate.getY()) {
                reason = "MinFallDistance";
                continue;
            }
            if (!clearPath(candidate)) {
                reason = isRu() ? "Препятствие" : "Obstructed";
                continue;
            }
            best = candidate;
            break;
        }
        if (best == null) return;
        if (!gear.equip()) {
            reason = isRu() ? "Проверь элитры и слот" : "Check wings / slot";
            return;
        }
        reason = null;
        aura.lock(best);
        target = best;
        yaw = p.getYRot();
        pitch = p.getXRot();
        enter(Phase.Jump);
        p.setSprinting(false);
        p.jumpFromGround();
    }

    private boolean clearPath(LivingEntity candidate) {
        // Check the two vertical corridors plus the actual diagonal climb. A single
        // enclosing box also catches unrelated walls and the ground on uphill shots.
        var start = mc.player.getBoundingBox().move(0, 0.05, 0);
        var end = candidate.getBoundingBox().move(0, 0.05, 0);
        if (!clear(start.expandTowards(0, 3, 0)) || !clear(end.expandTowards(0, apex + 3 - end.minY, 0))) return false;
        Vec3 delta = new Vec3(candidate.getX() - mc.player.getX(), apex - mc.player.getY(), candidate.getZ() - mc.player.getZ());
        Vec3 step = delta.scale(1.0 / 6);
        for (int i = 0; i < 6; i++) {
            AABB section = start.move(step.scale(i)).expandTowards(step).expandTowards(0, 3, 0);
            if (!clear(section)) return false;
        }
        return true;
    }

    private boolean clear(AABB box) {
        return !mc.level.getBlockCollisions(mc.player, box).iterator().hasNext();
    }

    static boolean rocket(ItemStack stack) {
        if (!stack.is(Items.FIREWORK_ROCKET) || mc.player.getCooldowns().isOnCooldown(stack)) return false;
        var fireworks = stack.get(DataComponents.FIREWORKS);
        return fireworks == null || fireworks.explosions().isEmpty();
    }

    private int rocketSlot() {
        if (rocket(mc.player.getOffhandItem())) return -2;
        for (int i = 0; i < 36; i++) if (rocket(mc.player.getInventory().getItem(i))) return i;
        return -1;
    }

    // Use the rocket only after the client has sent the takeoff rotation.
    void afterSync() {
        if (phase != Phase.Boost || mc.player == null || mc.gameMode == null || mc.level == null) return;
        int slot = rocketSlot();
        if (slot == -1 || !mc.player.isFallFlying() || interrupted()) {
            cancel();
            return;
        }
        int previous = mc.player.getInventory().getSelectedSlot();
        InteractionHand hand = slot == -2 ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND;
        try {
            if (slot >= 0) MaceAura.select(slot, previous);
            if (rocket(mc.player.getItemInHand(hand)) && mc.gameMode.useItem(mc.player, hand).consumesAction()) {
                mc.player.swing(hand);
                enter(Phase.Climb);
            } else cancel();
        } finally {
            if (slot >= 0) MaceAura.restoreSlot(slot, previous);
        }
    }

    private Vec3 offset(double ticksAhead) {
        Vec3 velocity = new Vec3(target.getX() - target.xo, 0, target.getZ() - target.zo);
        if (velocity.horizontalDistanceSqr() > 1) velocity = Vec3.ZERO;
        return target.position().subtract(mc.player.position()).multiply(1, 0, 1)
                .add(velocity.scale(Math.min(aura.prediction.getValue(), ticksAhead)));
    }

    private void steer(Vec3 direction, double pitch) {
        if (direction.horizontalDistanceSqr() > 1e-5)
            mc.player.setYRot((float) Math.toDegrees(Math.atan2(-direction.x, direction.z)));
        mc.player.setXRot((float) pitch);
    }

    private void climb() {
        Vec3 delta = offset(8);
        steer(delta, -Math.toDegrees(Math.atan2(Math.max(4, apex - mc.player.getY() + 5), delta.horizontalDistance())));
    }

    private void dive() {
        var p = mc.player;
        double height = p.getY() - target.getY();
        if (!p.isFallFlying() || height < 4 || p.horizontalCollision || aura.maceSlot() < 0) {
            cancel();
            return;
        }
        Vec3 velocity = p.getDeltaMovement();
        double remaining = Math.max(2, (height - 1) / 1.5);
        Vec3 delta = offset(remaining);
        // FireworkRocketEntity blends half the previous velocity with 0.85 times the look vector.
        Vec3 look = delta.scale(1 / remaining).subtract(velocity.multiply(0.5, 0, 0)).scale(1 / 0.85);
        steer(look, Math.toDegrees(Math.acos(Math.min(0.8, look.horizontalDistance()))));

        // A gliding hit cannot be a mace smash. Only release the wings on a clear descent
        // with enough space for the server to accumulate real fall distance before contact.
        double dropHeight = Math.max(8, aura.minFall.getValue() + 3);
        if (height > dropHeight || velocity.y > -0.65) return;
        double fallingTicks = Math.max(1, (height - 1.5) / -velocity.y);
        double drag = (1 - Math.pow(0.91, fallingTicks)) / 0.09;
        Vec3 miss = offset(fallingTicks).subtract(velocity.multiply(drag, 0, drag));
        if (miss.horizontalDistance() > aura.diveReleaseDistance()) return;
        var feet = p.getBoundingBox();
        if (!clear(new AABB(feet.minX, target.getY() + 0.1, feet.minZ, feet.maxX, feet.maxY, feet.maxZ)
                .minmax(target.getBoundingBox().move(0, 0.1, 0))) || !gear.dropWings()) {
            cancel();
            return;
        }
        p.stopFallFlying();
        enter(Phase.Fall);
    }
}
