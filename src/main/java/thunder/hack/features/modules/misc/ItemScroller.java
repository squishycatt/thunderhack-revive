package thunder.hack.features.modules.misc;

import meteordevelopment.orbit.EventHandler;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.Item;
import org.lwjgl.glfw.GLFW;
import thunder.hack.events.impl.EventClickSlot;
import thunder.hack.features.modules.Module;
import thunder.hack.setting.Setting;

public class ItemScroller extends Module {
    public ItemScroller() {
        super("ItemScroller", Category.MISC);
    }

    public Setting<Integer> delay = new Setting<>("Delay",80,0,500);

    private boolean pauseListening = false;

    @EventHandler
    public void onClick(EventClickSlot e) {
        if ((isKeyPressed(GLFW.GLFW_KEY_LEFT_SHIFT) || isKeyPressed(GLFW.GLFW_KEY_RIGHT_SHIFT))
                && (isKeyPressed(GLFW.GLFW_KEY_LEFT_CONTROL) || isKeyPressed(GLFW.GLFW_KEY_RIGHT_CONTROL))
                && e.getSlotActionType() == ContainerInput.THROW
                && !pauseListening) {
            if (mc.player == null || mc.gameMode == null) return;
            var menu = mc.player.containerMenu;
            if (e.getId() != menu.containerId || e.getSlot() < 0 || e.getSlot() >= menu.slots.size()) return;
            var source = menu.getSlot(e.getSlot());
            if (!source.hasItem() || !source.mayPickup(mc.player)) return;
            Item copy = source.getItem().getItem();
            pauseListening = true;
            try {
                for (var slot : menu.slots) {
                    if (mc.player.containerMenu != menu) break;
                    if (slot != source && slot.isActive() && slot.mayPickup(mc.player) && slot.getItem().is(copy))
                        mc.gameMode.handleContainerInput(menu.containerId, slot.index, 1, ContainerInput.THROW, mc.player);
                }
            } finally {
                pauseListening = false;
            }
        }
    }
}
