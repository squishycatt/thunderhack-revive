package thunder.hack.features.modules.combat;

import meteordevelopment.orbit.EventHandler;
import meteordevelopment.orbit.EventPriority;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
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

public final class MaceAura extends Module {
    public final Setting<Float> range = new Setting<>("Range", 3f, 1f, 4.5f);
    public final Setting<Float> minFall = new Setting<>("MinFallDistance", MaceItem.SMASH_ATTACK_FALL_THRESHOLD,
            MaceItem.SMASH_ATTACK_FALL_THRESHOLD, 20f);
    public final Setting<Integer> fov = new Setting<>("FOV", 180, 1, 180);
    public final Setting<Boolean> rotate = new Setting<>("Rotate", true);
    public final Setting<Boolean> autoSwitch = new Setting<>("AutoSwitch", true);
    public final Setting<Boolean> switchBack = new Setting<>("SwitchBack", true, v -> autoSwitch.getValue());
    public final Setting<Boolean> players = new Setting<>("Players", true);
    public final Setting<Boolean> mobs = new Setting<>("Mobs", false);
    public final Setting<Boolean> ignoreTeam = new Setting<>("IgnoreTeam", true);
    public final Setting<Boolean> ignoreInvisible = new Setting<>("IgnoreInvisible", true);

    private LivingEntity pending, lastTarget;
    private int lastHitTick;
    private boolean struck;

    public MaceAura() {
        super("MaceAura", Category.COMBAT);
    }

    private boolean descending() {
        return !mc.player.onGround() && mc.player.getDeltaMovement().y < 0 && !mc.player.isPassenger()
                && !mc.player.getAbilities().flying && !mc.player.isFallFlying() && !mc.player.isInLiquid()
                && !mc.player.onClimbable();
    }

    private boolean ready() {
        return !fullNullCheck() && mc.gameMode != null && mc.getConnection() != null && mc.gui.screen() == null
                && mc.player.isAlive() && !mc.player.isSpectator() && !mc.player.isUsingItem()
                && !mc.gameMode.isDestroying() && descending() && MaceItem.canSmashAttack(mc.player)
                && mc.player.fallDistance >= minFall.getValue();
    }

    private int maceSlot() {
        int slot = mc.player.getInventory().getSelectedSlot();
        if (!mc.player.getMainHandItem().is(Items.MACE)) {
            if (!autoSwitch.getValue()) return -1;
            slot = InventoryUtility.findItemInHotBar(Items.MACE).slot();
            if (slot < 0) return -1;
        }
        ItemStack mace = mc.player.getInventory().getItem(slot);
        return mc.player.cannotAttackWithItem(mace, 0) || mc.player.getCooldowns().isOnCooldown(mace) ? -1 : slot;
    }

    private boolean valid(LivingEntity entity) {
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

    // Leave ordinary combat alone unless this fall can produce a smash on its target.
    boolean takesPriority(Entity target) {
        return isEnabled() && target instanceof LivingEntity living && ready() && valid(living)
                && maceSlot() >= 0 && (struck || aim(living, reach()) != null);
    }

    private float reach() {
        return (float) Math.min(range.getValue(), mc.player.entityInteractionRange());
    }

    private float[] aim(LivingEntity entity, float reach) {
        if (!InteractionUtility.isVecInFOV(entity.position(), fov.getValue())) return null;
        float yaw = mc.player.getYRot(), pitch = mc.player.getXRot();
        if (rotate.getValue()) {
            // Aim just inside the nearest face. The feet can still be out of range when the head is reachable.
            var box = entity.getBoundingBox();
            Vec3 eyes = mc.player.getEyePosition();
            Vec3 near = new Vec3(Mth.clamp(eyes.x, box.minX, box.maxX),
                    Mth.clamp(eyes.y, box.minY, box.maxY), Mth.clamp(eyes.z, box.minZ, box.maxZ));
            float[] angles = PlayerManager.calcAngle(near.lerp(box.getCenter(), 0.05));
            yaw = angles[0];
            pitch = angles[1];
        }
        return Managers.PLAYER.getRtxTarget(yaw, pitch, reach, false) == entity ? new float[]{yaw, pitch} : null;
    }

    @EventHandler(priority = EventPriority.LOW)
    public void onSync(EventSync event) {
        pending = null;
        if (lastTarget != null && getTarget() == null) lastTarget = null;
        if (fullNullCheck()) return;
        if (!descending() || mc.player.fallDistance == 0) struck = false;
        if (event.isCancelled() || struck || !ready()) return;
        int slot = maceSlot();
        if (slot < 0) return;
        ItemStack mace = mc.player.getInventory().getItem(slot);

        float distance = reach();
        double best = distance * distance;
        float[] rotation = null;
        Vec3 eyes = mc.player.getEyePosition();
        for (LivingEntity entity : mc.level.getEntitiesOfClass(LivingEntity.class, mc.player.getBoundingBox().inflate(distance))) {
            double squared = entity.getBoundingBox().distanceToSqr(eyes);
            if (squared >= best || !valid(entity) || !mc.player.isWithinAttackRange(mace, entity.getBoundingBox(), 0)) continue;
            float[] angles = aim(entity, distance);
            if (angles == null) continue;
            pending = entity;
            rotation = angles;
            best = squared;
        }

        if (rotation != null && rotate.getValue()) {
            mc.player.setYRot(rotation[0]);
            mc.player.setXRot(rotation[1]);
        }
    }

    // The server must see the movement that crossed the smash threshold before receiving the attack.
    @EventHandler(priority = EventPriority.HIGH)
    public void onPostSync(EventPostSync event) {
        LivingEntity target = pending;
        pending = null;
        if (target == null || event.isCancelled() || !ready() || !valid(target)
                || Managers.PLAYER.getRtxTarget(mc.player.getYRot(), mc.player.getXRot(), reach(), false) != target) return;
        int slot = maceSlot();
        if (slot < 0) return;
        int previous = mc.player.getInventory().getSelectedSlot();
        boolean cancelCrit = Criticals.cancelCrit;
        try {
            if (slot != previous) InventoryUtility.switchTo(slot);
            if (!mc.player.getMainHandItem().is(Items.MACE)) return;
            Criticals.cancelCrit = true;
            mc.gameMode.attack(mc.player, target);
            mc.player.swing(InteractionHand.MAIN_HAND);
            struck = true;
            lastTarget = target;
            lastHitTick = mc.player.tickCount;
        } finally {
            Criticals.cancelCrit = cancelCrit;
            if (slot != previous && switchBack.getValue() && mc.player != null && mc.gameMode != null
                    && mc.player.getInventory().getSelectedSlot() == slot) InventoryUtility.switchTo(previous);
        }
    }

    public LivingEntity getTarget() {
        return lastTarget != null && isEnabled() && !fullNullCheck() && lastTarget.level() == mc.level
                && lastTarget.isAlive() && mc.player.tickCount - lastHitTick < 20 ? lastTarget : null;
    }

    @Override public void onDisable() {
        pending = lastTarget = null;
        struck = false;
    }

    @Override public void onLogout() {
        onDisable();
    }

    @Override public void onUnload() {
        onDisable();
    }
}
