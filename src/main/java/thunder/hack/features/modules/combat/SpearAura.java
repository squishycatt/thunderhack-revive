package thunder.hack.features.modules.combat;

import net.minecraft.core.component.DataComponents;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.ProjectileUtil;
import net.minecraft.world.item.component.PiercingWeapon;
import net.minecraft.world.level.ClipContext;
import thunder.hack.core.Managers;
import thunder.hack.setting.Setting;

/**
 * Spear equivalent of {@link MaceAura}. It shares the target lock, elytra launch,
 * return/dive flight and weapon equipment handling, but attacks with any spear.
 */
public final class SpearAura extends MaceAura {
    public final Setting<Boolean> groundStab = new Setting<>("GroundStab", false, v -> mode.is(Mode.Normal));
    public final Setting<Integer> stabDelay = new Setting<>("StabDelay", 20, 10, 40,
            v -> mode.is(Mode.Normal) && groundStab.getValue());
    private int nextStab;

    public SpearAura() {
        super("SpearAura");
    }

    @Override
    protected boolean isWeapon(ItemStack stack) {
        return stack.is(ItemTags.SPEARS) && stack.has(DataComponents.PIERCING_WEAPON);
    }

    @Override
    protected float minimumFall() {
        return 0.2f;
    }

    @Override
    protected boolean safeAttack(ItemStack weapon) {
        // The server pierces every entity on the ray, including friends behind the target.
        var hits = ProjectileUtil.getHitEntitiesAlong(mc.player, mc.player.getAttackRangeWith(weapon),
                entity -> PiercingWeapon.canHitEntity(mc.player, entity), ClipContext.Block.COLLIDER);
        return hits.right().stream().flatMap(java.util.Collection::stream).noneMatch(hit ->
                hit.getEntity() instanceof Player player && (Managers.FRIEND.isFriend(player)
                        || ignoreTeam.getValue() && mc.player.isAlliedTo(player) || !mc.player.canHarmPlayer(player)));
    }

    @Override
    protected double diveReleaseDistance() {
        return Math.max(2.4, Math.min(3.4, range.getValue() + 0.4));
    }

    @Override
    protected float defaultRange() {
        return 4.5f;
    }

    @Override
    protected float reach() {
        return Math.min(range.getValue(), 4.5f);
    }

    @Override
    protected int aimTicksRequired() {
        // The flight already holds the view on the target, so the server can accept the
        // stab immediately after the wings are dropped. A normal fall needs one aim tick.
        return flying() ? 1 : 2;
    }

    // Spears do not use the normal attack packet. The server handles STAB through
    // the piercing weapon component and raycasts every target the spear crosses.
    @Override
    protected void attackTarget(LivingEntity target) {
        var piercing = mc.player.getMainHandItem().get(DataComponents.PIERCING_WEAPON);
        if (mc.player.onGround()) nextStab = mc.player.tickCount + stabDelay.getValue();
        mc.gameMode.piercingAttack(piercing);
        mc.player.swing(InteractionHand.MAIN_HAND);
    }

    @Override
    protected boolean ready() {
        return !fullNullCheck() && mc.gameMode != null && mc.getConnection() != null && mc.gui.screen() == null
                && mc.player.isAlive() && !mc.player.isSpectator() && !mc.player.isUsingItem()
                && !mc.gameMode.isDestroying() && !mc.player.isPassenger() && !mc.player.isInLiquid()
                && (descending() && mc.player.fallDistance >= minFall.getValue()
                || mode.is(Mode.Normal) && groundStab.getValue() && mc.player.onGround()
                && mc.player.tickCount >= nextStab && mc.player.getAttackStrengthScale(0) >= 0.99f);
    }

    @Override public void onLogout() {
        nextStab = 0;
        super.onLogout();
    }

    @Override public void onDisable() {
        nextStab = 0;
        super.onDisable();
    }
}
