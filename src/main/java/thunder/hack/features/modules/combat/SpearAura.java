package thunder.hack.features.modules.combat;

import net.minecraft.core.component.DataComponents;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/**
 * Spear equivalent of {@link MaceAura}. It shares the target lock, elytra launch,
 * return/dive flight and weapon equipment handling, but attacks with any spear.
 */
public final class SpearAura extends MaceAura {
    public SpearAura() {
        super("SpearAura");
    }

    @Override
    protected boolean isWeapon(ItemStack stack) {
        return stack.is(ItemTags.SPEARS);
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
        if (piercing == null) {
            super.attackTarget(target);
            return;
        }
        mc.gameMode.piercingAttack(piercing);
        mc.player.swing(InteractionHand.MAIN_HAND);
    }

    @Override
    protected boolean ready() {
        return !fullNullCheck() && mc.gameMode != null && mc.getConnection() != null && mc.gui.screen() == null
                && mc.player.isAlive() && !mc.player.isSpectator() && !mc.player.isUsingItem()
                && !mc.gameMode.isDestroying() && descending()
                && mc.player.fallDistance > 0.2f && maceSlot() >= 0;
    }
}
