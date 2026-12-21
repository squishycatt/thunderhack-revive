package thunder.hack.gui.misc;

import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import org.jetbrains.annotations.Nullable;

import java.util.List;

/** A read-only inventory panel. It does not create, replace or interact with a menu. */
public final class PeekScreen {
    private static final int COLUMNS = 9;
    private static final int ROWS = 3;
    private static final int SLOT = 18;
    private static final int WIDTH = COLUMNS * SLOT + 12;
    private static final int HEIGHT = ROWS * SLOT + 24;

    private final Component title;
    private final List<ItemStack> contents;

    private PeekScreen(Component title, List<ItemStack> contents) {
        this.title = title;
        this.contents = contents;
    }

    public static @Nullable PeekScreen from(ItemStack stack) {
        if (!(stack.getItem() instanceof BlockItem item) || !(item.getBlock() instanceof ShulkerBoxBlock)) return null;
        var data = stack.get(DataComponents.CONTAINER);
        var contents = data == null ? List.<ItemStack>of() : data.allItemsCopyStream().limit(COLUMNS * ROWS).toList();
        return new PeekScreen(stack.getHoverName(), contents);
    }

    public void draw(GuiGraphicsExtractor graphics, Font font, int width, int height, int mouseX, int mouseY) {
        int left = (width - WIDTH) / 2;
        int top = (height - HEIGHT) / 2;
        graphics.nextStratum();
        graphics.fill(0, 0, width, height, 0x66000000);
        graphics.fill(left - 1, top - 1, left + WIDTH + 1, top + HEIGHT + 1, 0xFF52617B);
        graphics.fill(left, top, left + WIDTH, top + HEIGHT, 0xFF181F30);
        String label = font.plainSubstrByWidth(title.getString(), WIDTH - 13);
        graphics.text(font, label, left + 6, top + 6, 0xFFF0F5FF);

        for (int i = 0; i < COLUMNS * ROWS; i++) {
            int x = left + 6 + (i % COLUMNS) * SLOT;
            int y = top + 20 + (i / COLUMNS) * SLOT;
            boolean hovered = mouseX >= x && mouseX < x + SLOT && mouseY >= y && mouseY < y + SLOT;
            graphics.fill(x, y, x + SLOT - 1, y + SLOT - 1, hovered ? 0xFF3B4D6A : 0xFF29344A);
            if (i >= contents.size() || contents.get(i).isEmpty()) continue;
            ItemStack stack = contents.get(i);
            graphics.item(stack, x + 1, y + 1);
            graphics.itemDecorations(font, stack, x + 1, y + 1);
            if (hovered) graphics.setTooltipForNextFrame(font, stack, mouseX, mouseY);
        }
    }

    public boolean contains(double x, double y, int width, int height) {
        int left = (width - WIDTH) / 2;
        int top = (height - HEIGHT) / 2;
        return x >= left && x < left + WIDTH && y >= top && y < top + HEIGHT;
    }
}
