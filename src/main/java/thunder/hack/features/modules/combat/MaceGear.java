package thunder.hack.features.modules.combat;

import net.minecraft.core.component.DataComponents;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.EnchantmentEffectComponents;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

import static thunder.hack.features.modules.Module.clickSlot;
import static thunder.hack.features.modules.Module.mc;

final class MaceGear {
    private static final int CHEST = InventoryMenu.ARMOR_SLOT_START + 1;
    private record Swap(InventoryMenu menu, int slot, ItemStack worn, ItemStack stored) {}
    private Swap swap;

    boolean active() {
        return swap != null;
    }

    void clear() {
        swap = null;
    }

    private boolean ready() {
        return mc.player != null && mc.player.isAlive() && !mc.player.isSpectator()
                && mc.gameMode != null && mc.getConnection() != null && !mc.player.isUsingItem()
                && mc.player.containerMenu == mc.player.inventoryMenu
                && mc.player.inventoryMenu.getCarried().isEmpty();
    }

    private boolean usable(ItemStack stack) {
        return stack.is(Items.ELYTRA) && LivingEntity.canGlideUsing(stack, EquipmentSlot.CHEST)
                && (mc.player.isCreative() || !EnchantmentHelper.has(stack, EnchantmentEffectComponents.PREVENT_ARMOR_CHANGE));
    }

    private int findSlot(boolean empty) {
        // Menu indices 36..44 are the hotbar. Prefer a single number-key swap.
        for (int i = 0; i < InventoryMenu.INV_SLOT_END; i++) {
            int slot = i < InventoryMenu.INV_SLOT_START ? InventoryMenu.USE_ROW_SLOT_START + i : i;
            ItemStack stack = mc.player.inventoryMenu.getSlot(slot).getItem();
            if (empty ? stack.isEmpty() : usable(stack)) return slot;
        }
        return -1;
    }

    boolean equip() {
        if (!ready()) return false;
        if (active() && !owned()) return false;
        ItemStack chest = mc.player.getItemBySlot(EquipmentSlot.CHEST);
        if (chest.is(Items.ELYTRA)) return usable(chest) && (active() || findSlot(true) >= 0);
        if (active()) return restore() && usable(mc.player.getItemBySlot(EquipmentSlot.CHEST));
        return exchange(findSlot(false));
    }

    boolean dropWings() {
        if (!ready()) return false;
        if (active() && !owned()) return false;
        if (!mc.player.getItemBySlot(EquipmentSlot.CHEST).is(Items.ELYTRA)) return true;
        return active() ? restore() : exchange(findSlot(true));
    }

    // Only undo our own exchange. Durability can change while gliding or taking damage.
    private boolean owned() {
        if (swap.menu == mc.player.inventoryMenu
                && ItemStack.matchesIgnoringComponents(swap.worn, swap.menu.getSlot(CHEST).getItem(), type -> type == DataComponents.DAMAGE)
                && ItemStack.matches(swap.stored, swap.menu.getSlot(swap.slot).getItem())) return true;
        clear();
        return false;
    }

    boolean restore() {
        if (!active()) return true;
        if (!ready() || !owned() || !exchange(swap.slot)) return false;
        clear();
        return true;
    }

    private boolean exchange(int slot) {
        if (slot < 0) return false;
        InventoryMenu menu = mc.player.inventoryMenu;
        var armor = menu.getSlot(CHEST);
        var storage = menu.getSlot(slot);
        ItemStack worn = armor.getItem().copy();
        ItemStack stored = storage.getItem().copy();
        if (!armor.isActive() || !armor.mayPickup(mc.player) || !storage.mayPickup(mc.player)
                || !stored.isEmpty() && (stored.getCount() != 1 || !armor.mayPlace(stored))
                || !worn.isEmpty() && !storage.mayPlace(worn)) return false;

        if (slot >= InventoryMenu.USE_ROW_SLOT_START) {
            clickSlot(CHEST, slot - InventoryMenu.USE_ROW_SLOT_START, ContainerInput.SWAP);
        } else {
            // With an empty side only two clicks are needed. Never leave a stack on the cursor.
            if (!stored.isEmpty()) clickSlot(slot);
            clickSlot(CHEST);
            if (!menu.getCarried().isEmpty()) clickSlot(slot);
        }
        if (!menu.getCarried().isEmpty() || !ItemStack.matches(stored, armor.getItem())
                || !ItemStack.matches(worn, storage.getItem())) return false;
        swap = new Swap(menu, slot, stored, worn);
        return true;
    }
}
