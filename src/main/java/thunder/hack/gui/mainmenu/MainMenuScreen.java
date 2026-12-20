package thunder.hack.gui.mainmenu;

import org.jetbrains.annotations.NotNull;
import thunder.hack.api.IAddon;
import thunder.hack.core.Managers;
import thunder.hack.core.manager.client.ModuleManager;
import thunder.hack.gui.font.FontRenderers;
import thunder.hack.utility.ThunderUtility;
import thunder.hack.utility.render.Render2DEngine;
import thunder.hack.utility.render.TextureStorage;

import java.awt.*;
import java.net.URI;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import net.minecraft.ChatFormatting;
import net.minecraft.util.Util;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.gui.screens.options.OptionsScreen;
import net.minecraft.client.gui.screens.worldselection.SelectWorldScreen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;

import static thunder.hack.features.modules.Module.mc;

public class MainMenuScreen extends Screen {
    private final List<MainMenuButton> buttons = new ArrayList<>();
    public boolean confirm = false;
    public static int ticksActive;

    protected MainMenuScreen() {
        super(Component.nullToEmpty("THMainMenuScreen"));
        INSTANCE = this;

        buttons.add(new MainMenuButton(-110, -43, I18n.get("menu.singleplayer").toUpperCase(Locale.ROOT), () -> mc.gui.setScreen(new SelectWorldScreen(this))));
        buttons.add(new MainMenuButton(4, -43, I18n.get("menu.multiplayer").toUpperCase(Locale.ROOT), () -> mc.gui.setScreen(new JoinMultiplayerScreen(this))));
        buttons.add(new MainMenuButton(-110, -1, I18n.get("menu.options")
                .toUpperCase(Locale.ROOT)
                .replace(".", ""), () -> mc.gui.setScreen(new OptionsScreen(this, mc.options, false))));
        buttons.add(new MainMenuButton(4, -1, "CLICKGUI", () -> ModuleManager.clickGui.setGui()));
        buttons.add(new MainMenuButton(-110, 41, I18n.get("menu.quit").toUpperCase(Locale.ROOT), mc::stop, true));
    }

    private static MainMenuScreen INSTANCE = new MainMenuScreen();

    public static MainMenuScreen getInstance() {
        ticksActive = 0;

        if (INSTANCE == null) {
            INSTANCE = new MainMenuScreen();
        }
        return INSTANCE;
    }

