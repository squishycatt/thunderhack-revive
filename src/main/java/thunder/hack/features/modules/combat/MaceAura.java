package thunder.hack.features.modules.combat;

import meteordevelopment.orbit.EventHandler;
import meteordevelopment.orbit.EventPriority;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.MaceItem;
import net.minecraft.world.phys.Vec3;
import thunder.hack.core.Managers;
import thunder.hack.core.manager.client.ModuleManager;
import thunder.hack.core.manager.player.PlayerManager;
import thunder.hack.events.impl.EventPostSync;
import thunder.hack.events.impl.EventSync;
import thunder.hack.features.modules.Module;
import thunder.hack.setting.Setting;
import thunder.hack.utility.player.InteractionUtility;
import thunder.hack.utility.player.InventoryUtility;

public class MaceAura extends Module {
    public enum Mode { Normal, Elytra }
    public final Setting<Mode> mode = new Setting<>("Mode", Mode.Elytra);
    public final Setting<Float> flightRange = new Setting<>("FlightRange", 10f, 3f, 16f, v -> mode.is(Mode.Elytra));
    public final Setting<Integer> height = new Setting<>("Height", 12, 8, 18, v -> mode.is(Mode.Elytra));
    public final Setting<Integer> prediction = new Setting<>("Prediction", 4, 0, 8, v -> mode.is(Mode.Elytra));
    public final Setting<Float> minHealth = new Setting<>("MinHealth", 12f, 1f, 20f, v -> mode.is(Mode.Elytra));
    public final Setting<Boolean> repeat = new Setting<>("Repeat", true, v -> mode.is(Mode.Elytra));
    public final Setting<Integer> delay = new Setting<>("DelayTicks", 100, 25, 300, v -> mode.is(Mode.Elytra) && repeat.getValue());
    public final Setting<Float> range = new Setting<>("Range", defaultRange(), 1f, 4.5f);
    public final Setting<Float> minFall = new Setting<>("MinFallDistance", MaceItem.SMASH_ATTACK_FALL_THRESHOLD,
            MaceItem.SMASH_ATTACK_FALL_THRESHOLD, 20f);
    public final Setting<Integer> fov = new Setting<>("FOV", 180, 1, 180);
    public final Setting<Boolean> rotate = new Setting<>("Rotate", true, v -> mode.is(Mode.Normal));
    public final Setting<Boolean> autoSwitch = new Setting<>("AutoSwitch", true);
    public final Setting<Boolean> switchBack = new Setting<>("SwitchBack", true, v -> autoSwitch.getValue());
    public final Setting<Boolean> players = new Setting<>("Players", true);
    public final Setting<Boolean> mobs = new Setting<>("Mobs", false);
    public final Setting<Boolean> ignoreTeam = new Setting<>("IgnoreTeam", true);
    public final Setting<Boolean> ignoreInvisible = new Setting<>("IgnoreInvisible", true);
    public final Setting<Boolean> lockTarget = new Setting<>("LockTarget", true);
    public final Setting<Integer> lockTimeout = new Setting<>("LockTimeout", 80, 20, 300, v -> lockTarget.getValue());

    private final MaceFlight flight = new MaceFlight(this);
    private LivingEntity pending, lastTarget;
    private LivingEntity lockedTarget;
    private LivingEntity aimedTarget;
    private int aimedTicks;
    private int lockTick;
    private int lastHitTick;
    private boolean struck;

    public MaceAura() {
        this("MaceAura");
    }

    protected MaceAura(String name) {
        super(name, Category.COMBAT);
    }

    protected boolean descending() {
        return !mc.player.onGround() && mc.player.getDeltaMovement().y < 0 && !mc.player.isPassenger()
                && !mc.player.getAbilities().flying && !mc.player.isFallFlying() && !mc.player.isInLiquid()
                && !mc.player.onClimbable();
    }

    protected boolean ready() {
        return !fullNullCheck() && mc.gameMode != null && mc.getConnection() != null && mc.gui.screen() == null
                && mc.player.isAlive() && !mc.player.isSpectator() && !mc.player.isUsingItem()
                && !mc.gameMode.isDestroying() && descending() && MaceItem.canSmashAttack(mc.player)
                && mc.player.fallDistance >= minFall.getValue();
    }

    int maceSlot() {
        var inv = mc.player.getInventory();
        if (usable(inv.getSelectedSlot())) return inv.getSelectedSlot();
        if (!autoSwitch.getValue()) return -1;
        for (int i = 0; i < (canSwap() ? 36 : 9); i++) if (usable(i)) return i;
        return -1;
    }

    protected boolean usable(int slot) {
        ItemStack weapon = mc.player.getInventory().getItem(slot);
        return isWeapon(weapon) && !mc.player.cannotAttackWithItem(weapon, 0)
                && !mc.player.getCooldowns().isOnCooldown(weapon);
    }

