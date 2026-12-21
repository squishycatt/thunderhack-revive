package thunder.hack.gui.mainmenu;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Util;
import thunder.hack.gui.font.FontRenderers;
import thunder.hack.utility.render.Render2DEngine;

import java.net.URI;
import java.util.List;

public final class CreditsScreen extends Screen {
    private static final List<Contributor> CONTRIBUTORS = List.of(
            new Contributor("Pan4ur & 06ED", "ThunderHack Recode", URI.create("https://github.com/Pan4ur/ThunderHack-Recode")),
            new Contributor("squishycatt", "Fabric 26.2 port", URI.create("https://github.com/squishycatt/thunderhack-revive"))
    );
    private static final CreditsScreen INSTANCE = new CreditsScreen();
    private static final int ROW_HEIGHT = 32;
    private static final int ROW_GAP = 7;

    private CreditsScreen() {
        super(Component.literal("ThunderHack Revive credits"));
    }

    public static CreditsScreen getInstance() {
        return INSTANCE;
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
        MainMenuScreen.drawMenuBackground(context, width, height);
        Render2DEngine.beginFrame(context);
        try {
            int y = firstRowY();
            int left = cardLeft();
            int right = width - left;
            FontRenderers.thglitch.drawCenteredString(context.pose(), "CREDITS", width / 2f, y - 28, 0xFF81DEFF);
            for (Contributor contributor : CONTRIBUTORS) {
                boolean hovered = Render2DEngine.isHovered(mouseX, mouseY, left, y, right - left, ROW_HEIGHT);
                context.fill(left, y, right, y + ROW_HEIGHT, hovered ? 0xFF20344C : 0xFF152338);
                FontRenderers.sf_bold.drawString(context.pose(), contributor.name(), left + 10, y + 6, 0xFFF2F7FC);
                FontRenderers.sf_medium.drawString(context.pose(), contributor.role(), left + 10, y + 17, 0xFFB6C7DB);
                y += ROW_HEIGHT + ROW_GAP;
            }
            boolean backHovered = Render2DEngine.isHovered(mouseX, mouseY, width / 2f - 35, y, 70, 14);
            FontRenderers.sf_medium.drawCenteredString(context.pose(), "Back", width / 2f, y + 3,
                    backHovered ? 0xFFFFFFFF : 0xFFB6C7DB);
        } finally {
            Render2DEngine.endFrame();
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (event.button() == 0) {
            int left = cardLeft();
            int cardWidth = width - 2 * left;
            int y = firstRowY();
            for (Contributor contributor : CONTRIBUTORS) {
                if (Render2DEngine.isHovered(event.x(), event.y(), left, y, cardWidth, ROW_HEIGHT)) {
                    Util.getPlatform().openUri(contributor.url());
                    return true;
                }
                y += ROW_HEIGHT + ROW_GAP;
            }
            if (Render2DEngine.isHovered(event.x(), event.y(), width / 2f - 35, y, 70, 14)) {
                onClose();
                return true;
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public void onClose() {
        minecraft.gui.setScreen(MainMenuScreen.getInstance());
    }

    private int cardLeft() {
        return Math.max(12, (width - 210) / 2);
    }

    private int firstRowY() {
        return Math.max(34, (height - CONTRIBUTORS.size() * (ROW_HEIGHT + ROW_GAP)) / 2);
    }

    private record Contributor(String name, String role, URI url) {}
}