    @Override
    public void tick() {
        ticksActive++;

        if (ticksActive > 400) {
            ticksActive = 0;
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
        Render2DEngine.beginFrame(context);
        try {
            drawScreen(context, mouseX, mouseY, delta);
        } finally {
            Render2DEngine.endFrame();
        }
    }

    private void drawScreen(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
        float halfOfWidth = mc.getWindow().getGuiScaledWidth() / 2f;
        float halfOfHeight = mc.getWindow().getGuiScaledHeight() / 2f;

        float mainX = halfOfWidth - 120f;
        float mainY = halfOfHeight - 55f;
        float mainWidth = 240f;
        float mainHeight = 140;

        drawMenuBackground(context, (int) (halfOfWidth * 2), (int) (halfOfHeight * 2));

        Render2DEngine.drawHudBase(context.pose(), mainX, mainY, mainWidth, mainHeight, 20);

        buttons.forEach(b -> b.onRender(context, mouseX, mouseY));

        boolean hoveredLogo = Render2DEngine.isHovered(mouseX, mouseY, halfOfWidth - 190, halfOfHeight - 127, 380, 50);

        FontRenderers.thglitch.drawCenteredString(context.pose(), "THUNDERHACK-REVIVE", halfOfWidth,
                halfOfHeight - 119, new Color(105, 220, 255, hoveredLogo ? 255 : 220).getRGB());
        Render2DEngine.drawRect(context.pose(), halfOfWidth - 68, halfOfHeight - 77, 136, 2,
                new Color(75, 190, 255, 190));
        FontRenderers.sf_medium.drawCenteredString(context.pose(), "FABRIC 26.2  /  REVIVE BUILD", halfOfWidth,
                halfOfHeight - 68, Render2DEngine.applyOpacity(-1, 0.7f));

        boolean hovered = Render2DEngine.isHovered(mouseX, mouseY, halfOfWidth - 70, halfOfHeight + 93, 140, 12);

        FontRenderers.sf_medium.drawCenteredString(context.pose(), "<-- Back to Minecraft menu", halfOfWidth, halfOfHeight + 93, hovered ? -1 : Render2DEngine.applyOpacity(-1, 0.6f));
        FontRenderers.sf_medium.drawString(context.pose(), "Feedback on Discord: danyajojo", 10,
                mc.getWindow().getGuiScaledHeight() - 14, Render2DEngine.applyOpacity(-1, 0.65f));
        //  FontRenderers.sf_medium.drawString(context.getMatrices(), "By Pan4ur & 06ED", halfOfWidth * 2 - FontRenderers.sf_medium.getStringWidth("By Pan4ur & 06ED") - 5f, halfOfHeight * 2 - 10, Render2DEngine.applyOpacity(-1, 0.4f));

        onlineText:
        {
            String onlineUsers = String.format("online: %s%s", ChatFormatting.DARK_GREEN, Managers.TELEMETRY.getOnlinePlayers().size());

            FontRenderers.sf_bold.drawCenteredString(context.pose(), onlineUsers, halfOfWidth, halfOfHeight * 2 - 15, Color.GREEN);

            context.pose().pushMatrix();
            context.pose().translate(halfOfWidth - 10 - FontRenderers.sf_medium.getStringWidth(onlineUsers) / 2f, halfOfHeight * 2 - 17);
            Render2DEngine.drawBloom(context.pose(), Render2DEngine.applyOpacity(Color.GREEN, 0.6f), 9f);
            context.pose().popMatrix();

            context.pose().pushMatrix();
            context.pose().translate(halfOfWidth - 10 - FontRenderers.sf_medium.getStringWidth(onlineUsers) / 2f, halfOfHeight * 2 - 17);
            Render2DEngine.drawBloom(context.pose(), Render2DEngine.applyOpacity(Color.GREEN, (float) (0.5f + (Math.sin((double) System.currentTimeMillis() / 500)) / 2f)), 9f);
            context.pose().popMatrix();

        }

        Render2DEngine.drawHudBase(context.pose(), mc.getWindow().getGuiScaledWidth() - 40, mc.getWindow().getGuiScaledHeight() - 40, 30, 30, 5, Render2DEngine.isHovered(mouseX, mouseY, mc.getWindow().getGuiScaledWidth() - 40, mc.getWindow().getGuiScaledHeight() - 40, 30, 30) ? 0.7f : 1f);
        Render2DEngine.setColor(1f, 1f, 1f, Render2DEngine.isHovered(mouseX, mouseY, mc.getWindow().getGuiScaledWidth() - 40, mc.getWindow().getGuiScaledHeight() - 40, 30, 30) ? 0.7f : 1f);
        Render2DEngine.blit(TextureStorage.thTeam, mc.getWindow().getGuiScaledWidth() - 40, mc.getWindow().getGuiScaledHeight() - 40, 30, 30, 0, 0, 30, 30, 30, 30);
        Render2DEngine.setColor(1f, 1f, 1f, 1f);

        Render2DEngine.drawHudBase(context.pose(), mc.getWindow().getGuiScaledWidth() - 80, mc.getWindow().getGuiScaledHeight() - 40, 30, 30, 5, Render2DEngine.isHovered(mouseX, mouseY, mc.getWindow().getGuiScaledWidth() - 80, mc.getWindow().getGuiScaledHeight() - 40, 30, 30) ? 0.7f : 1f);
        Render2DEngine.setColor(1f, 1f, 1f, Render2DEngine.isHovered(mouseX, mouseY, mc.getWindow().getGuiScaledWidth() - 80, mc.getWindow().getGuiScaledHeight() - 40, 30, 30) ? 0.7f : 1f);
        Render2DEngine.blit(TextureStorage.donation, mc.getWindow().getGuiScaledWidth() - 79, mc.getWindow().getGuiScaledHeight() - 39, 28, 28, 0, 0, 30, 30, 30, 30);
        Render2DEngine.setColor(1f, 1f, 1f, 1f);

        int offsetY = 10;
        for (String change : ThunderUtility.changeLog) {
            String prefix = getPrefix(change);
            FontRenderers.sf_medium.drawString(context.pose(), prefix, 10, offsetY, Render2DEngine.applyOpacity(-1, 0.4f));
            offsetY += 10;
        }

        int totalAddonsLoaded = Managers.ADDON.getTotalAddons();
        String addonsText = "Addons Loaded: " + totalAddonsLoaded;
        int screenWidth = mc.getWindow().getGuiScaledWidth();
        int textWidth = (int) FontRenderers.sf_bold.getStringWidth(addonsText);
        int textX = screenWidth - textWidth - 5;
        FontRenderers.sf_bold.drawString(context.pose(), addonsText, textX, 5, Color.WHITE.getRGB());

        int offset = 0;
        for (IAddon addon : Managers.ADDON.getAddons()) {
            // for (String addon : Arrays.asList("Addon", "Addon2", "Addon3", "Addon4", "Addon5")) {
            textWidth = (int) FontRenderers.sf_bold.getStringWidth(addon.getName() + " |");
            textX = screenWidth - textWidth - 5;
            FontRenderers.sf_bold.drawString(context.pose(), addon.getName() + ChatFormatting.WHITE + " |", textX, 13 + offset, Color.GRAY.getRGB());
            offset += 9;
        }
    }

    static void drawMenuBackground(GuiGraphicsExtractor context, int width, int height) {
        context.fillGradient(0, 0, width, height, 0xFF151D2C, 0xFF090B13);
    }

    private static @NotNull String getPrefix(@NotNull String change) {
        String prefix = "";
        if (change.contains("[+]")) {
            change = change.replace("[+] ", "");
            prefix = ChatFormatting.GREEN + "[+] " + ChatFormatting.RESET;
        } else if (change.contains("[-]")) {
            change = change.replace("[-] ", "");
            prefix = ChatFormatting.RED + "[-] " + ChatFormatting.RESET;
        } else if (change.contains("[/]")) {
            change = change.replace("[/] ", "");
            prefix = ChatFormatting.LIGHT_PURPLE + "[/] " + ChatFormatting.RESET;
        } else if (change.contains("[*]")) {
            change = change.replace("[*] ", "");
            prefix = ChatFormatting.GOLD + "[*] " + ChatFormatting.RESET;
        }
        return prefix + change;
    }

    @Override
    public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
        double mouseX = event.x(), mouseY = event.y();
        int button = event.button();
        float halfOfWidth = mc.getWindow().getGuiScaledWidth() / 2f;
        float halfOfHeight = mc.getWindow().getGuiScaledHeight() / 2f;
        buttons.forEach(b -> b.onClick((int) mouseX, (int) mouseY));

        if (Render2DEngine.isHovered(mouseX, mouseY, halfOfWidth - 70, halfOfHeight + 93, 140, 12)) {
            confirm = true;
            mc.gui.setScreen(new TitleScreen());
            confirm = false;
        }

        if (Render2DEngine.isHovered(mouseX, mouseY, mc.getWindow().getGuiScaledWidth() - 40, mc.getWindow().getGuiScaledHeight() - 40, 40, 40))
            mc.gui.setScreen(CreditsScreen.getInstance());

        if (Render2DEngine.isHovered(mouseX, mouseY, mc.getWindow().getGuiScaledWidth() - 90, mc.getWindow().getGuiScaledHeight() - 40, 40, 40))
            Util.getPlatform().openUri(URI.create("https://www.donationalerts.com/r/06ed/"));

        if (Render2DEngine.isHovered(mouseX, mouseY, (int) (halfOfWidth - 157), (int) (halfOfHeight - 140), 300, 70))
            Util.getPlatform().openUri(URI.create("https://thunderhack-site.vercel.app/"));

        return super.mouseClicked(event, doubleClick);
    }
}