    protected boolean isWeapon(ItemStack stack) {
        return stack.is(Items.MACE);
    }

    protected double diveReleaseDistance() {
        return Math.min(1.9, range.getValue() * 0.7);
    }

    protected float defaultRange() {
        return 3f;
    }

    protected void attackTarget(LivingEntity target) {
        mc.gameMode.attack(mc.player, target);
        mc.player.swing(InteractionHand.MAIN_HAND);
    }

    // Spears raycast from the server's head yaw, which trails the freshly sent rotation by a tick.
    protected int aimTicksRequired() {
        return 1;
    }

    private boolean canSwap() {
        return mc.player.containerMenu == mc.player.inventoryMenu && mc.player.inventoryMenu.getCarried().isEmpty();
    }

    // Main inventory slots 9..35 share their indices with the player's inventory menu.
    static void select(int slot, int previous) {
        if (slot >= 9) clickSlot(slot, previous, ContainerInput.SWAP);
        else if (slot != previous) InventoryUtility.switchTo(slot);
    }

    static void restoreSlot(int slot, int previous) {
        if (mc.player == null || mc.gameMode == null || slot == previous) return;
        if (slot >= 9) {
            if (mc.player.containerMenu == mc.player.inventoryMenu) clickSlot(slot, previous, ContainerInput.SWAP);
        } else if (mc.player.getInventory().getSelectedSlot() == slot) InventoryUtility.switchTo(previous);
    }

    @Override public void onUpdate() {
        flight.tick();
        maintainLock();
    }

    public boolean flying() {
        return isEnabled() && flight.active();
    }

    @Override public String getDisplayInfo() {
        return mode.is(Mode.Elytra) || flight.active() ? flight.status() : null;
    }

    boolean valid(LivingEntity entity) {
        if (entity == mc.player || !entity.isAlive() || entity.isRemoved() || entity.isSpectator()
                || !entity.isAttackable() || !entity.isPickable() || entity.isInvulnerable()
                || ignoreInvisible.getValue() && entity.isInvisible()
                || ignoreTeam.getValue() && mc.player.isAlliedTo(entity)) return false;
        if (entity instanceof Player player) {
            return players.getValue() && !player.isCreative() && mc.player.canHarmPlayer(player)
                    && !Managers.FRIEND.isFriend(player)
                    && !(ModuleManager.antiBot.isEnabled() && AntiBot.bots.contains(player));
        }
        return mobs.getValue() && entity instanceof Enemy;
    }

    LivingEntity preferredTarget() {
        return lockedTarget != null && valid(lockedTarget) ? lockedTarget : null;
    }

    void lock(LivingEntity target) {
        if (target == null || !valid(target)) return;
        lockedTarget = target;
        lockTick = mc.player.tickCount;
    }

    private void maintainLock() {
        if (!lockTarget.getValue()) {
            lockedTarget = null;
            return;
        }
        if (lockedTarget == null) return;
        if (!valid(lockedTarget)) {
            lockedTarget = null;
            return;
        }
        double max = mode.is(Mode.Elytra) ? flightRange.getValue() + 2.0 : range.getValue() + 1.0;
        if (flight.active() || mc.player.distanceToSqr(lockedTarget) <= max * max)
            lockTick = mc.player.tickCount;
        else if (mc.player.tickCount - lockTick > lockTimeout.getValue())
            lockedTarget = null;
    }

    // Leave ordinary combat alone unless this fall can produce a smash on its target.
    public boolean takesPriority(Entity target) {
        return flying() || isEnabled() && target instanceof LivingEntity living && ready() && valid(living)
                && maceSlot() >= 0 && (struck || aim(living, reach()) != null);
    }

    protected float reach() {
        return (float) Math.min(range.getValue(), mc.player.entityInteractionRange());
    }

