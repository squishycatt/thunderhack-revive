package thunder.hack.features.modules.player;

import thunder.hack.utility.player.InventoryUtility;

import net.minecraft.tags.ItemTags;

import net.minecraft.client.renderer.RenderPipelines;
import thunder.hack.core.Managers;
import thunder.hack.features.modules.Module;
import thunder.hack.gui.font.FontRenderers;
import thunder.hack.setting.Setting;
import thunder.hack.utility.Timer;
import thunder.hack.utility.render.TextureStorage;

import java.awt.*;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

import static thunder.hack.features.modules.client.ClientSettings.isRu;

public class DurabilityAlert extends Module {
    public DurabilityAlert() {
        super("DurabilityAlert", Category.PLAYER);
    }

    private final Setting<Boolean> friends = new Setting<>("Friend message", true);
    private final Setting<Integer> percent = new Setting<>("Percent", 20, 1, 100);
    private boolean need_alert = false;
    private final Timer timer = new Timer();

    @Override
    public void onUpdate() {
        if (friends.getValue()) {
            for (Player player : mc.level.players()) {
                if (!Managers.FRIEND.isFriend(player)) continue;
                if (player == mc.player) continue;
                for (ItemStack stack : InventoryUtility.armor(player)) {
                    if (stack.isEmpty() || !(stack.is(ItemTags.ARMOR_ENCHANTABLE))) continue;
                    if (getDurability(stack) < percent.getValue() && timer.passedMs(30000)) {
                        mc.player.connection.sendCommand("msg " + player.getName().getString() + (isRu() ? " Срочно чини броню!" : " Fix your armor right now!"));

                        timer.reset();
                    }
                }
            }
        }

        boolean flag = false;
        for (ItemStack stack : InventoryUtility.armor(mc.player)) {
            if (stack.isEmpty() || !(stack.is(ItemTags.ARMOR_ENCHANTABLE))) continue;
            if (getDurability(stack) < percent.getValue()) {
                need_alert = true;
                flag = true;
            }
        }
        if (!flag && need_alert) need_alert = false;
    }

    public void onRender2D(GuiGraphicsExtractor context) {
        if (need_alert) {
            FontRenderers.sf_bold.drawCenteredString(context.pose(), isRu() ? "Срочно чини броню!" : "Fix your armor right now!", (float) mc.getWindow().getGuiScaledWidth() / 2f, (float) mc.getWindow().getGuiScaledHeight() / 3f, new Color(0xFFDF00).getRGB());

            context.blit(RenderPipelines.GUI_TEXTURED, TextureStorage.brokenShield,
                    mc.getWindow().getGuiScaledWidth() / 2 - 40, mc.getWindow().getGuiScaledHeight() / 3 - 120,
                    0f, 0f, 80, 80, 80, 80, 0xFFFFDF00);
        }
    }

    public static int getDurability(ItemStack stack) {
        return (int) ((stack.getMaxDamage() - stack.getDamageValue()) / Math.max(0.1, stack.getMaxDamage()) * 100.0f);
    }
}