    private float[] aim(LivingEntity entity, float reach) {
        if (!flight.active() && !InteractionUtility.isVecInFOV(entity.position(), fov.getValue())) return null;
        float yaw = mc.player.getYRot(), pitch = mc.player.getXRot();
        if (Managers.PLAYER.getRtxTarget(yaw, pitch, reach, false) == entity) return new float[]{yaw, pitch};
        if (!rotate.getValue() && !flight.active()) return null;

        var box = entity.getBoundingBox();
        Vec3 eyes = mc.player.getEyePosition();
        Vec3 near = new Vec3(Mth.clamp(eyes.x, box.minX, box.maxX),
                Mth.clamp(eyes.y, box.minY, box.maxY), Mth.clamp(eyes.z, box.minZ, box.maxZ));
        // A ledge can obscure the nearest corner while leaving the head or torso exposed.
        for (Vec3 point : new Vec3[]{near.lerp(box.getCenter(), 0.05), entity.getEyePosition(), box.getCenter()}) {
            float[] angles = PlayerManager.calcAngle(point);
            if (Managers.PLAYER.getRtxTarget(angles[0], angles[1], reach, false) == entity) return angles;
        }
        return null;
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onSync(EventSync event) {
        pending = null;
        if (lastTarget != null && !recentHit()) lastTarget = null;
        if (fullNullCheck()) return;
        if (!descending() || mc.player.fallDistance == 0) struck = false;
        if (event.isCancelled() || struck || !ready() || !flight.canAttack()) return;
        int slot = maceSlot();
        if (slot < 0) return;
        ItemStack mace = mc.player.getInventory().getItem(slot);

        float distance = reach();
        double best = distance * distance;
        float[] rotation = null;
        Vec3 eyes = mc.player.getEyePosition();
        if (lockTarget.getValue() && lockedTarget != null) {
            if (mc.player.tickCount - lockTick > lockTimeout.getValue() || !valid(lockedTarget)) {
                lockedTarget = null;
            } else {
                if (mc.player.distanceToSqr(lockedTarget) <= (distance + 1.0f) * (distance + 1.0f)
                        && mc.player.isWithinAttackRange(mace, lockedTarget.getBoundingBox(), 0)) {
                    float[] angles = aim(lockedTarget, distance);
                    if (angles != null) {
                        pending = lockedTarget;
                        rotation = angles;
                        lockTick = mc.player.tickCount;
                    }
                }
                if (pending == null) return;
            }
        }
        if (pending != null) {
            if (rotation != null && (rotate.getValue() || flight.active())) {
                mc.player.setYRot(rotation[0]);
                mc.player.setXRot(rotation[1]);
            }
            return;
        }

        for (LivingEntity entity : mc.level.getEntitiesOfClass(LivingEntity.class, mc.player.getBoundingBox().inflate(distance))) {
            if (flight.active() && entity != flight.target()) continue;
            double squared = entity.getBoundingBox().distanceToSqr(eyes);
            if (squared >= best || !valid(entity) || !mc.player.isWithinAttackRange(mace, entity.getBoundingBox(), 0)) continue;
            float[] angles = aim(entity, distance);
            if (angles == null) continue;
            pending = entity;
            rotation = angles;
            best = squared;
        }

        if (pending != null) {
            lockedTarget = pending;
            lockTick = mc.player.tickCount;
        }

        if (rotation != null && (rotate.getValue() || flight.active())) {
            mc.player.setYRot(rotation[0]);
            mc.player.setXRot(rotation[1]);
        }
    }

    // The server must see the movement that crossed the smash threshold before receiving the attack.
    @EventHandler(priority = EventPriority.HIGH)
    public void onPostSync(EventPostSync event) {
        if (!event.isCancelled()) flight.afterSync();
        LivingEntity target = pending;
        pending = null;
        if (target == null) {
            aimedTarget = null;
            aimedTicks = 0;
            return;
        }
        if (event.isCancelled() || !ready() || !valid(target)
                || Managers.PLAYER.getRtxTarget(mc.player.getYRot(), mc.player.getXRot(), reach(), false) != target) return;
        if (aimedTarget != target) {
            aimedTarget = target;
            aimedTicks = 0;
        }
        aimedTicks++;
        if (aimedTicks < aimTicksRequired()) return;
        int slot = maceSlot();
        if (slot < 0) return;
        int previous = mc.player.getInventory().getSelectedSlot();
        boolean cancelCrit = Criticals.cancelCrit;
        try {
            select(slot, previous);
            if (!isWeapon(mc.player.getMainHandItem())) return;
            Criticals.cancelCrit = true;
            attackTarget(target);
            struck = true;
            flight.onHit();
            lastTarget = target;
            lockedTarget = target;
            lockTick = mc.player.tickCount;
            lastHitTick = mc.player.tickCount;
            aimedTarget = null;
            aimedTicks = 0;
        } finally {
            Criticals.cancelCrit = cancelCrit;
            if (switchBack.getValue()) restoreSlot(slot, previous);
        }
    }

    private boolean recentHit() {
        return lastTarget != null && isEnabled() && !fullNullCheck() && lastTarget.level() == mc.level
                && lastTarget.isAlive() && mc.player.tickCount - lastHitTick < 20;
    }

    public LivingEntity getTarget() {
        if (flying() && flight.target() != null) return flight.target();
        if (lockTarget.getValue() && lockedTarget != null && valid(lockedTarget)) return lockedTarget;
        return recentHit() ? lastTarget : null;
    }

    @Override public void onDisable() {
        flight.reset(true);
        pending = lastTarget = lockedTarget = null;
        aimedTarget = null;
        aimedTicks = 0;
        struck = false;
    }

    @Override public void onLogout() {
        flight.reset(false);
        pending = lastTarget = lockedTarget = null;
        aimedTarget = null;
        aimedTicks = 0;
        struck = false;
    }

    @Override public void onUnload() {
        onDisable();
    }
}
