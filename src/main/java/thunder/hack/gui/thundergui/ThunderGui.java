package thunder.hack.gui.thundergui;

import org.lwjgl.glfw.GLFW;
import thunder.hack.ThunderHack;
import thunder.hack.core.Managers;
import thunder.hack.features.modules.Module;
import thunder.hack.gui.clickui.ModuleButton;
import thunder.hack.gui.font.FontRenderers;
import thunder.hack.gui.thundergui.components.*;
import thunder.hack.utility.math.FrameRateCounter;
import thunder.hack.utility.render.Render2DEngine;
import thunder.hack.utility.render.animation.EaseOutBack;

import java.awt.Color;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import static thunder.hack.features.modules.Module.mc;

/** ThunderHack's full-screen glass menu. */
public class ThunderGui extends Screen {
    public static CurrentMode currentMode = CurrentMode.Modules;
    public static boolean scroll_lock;
    public static ModulePlate selected_plate, prev_selected_plate;
    public static EaseOutBack open_animation = new EaseOutBack(5);
    public static boolean open_direction;
    private static ThunderGui INSTANCE;

    private static final Color WINDOW_TOP = new Color(45, 46, 49, 250);
    private static final Color WINDOW_BOTTOM = new Color(24, 25, 28, 250);
    private static final Color SIDEBAR_TOP = new Color(42, 43, 46, 250);
    private static final Color SIDEBAR_BOTTOM = new Color(28, 29, 32, 250);
    private static final Color CARD_TOP = new Color(58, 59, 62, 250);
    private static final Color CARD_BOTTOM = new Color(36, 37, 40, 250);
    private static final Color CARD_RAISED = new Color(49, 50, 53, 250);
    private static final Color MUTED = new Color(165, 166, 171);
    private static final Color TEXT = new Color(237, 238, 240);
    private static final Color ACCENT = new Color(239, 240, 242);

    static {
        INSTANCE = new ThunderGui();
    }

    // Kept for the legacy ThunderGui components, which still use the screen as their owner.
    public final ArrayList<ModulePlate> components = new ArrayList<>();
    public final CopyOnWriteArrayList<CategoryPlate> categories = new CopyOnWriteArrayList<>();
    public final ArrayList<SettingElement> settings = new ArrayList<>();
    public final CopyOnWriteArrayList<ConfigComponent> configs = new CopyOnWriteArrayList<>();
    public final CopyOnWriteArrayList<FriendComponent> friends = new CopyOnWriteArrayList<>();

    private final int main_width = 1232;
    private int main_height = 672;
    public int main_posX = 140;
    public int main_posY = 60;
    private float viewportScale = 1f;
    private float viewportX, viewportY;
    private boolean firstCenter = true;
    private boolean sidebarCompact;

    public Module.Category current_category = Module.Category.COMBAT;
    public Module.Category new_category = Module.Category.COMBAT;
    private final ArrayList<Module> visibleModules = new ArrayList<>();
    private Module selectedModule;
    private ModuleButton selectedButton;
    private Module bindingModule;
    private float moduleScroll, settingsScroll, managerScroll;
    private boolean dragging;
    private int dragOffsetX, dragOffsetY;
    private boolean searching, listeningConfig, listeningFriend;
    private String searchText = "";
    private String configText = "";
    private String friendText = "";
    private boolean searchFocused;
    private float wavePhase;

    public static boolean mouse_state;
    public static int mouse_x, mouse_y;

    public ThunderGui() {
        super(Component.nullToEmpty("ThunderHack"));
        INSTANCE = this;
        rebuildCategories();
        rebuildModules();
    }

    public static ThunderGui getInstance() {
        if (INSTANCE == null) INSTANCE = new ThunderGui();
        return INSTANCE;
    }

    public static ThunderGui getThunderGui() {
        open_animation = new EaseOutBack(5);
        open_direction = true;
        return getInstance();
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }

    @Override
    public void extractBlurredBackground(GuiGraphicsExtractor context) {
        // The menu uses solid translucent cards. A full-screen blur made opening it expensive.
    }

    public void load() {
        rebuildCategories();
        rebuildModules();
        loadConfigs();
        loadFriends();
    }

    private void rebuildCategories() {
        categories.clear();
        List<Module.Category> ordered = new ArrayList<>(Managers.MODULE.getCategories());
        ordered.sort(Comparator.comparingInt((Module.Category category) -> navGroupOrder(navGroup(category)))
                .thenComparing(Module.Category::getName, String.CASE_INSENSITIVE_ORDER));
        int y = main_posY + 102;
        String previousGroup = "";
        for (Module.Category category : ordered) {
            String group = navGroup(category);
            if (!group.equals(previousGroup)) {
                y += 24;
                previousGroup = group;
            }
            CategoryPlate plate = new CategoryPlate(category, main_posX + 21, y);
            plate.setCompact(sidebarCompact);
            categories.add(plate);
            y += 40;
        }
    }

    private String navGroup(Module.Category category) {
        return switch (category.getName().toLowerCase()) {
            case "combat" -> "COMBAT";
            case "movement", "player" -> "PLAYER";
            case "render", "hud" -> "VISUALS";
            case "misc", "client" -> "SYSTEM";
            default -> "EXTRA";
        };
    }

    private int navGroupOrder(String group) {
        return switch (group) {
            case "COMBAT" -> 0;
            case "PLAYER" -> 1;
            case "VISUALS" -> 2;
            case "SYSTEM" -> 3;
            default -> 4;
        };
    }

    private int sidebarWidth() { return sidebarCompact ? 62 : 196; }
    private int contentX() { return main_posX + 12 + sidebarWidth() + 20; }
    private int contentWidth() { return main_width - (contentX() - main_posX) - 24; }
    private int pageBodyY() { return main_posY + 147; }
    private int pageBodyHeight() { return main_height - 159; }

    private void rebuildModules() {
        visibleModules.clear();
        List<Module> modules = searching && !searchText.isBlank()
                ? Managers.MODULE.getModulesSearch(searchText)
                : Managers.MODULE.getModulesByCategory(current_category);
        visibleModules.addAll(modules);
        visibleModules.sort(Comparator.comparing(Module::getName, String.CASE_INSENSITIVE_ORDER));
        moduleScroll = 0;
        if (selectedModule == null || !visibleModules.contains(selectedModule)) selectModule(visibleModules.isEmpty() ? null : visibleModules.getFirst());
    }

    private void selectModule(Module module) {
        if (selectedButton != null) selectedButton.onGuiClosed();
        selectedModule = module;
        selectedButton = null;
        settingsScroll = 0;
        if (module != null) {
            selectedButton = new ModuleButton(module);
            selectedButton.init();
            selectedButton.setOpen(true);
        }
    }

    public void loadConfigs() {
        configs.clear();
    }

    public void loadFriends() {
        friends.clear();
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
        Render2DEngine.beginFrame(context);
        try {
            updateViewport();
            context.pose().pushMatrix();
            try {
                context.pose().translate(viewportX, viewportY).scale(viewportScale);
                int panelMouseX = (int) toPanelX(mouseX);
                int panelMouseY = (int) toPanelY(mouseY);
                mouse_x = panelMouseX;
                mouse_y = panelMouseY;
                if (open_animation.getAnimationd() > 0) renderMenu(context, panelMouseX, panelMouseY, delta);
            } finally {
                context.pose().popMatrix();
            }
        } finally {
            Render2DEngine.endFrame();
        }
        if (open_animation.getAnimationd() <= 0.01 && !open_direction) {
            open_animation = new EaseOutBack(5);
            mc.gui.setScreen(null);
        }
    }

    private void updateViewport() {
        int margin = width >= main_width + 48 && height >= main_height + 48 ? 24 : 8;
        viewportScale = Math.min(1f, Math.min(
                Math.max(1, width - margin * 2) / (float) main_width,
                Math.max(1, height - margin * 2) / (float) main_height));
        if (firstCenter) {
            main_posX = Math.max(0, Math.round((width - main_width * viewportScale) / (2 * viewportScale)));
            main_posY = Math.max(0, Math.round((height - main_height * viewportScale) / (2 * viewportScale)));
            firstCenter = false;
            rebuildCategories();
        }
        float left = main_posX * viewportScale;
        float top = main_posY * viewportScale;
        viewportX = Math.clamp(left, margin, Math.max(margin, width - margin - main_width * viewportScale)) - left;
        viewportY = Math.clamp(top, margin, Math.max(margin, height - margin - main_height * viewportScale)) - top;
    }

    private double toPanelX(double x) { return (x - viewportX) / viewportScale; }
    private double toPanelY(double y) { return (y - viewportY) / viewportScale; }

    private void renderMenu(GuiGraphicsExtractor context, int mx, int my, float delta) {
        if (dragging) {
            int oldX = main_posX, oldY = main_posY;
            main_posX = mx - dragOffsetX;
            main_posY = my - dragOffsetY;
            for (CategoryPlate category : categories) category.movePosition(main_posX - oldX, main_posY - oldY);
        }
        wavePhase = (wavePhase + Math.max(0.1f, delta) * .08f) % (float) (Math.PI * 2);

        Render2DEngine.drawRound(context.pose(), main_posX - 6, main_posY + 7, main_width + 12, main_height + 12, 31, new Color(0, 0, 0, 34));
        Render2DEngine.drawRound(context.pose(), main_posX - 2, main_posY + 3, main_width + 4, main_height + 4, 29, new Color(0, 0, 0, 54));
        drawGradient(context, main_posX, main_posY, main_width, main_height, 27, WINDOW_BOTTOM, WINDOW_TOP);
        Render2DEngine.drawRound(context.pose(), main_posX, main_posY, main_width, main_height, 27, new Color(255, 255, 255, 38));
        drawGradient(context, main_posX + 1, main_posY + 1, main_width - 2, main_height - 2, 26,
                new Color(29, 30, 33, 250), new Color(42, 43, 46, 250));

        int sideX = main_posX + 12;
        int sideY = main_posY + 12;
        int sideW = sidebarWidth();
        drawGradient(context, sideX, sideY, sideW, main_height - 24, 18, SIDEBAR_BOTTOM, SIDEBAR_TOP);
        Render2DEngine.drawRound(context.pose(), sideX, sideY, sideW, main_height - 24, 18, new Color(255, 255, 255, 30));
        drawGradient(context, sideX + 1, sideY + 1, sideW - 2, main_height - 26, 17,
                new Color(29, 30, 33, 250), new Color(39, 40, 43, 250));

        renderSidebar(context, mx, my);
        renderHeader(context, mx, my);
        renderTabs(context, mx, my);
        if (currentMode == CurrentMode.Modules) renderModules(context, mx, my, delta);
        else renderManager(context, mx, my);
    }

    private void renderSidebar(GuiGraphicsExtractor context, int mx, int my) {
        int sideX = main_posX + 12, sideW = sidebarWidth();
        int x = sideX + 18, y = main_posY + 25;
        drawGradient(context, x, y, 36, 36, 11, new Color(33, 34, 37), new Color(68, 69, 72));
        FontRenderers.sf_bold.drawCenteredString(context.pose(), "TH", x + 18, y + 10, TEXT.getRGB());
        if (!sidebarCompact) {
            FontRenderers.sf_bold.drawString(context.pose(), "THUNDERHACK", x + 46, y + 7, TEXT.getRGB());
            FontRenderers.sf_medium_mini.drawString(context.pose(), "REVIVE  ·  " + ThunderHack.VERSION, x + 47, y + 24, MUTED.getRGB());
        }

        int collapseX = sideX + sideW - 38;
        int collapseY = main_posY + 28;
        boolean collapseHover = Render2DEngine.isHovered(mx, my, collapseX, collapseY, 25, 28);
        Render2DEngine.drawRound(context.pose(), collapseX, collapseY, 25, 28, 7,
                collapseHover ? new Color(70, 71, 74, 170) : new Color(255, 255, 255, 8));
        Color glyph = collapseHover ? TEXT : MUTED;
        Render2DEngine.drawRound(context.pose(), collapseX + 6, collapseY + 7, 13, 14, 3, new Color(glyph.getRed(), glyph.getGreen(), glyph.getBlue(), 80));
        Render2DEngine.drawRect(context.pose(), collapseX + (sidebarCompact ? 13 : 10), collapseY + 8, 1, 12, glyph);

        String previousGroup = "";
        for (CategoryPlate category : categories) {
            category.setCompact(sidebarCompact);
            String group = navGroup(category.getCategory());
            if (!group.equals(previousGroup)) {
                if (!sidebarCompact)
                    FontRenderers.sf_bold_mini.drawString(context.pose(), group, sideX + 15, category.getPosY() - 24, MUTED.getRGB());
                previousGroup = group;
            }
            category.render(context.pose(), mx, my);
        }

        int footerY = main_posY + main_height - 54;
        Render2DEngine.drawRect(context.pose(), sideX + 14, footerY - 5, sideW - 28, 1, new Color(255, 255, 255, 25));
        int fps = FrameRateCounter.INSTANCE.getFps();
        float frameMs = 1000f / Math.max(1, fps);
        Render2DEngine.drawRound(context.pose(), sideX + 14, footerY + 7, 24, 24, 8, CARD_RAISED);
        drawGaugeIcon(context, sideX + 19, footerY + 12, TEXT);
        if (!sidebarCompact) {
            FontRenderers.sf_bold.drawString(context.pose(), fps + " FPS", sideX + 47, footerY + 7, TEXT.getRGB());
            FontRenderers.sf_medium_mini.drawString(context.pose(), String.format(java.util.Locale.ROOT, "%.1f ms", frameMs), sideX + 47, footerY + 23, MUTED.getRGB());
        }
    }

    private void renderHeader(GuiGraphicsExtractor context, int mx, int my) {
        int x = contentX(), y = main_posY + 22, w = contentWidth();
        String title = currentMode == CurrentMode.Modules ? current_category.getName() : currentMode == CurrentMode.CfgManager ? "Configs" : "Friends";
        String subtitle = currentMode == CurrentMode.Modules
                ? visibleModules.size() + " modules · configure ThunderHack Revive"
                : currentMode == CurrentMode.CfgManager ? "Profiles and local settings" : "Trusted players and friend list";
        float scale = 1.65f;
        context.pose().pushMatrix();
        context.pose().translate(x, y + 2).scale(scale);
        FontRenderers.sf_bold.drawString(context.pose(), title, 0, 0, TEXT.getRGB());
        context.pose().popMatrix();
        float titleW = FontRenderers.sf_bold.getStringWidth(title) * scale;
        float subtitleW = FontRenderers.sf_medium.getStringWidth(subtitle);
        FontRenderers.sf_medium.drawString(context.pose(), subtitle, x + 2, y + 39, MUTED.getRGB());

        int closeX = x + w - 32, closeY = y + 4;
        int searchW = Math.min(222, Math.max(175, w / 3));
        int searchX = closeX - searchW - 16;
        int helpX = searchX - 44;
        float waveStart = x + Math.max(titleW, subtitleW) + 55;
        float waveEnd = helpX - 16;
        drawWave(waveStart, y + 3, waveEnd, y + 61, 19, wavePhase, new Color(232, 234, 237));

        int searchY = y + 17;
        boolean searchHover = Render2DEngine.isHovered(mx, my, searchX, searchY, searchW, 34);
        drawGradient(context, searchX, searchY, searchW, 34, 17,
                searchFocused || searchHover ? new Color(49, 50, 53) : new Color(39, 40, 43),
                searchFocused || searchHover ? new Color(63, 64, 67) : new Color(53, 54, 57));
        Render2DEngine.drawRound(context.pose(), searchX, searchY, searchW, 34, 17, new Color(255, 255, 255, 26));
        Render2DEngine.drawRound(context.pose(), searchX + 14, searchY + 10, 10, 10, 5, new Color(0, 0, 0, 0));
        Render2DEngine.drawLine(searchX + 22, searchY + 20, searchX + 27, searchY + 25, 1.4f, MUTED.getRGB());
        String searchLabel = searchText.isEmpty() ? "Search modules" : searchText + (searchFocused ? "_" : "");
        FontRenderers.sf_medium.drawString(context.pose(), searchLabel, searchX + 34, searchY + 11,
                searchText.isEmpty() && !searchFocused ? MUTED.getRGB() : TEXT.getRGB());
        int keyW = 48;
        int keyX = searchX + searchW - keyW - 7;
        Render2DEngine.drawRound(context.pose(), keyX, searchY + 6, keyW, 22, 7, new Color(24, 25, 27, 180));
        FontRenderers.sf_medium_mini.drawCenteredString(context.pose(), "Ctrl+F", keyX + keyW / 2f, searchY + 12, MUTED.getRGB());

        drawRoundButton(context, helpX, searchY + 1, 32, "?", Render2DEngine.isHovered(mx, my, helpX, searchY + 1, 32, 32));
        drawCloseButton(context, closeX, searchY + 1, 32, Render2DEngine.isHovered(mx, my, closeX, searchY + 1, 32, 32));
    }

    private void renderTabs(GuiGraphicsExtractor context, int mx, int my) {
        int x = contentX(), y = tabY(), w = contentWidth(), h = 39;
        drawGradient(context, x, y, w, h, 19, new Color(30, 31, 34), new Color(46, 47, 50));
        Render2DEngine.drawRound(context.pose(), x, y, w, h, 19, new Color(255, 255, 255, 23));
        int gap = 6, cellW = tabCellWidth();
        CurrentMode[] modes = {CurrentMode.Modules, CurrentMode.CfgManager, CurrentMode.FriendManager};
        String[] labels = {"Modules", "Configs", "Friends"};
        for (int i = 0; i < modes.length; i++) {
            int cellX = x + 4 + i * (cellW + gap);
            boolean selected = currentMode == modes[i];
            boolean hovered = Render2DEngine.isHovered(mx, my, cellX, y + 4, cellW, h - 8);
            if (selected) {
                drawGradient(context, cellX, y + 4, cellW, h - 8, 15, new Color(220, 221, 223), new Color(242, 243, 244));
                Render2DEngine.drawRound(context.pose(), cellX, y + 4, cellW, h - 8, 15, new Color(255, 255, 255, 145));
            } else if (hovered) {
                Render2DEngine.drawRound(context.pose(), cellX, y + 4, cellW, h - 8, 15, new Color(255, 255, 255, 13));
            }
            int ink = selected ? new Color(25, 26, 28).getRGB() : hovered ? TEXT.getRGB() : MUTED.getRGB();
            drawTabGlyph(context, cellX + cellW / 2f - 43, y + 11, i, ink);
            FontRenderers.sf_medium.drawString(context.pose(), labels[i], cellX + cellW / 2f - 25, y + 13, ink);
        }
    }

    private void renderModules(GuiGraphicsExtractor context, int mx, int my, float delta) {
        int bodyX = contentX(), bodyY = pageBodyY(), bodyW = contentWidth(), bodyH = pageBodyHeight();
        int gap = 14;
        int listW = (bodyW - gap) / 2;
        int listX = bodyX, detailX = listX + listW + gap, detailW = bodyW - listW - gap;
        int listY = bodyY, detailY = bodyY, listH = bodyH;
        drawCard(context, listX, listY, listW, listH);
        drawCard(context, detailX, detailY, detailW, listH);
        drawCardHeader(context, listX, listY, listW, "Module library", current_category.getName().toUpperCase() + " · " + visibleModules.size() + " RESULTS", "M");
        drawCardHeader(context, detailX, detailY, detailW, "Module settings", selectedModule == null ? "Select a module from the library" : "Adjust the selected module", "S");

        float top = listY + 83, bottom = listY + listH - 13;
        Render2DEngine.addWindow(context.pose(), listX + 8, top, listX + listW - 8, bottom, 1);
        int rowX = listX + 15;
        int rowW = listW - 30;
        float step = 43, rowH = 38;
        for (int i = 0; i < visibleModules.size(); i++) {
            Module module = visibleModules.get(i);
            float rowY = top + i * step + moduleScroll;
            if (rowY + rowH < top || rowY > bottom) continue;
            boolean selected = module == selectedModule;
            boolean hovered = Render2DEngine.isHovered(mx, my, rowX, rowY, rowW, rowH);
            if (selected) {
                drawGradient(context, rowX, rowY, rowW, rowH, 10, new Color(48, 49, 52), new Color(63, 64, 67));
                Render2DEngine.drawRound(context.pose(), rowX, rowY, rowW, rowH, 10, new Color(255, 255, 255, 38));
            } else if (hovered) {
                drawGradient(context, rowX, rowY, rowW, rowH, 10, new Color(41, 42, 45), new Color(52, 53, 56));
            }
            drawCategoryGlyph(context, rowX + 12, rowY + 10, module.getName(), selected ? TEXT : MUTED);
            FontRenderers.sf_medium.drawString(context.pose(), module.getName(), rowX + 43, rowY + 13, selected ? TEXT.getRGB() : new Color(215, 216, 219).getRGB());
            drawToggle(context, rowX + rowW - 48, rowY + 10, module.isEnabled());
        }
        Render2DEngine.popWindow();

        if (selectedButton != null) {
            int settingsX = detailX + 14, settingsY = detailY + 83, settingsW = detailW - 28, settingsH = listH - 97;
            drawGradient(context, settingsX, settingsY, settingsW, settingsH, 13, new Color(25, 26, 28), new Color(35, 36, 39));
            Render2DEngine.drawRound(context.pose(), settingsX, settingsY, settingsW, settingsH, 13, new Color(255, 255, 255, 20));
            selectedButton.setGlassStyle(true);
            selectedButton.setX(settingsX + 8);
            selectedButton.setY(settingsY + 7);
            selectedButton.setWidth(settingsW - 16);
            selectedButton.setHeight(32);
            settingsScroll = Math.clamp(settingsScroll, -Math.max(0, (float) selectedButton.getElementsHeight() - (settingsH - 63)), 0);
            selectedButton.setClipBounds(settingsY + 40, settingsY + settingsH - 8);
            selectedButton.render(context, mx, my, delta);
        } else {
            drawEmptyState(context, detailX, detailY, detailW, listH, "No module selected", "Choose a module to view its settings");
        }
    }

    private void renderManager(GuiGraphicsExtractor context, int mx, int my) {
        int x = contentX(), y = pageBodyY(), w = contentWidth(), h = pageBodyHeight();
        drawCard(context, x, y, w, h);
        drawCardHeader(context, x, y, w,
                currentMode == CurrentMode.CfgManager ? "Config library" : "Friend list",
                currentMode == CurrentMode.CfgManager ? "Load, save and organize profiles" : "Manage players in your trusted list",
                currentMode == CurrentMode.CfgManager ? "C" : "F", false);
        String field = currentMode == CurrentMode.CfgManager ? configText : friendText;
        boolean listening = currentMode == CurrentMode.CfgManager ? listeningConfig : listeningFriend;
        String placeholder = currentMode == CurrentMode.CfgManager ? "New profile name" : "Minecraft username";
        int fieldX = x + w - 315, fieldY = y + 26;
        int fieldW = 204, buttonX = x + w - 101;
        drawGradient(context, fieldX, fieldY, fieldW, 34, 17, new Color(39, 40, 43), new Color(54, 55, 58));
        Render2DEngine.drawRound(context.pose(), fieldX, fieldY, fieldW, 34, 17, new Color(255, 255, 255, 24));
        FontRenderers.sf_medium.drawString(context.pose(), listening ? field + "_" : field.isEmpty() ? placeholder : field, fieldX + 13, fieldY + 11,
                field.isEmpty() && !listening ? MUTED.getRGB() : TEXT.getRGB());
        drawPillButton(context, buttonX, fieldY, 88, currentMode == CurrentMode.CfgManager ? "SAVE PROFILE" : "ADD FRIEND", true, mx, my);

        int listTop = y + 82, listBottom = y + h - 14;
        Render2DEngine.addWindow(context.pose(), x + 8, listTop, x + w - 8, listBottom, 1);
        if (currentMode == CurrentMode.CfgManager) {
            List<String> names = Managers.CONFIG.getConfigList();
            if (names != null) {
                names.sort(String.CASE_INSENSITIVE_ORDER);
                for (int i = 0; i < names.size(); i++) {
                    String name = names.get(i);
                    float rowY = listTop + i * 52 + managerScroll;
                    if (rowY + 42 < listTop || rowY > listBottom) continue;
                    boolean active = Managers.CONFIG.currentConfig != null && (name + ".th").equals(Managers.CONFIG.currentConfig.getName());
                    drawManagerRow(context, x + 16, rowY, w - 32, 46, active);
                    drawCategoryGlyph(context, x + 29, rowY + 13, "C", active ? TEXT : MUTED);
                    FontRenderers.sf_medium.drawString(context.pose(), name, x + 59, rowY + 8, TEXT.getRGB());
                    FontRenderers.sf_medium_mini.drawString(context.pose(), active ? "ACTIVE PROFILE" : "LOCAL PROFILE", x + 59, rowY + 26, MUTED.getRGB());
                    drawPillButton(context, x + w - 171, rowY + 9, 72, "LOAD", false, mx, my);
                    drawPillButton(context, x + w - 91, rowY + 9, 75, "REMOVE", false, mx, my);
                }
            }
        } else {
            List<String> names = Managers.FRIEND.getFriends();
            for (int i = 0; i < names.size(); i++) {
                String name = names.get(i);
                float rowY = listTop + i * 52 + managerScroll;
                if (rowY + 42 < listTop || rowY > listBottom) continue;
                drawManagerRow(context, x + 16, rowY, w - 32, 46, false);
                drawCategoryGlyph(context, x + 29, rowY + 13, name, TEXT);
                FontRenderers.sf_medium.drawString(context.pose(), name, x + 59, rowY + 15, TEXT.getRGB());
                drawPillButton(context, x + w - 91, rowY + 9, 75, "REMOVE", false, mx, my);
            }
        }
        Render2DEngine.popWindow();
    }

    private void drawManagerRow(GuiGraphicsExtractor context, int x, float y, int w, int h, boolean active) {
        drawGradient(context, x, y, w, h, 12, active ? new Color(50, 51, 54) : new Color(41, 42, 45), new Color(31, 32, 35));
        Render2DEngine.drawRound(context.pose(), x, y, w, h, 12, new Color(255, 255, 255, active ? 37 : 19));
    }

    private void drawPillButton(GuiGraphicsExtractor context, int x, float y, int w, String label, boolean primary, int mx, int my) {
        boolean hovered = Render2DEngine.isHovered(mx, my, x, y, w, 34);
        if (primary) {
            drawGradient(context, x, y, w, 34, 17, new Color(217, 218, 220), hovered ? new Color(246, 247, 248) : new Color(232, 233, 235));
            FontRenderers.sf_medium_mini.drawCenteredString(context.pose(), label, x + w / 2f, y + 12, new Color(24, 25, 27).getRGB());
        } else {
            drawGradient(context, x, y, w, 28, 14, hovered ? new Color(70, 71, 74) : new Color(48, 49, 52), new Color(35, 36, 39));
            FontRenderers.sf_medium_mini.drawCenteredString(context.pose(), label, x + w / 2f, y + 9, TEXT.getRGB());
        }
    }

    private void drawCard(GuiGraphicsExtractor context, int x, int y, int w, int h) {
        drawGradient(context, x, y, w, h, 16, CARD_BOTTOM, CARD_TOP);
        Render2DEngine.drawRound(context.pose(), x, y, w, h, 16, new Color(255, 255, 255, 32));
        drawGradient(context, x + 1, y + 1, w - 2, h - 2, 15, new Color(34, 35, 38, 250), new Color(49, 50, 53, 250));
    }

    private void drawGradient(GuiGraphicsExtractor context, float x, float y, float w, float h, float radius, Color bottom, Color top) {
        Render2DEngine.drawGradientRound(context.pose(), x, y, w, h, radius, bottom, bottom, top, top);
    }

    private void drawCardHeader(GuiGraphicsExtractor context, int x, int y, int w, String title, String subtitle, String glyph) {
        drawCardHeader(context, x, y, w, title, subtitle, glyph, true);
    }

    private void drawCardHeader(GuiGraphicsExtractor context, int x, int y, int w, String title, String subtitle, String glyph, boolean wave) {
        int hx = x + 12, hy = y + 12, hw = w - 24;
        drawGradient(context, hx, hy, hw, 60, 14, new Color(27, 28, 30), new Color(43, 44, 47));
        Render2DEngine.drawRound(context.pose(), hx, hy, hw, 60, 14, new Color(255, 255, 255, 25));
        drawGradient(context, hx + 1, hy + 1, hw - 2, 58, 13, new Color(28, 29, 32), new Color(38, 39, 42));
        drawCategoryGlyph(context, hx + 13, hy + 19, glyph, ACCENT);
        FontRenderers.sf_bold.drawString(context.pose(), title, hx + 45, hy + 13, TEXT.getRGB());
        FontRenderers.sf_medium_mini.drawString(context.pose(), subtitle, hx + 45, hy + 34, MUTED.getRGB());
        if (wave && hw > 260) drawWave(hx + hw - 132, hy + 9, hx + hw - 18, hy + 51, 8, wavePhase + .55f, new Color(220, 222, 225));
    }

    private void drawCategoryGlyph(GuiGraphicsExtractor context, float x, float y, String label, Color ink) {
        Render2DEngine.drawRound(context.pose(), x, y, 25, 25, 8, new Color(255, 255, 255, 18));
        String mark = label.isEmpty() ? "?" : label.substring(0, Math.min(1, label.length())).toUpperCase();
        FontRenderers.sf_medium.drawCenteredString(context.pose(), mark, x + 12.5f, y + 7, ink.getRGB());
    }

    private void drawToggle(GuiGraphicsExtractor context, float x, float y, boolean on) {
        int w = 36, h = 19;
        drawGradient(context, x, y, w, h, 10,
                on ? new Color(188, 190, 193) : new Color(52, 53, 56),
                on ? new Color(232, 233, 235) : new Color(71, 72, 75));
        Render2DEngine.drawRound(context.pose(), x, y, w, h, 10, new Color(255, 255, 255, 40));
        float knobX = x + (on ? 19 : 3);
        Render2DEngine.drawRound(context.pose(), knobX, y + 3, 13, 13, 7,
                on ? new Color(31, 32, 34) : new Color(190, 191, 193));
    }

    private void drawTabGlyph(GuiGraphicsExtractor context, float x, float y, int tab, int color) {
        Color ink = new Color(color, true);
        if (tab == 0) {
            for (int row = 0; row < 2; row++) for (int col = 0; col < 2; col++)
                Render2DEngine.drawRound(context.pose(), x + col * 6, y + row * 6, 4, 4, 1.5f, ink);
        } else if (tab == 1) {
            Render2DEngine.drawRound(context.pose(), x, y + 3, 15, 11, 3, ink);
            Render2DEngine.drawRect(context.pose(), x + 2, y + 5, 11, 7, new Color(37, 38, 41));
            Render2DEngine.drawRound(context.pose(), x + 2, y + 1, 6, 4, 2, ink);
        } else {
            Render2DEngine.drawRound(context.pose(), x + 4, y, 7, 7, 3.5f, ink);
            Render2DEngine.drawRound(context.pose(), x, y + 8, 15, 7, 5, ink);
        }
    }

    private void drawRoundButton(GuiGraphicsExtractor context, int x, int y, int size, String label, boolean hovered) {
        drawGradient(context, x, y, size, size, size / 2f,
                hovered ? new Color(55, 56, 59) : new Color(39, 40, 43),
                hovered ? new Color(69, 70, 73) : new Color(53, 54, 57));
        Render2DEngine.drawRound(context.pose(), x, y, size, size, size / 2f, new Color(255, 255, 255, 28));
        FontRenderers.sf_medium.drawCenteredString(context.pose(), label, x + size / 2f, y + size / 2f - 1, hovered ? TEXT.getRGB() : MUTED.getRGB());
    }

    private void drawCloseButton(GuiGraphicsExtractor context, int x, int y, int size, boolean hovered) {
        drawRoundButton(context, x, y, size, "", hovered);
        int ink = hovered ? TEXT.getRGB() : MUTED.getRGB();
        float c = size / 2f, r = hovered ? 5 : 4;
        Render2DEngine.drawLine(x + c - r, y + c - r, x + c + r, y + c + r, 1.5f, ink);
        Render2DEngine.drawLine(x + c - r, y + c + r, x + c + r, y + c - r, 1.5f, ink);
    }

    private void drawWave(float left, float top, float right, float bottom, float amplitude, float phase, Color color) {
        float width = right - left;
        if (width < 44 || bottom <= top) return;
        int segments = Math.clamp((int) (width / 8), 20, 44);
        float center = (top + bottom) * .5f;
        float cap = Math.min(amplitude, (bottom - top) * .5f - 2);
        float previousX = left;
        float previousY = center - cap * (float) Math.sin(phase);
        for (int i = 1; i <= segments; i++) {
            float t = i / (float) segments;
            float px = left + width * t;
            float py = center - cap * (float) Math.sin(t * Math.PI * 6 - phase);
            float edge = Math.min(1, Math.min(t, 1 - t) * 7);
            int rgb = color.getRGB() & 0x00FFFFFF;
            int glow = rgb | (Math.clamp((int) (30 * edge), 0, 255) << 24);
            int stroke = rgb | (Math.clamp((int) (220 * edge), 0, 255) << 24);
            Render2DEngine.drawLine(previousX, previousY, px, py, 4, glow);
            Render2DEngine.drawLine(previousX, previousY, px, py, 1.35f, stroke);
            previousX = px;
            previousY = py;
        }
    }

    private void drawEmptyState(GuiGraphicsExtractor context, int x, int y, int w, int h, String title, String subtitle) {
        int cx = x + w / 2;
        int cy = y + h / 2 - 12;
        drawGradient(context, cx - 25, cy - 25, 50, 50, 17, new Color(31, 32, 35), new Color(49, 50, 53));
        FontRenderers.sf_bold.drawCenteredString(context.pose(), "···", cx, cy - 2, MUTED.getRGB());
        FontRenderers.sf_bold.drawCenteredString(context.pose(), title, cx, cy + 40, TEXT.getRGB());
        FontRenderers.sf_medium_mini.drawCenteredString(context.pose(), subtitle, cx, cy + 61, MUTED.getRGB());
    }

    public void onTick() {
        open_animation.update(open_direction);
        if (selectedButton != null) selectedButton.tick();
        for (ConfigComponent component : configs) component.onTick();
        for (FriendComponent component : friends) component.onTick();
    }

    @Override
    public void onClose() {
        if (selectedButton != null) selectedButton.onGuiClosed();
        searchFocused = false;
        listeningConfig = false;
        listeningFriend = false;
        bindingModule = null;
        super.onClose();
    }

    @Override
    public boolean mouseClicked(net.minecraft.client.input.MouseButtonEvent event, boolean doubleClick) {
        int mx = (int) toPanelX(event.x()), my = (int) toPanelY(event.y()), button = event.button();
        mouse_state = true;
        int collapseX = main_posX + 12 + sidebarWidth() - 38;
        int collapseY = main_posY + 28;
        if (button == 0 && inside(mx, my, collapseX, collapseY, 25, 28)) {
            sidebarCompact = !sidebarCompact;
            rebuildCategories();
            return true;
        }
        if (inside(mx, my, headerCloseX(), headerControlY() + 1, 32, 32)) {
            open_direction = false;
            return true;
        }
        if (inside(mx, my, headerSearchX(), headerControlY(), headerSearchWidth(), 34)) {
            currentMode = CurrentMode.Modules;
            searchFocused = true;
            return true;
        }
        int titleDragWidth = Math.max(100, headerSearchX() - contentX() - 60);
        if (button == 0 && inside(mx, my, contentX(), main_posY + 10, titleDragWidth, 70)) {
            dragging = true;
            dragOffsetX = mx - main_posX;
            dragOffsetY = my - main_posY;
            return true;
        }
        if (inside(mx, my, contentX(), tabY(), contentWidth(), 39)) {
            int cellW = tabCellWidth();
            int relativeX = mx - (contentX() + 4);
            int active = Math.clamp(relativeX / (cellW + 6), 0, 2);
            currentMode = active == 0 ? CurrentMode.Modules : active == 1 ? CurrentMode.CfgManager : CurrentMode.FriendManager;
            searchFocused = false;
            managerScroll = 0;
            return true;
        }
        if (currentMode == CurrentMode.Modules) {
            for (CategoryPlate category : categories) {
                if (inside(mx, my, category.getPosX(), category.getPosY(), category.getWidth(), category.getHeight())) {
                    current_category = category.getCategory();
                    new_category = current_category;
                    searchText = "";
                    searching = false;
                    rebuildModules();
                    return true;
                }
            }
            int bodyX = contentX(), bodyY = pageBodyY(), bodyW = contentWidth(), bodyH = pageBodyHeight();
            int listW = (bodyW - 14) / 2;
            int listX = bodyX + 15, listY = bodyY + 83, rowW = listW - 30;
            for (int i = 0; i < visibleModules.size(); i++) {
                float rowY = listY + i * 43 + moduleScroll;
                if (rowY + 38 < listY || rowY > bodyY + bodyH - 13) continue;
                if (!inside(mx, my, listX, rowY, rowW, 38)) continue;
                Module module = visibleModules.get(i);
                if (button == 1) selectModule(module);
                else if (button == 0) module.toggle();
                else if (button == 2) {
                    selectModule(module);
                    bindingModule = module;
                }
                return true;
            }
            int detailX = bodyX + listW + 14, detailW = bodyW - listW - 14;
            if (selectedButton != null && inside(mx, my, detailX + 14, bodyY + 83, detailW - 28, bodyH - 97)) {
                selectedButton.mouseClicked(mx, my, button);
                return true;
            }
        } else {
            int x = contentX(), y = pageBodyY(), w = contentWidth(), h = pageBodyHeight();
            int fieldX = x + w - 315, fieldY = y + 26, buttonX = x + w - 101;
            if (inside(mx, my, fieldX, fieldY, 204, 34)) {
                if (currentMode == CurrentMode.CfgManager) listeningConfig = true;
                else listeningFriend = true;
                return true;
            }
            if (inside(mx, my, buttonX, fieldY, 88, 34)) {
                if (currentMode == CurrentMode.CfgManager) saveConfigFromInput(); else addFriendFromInput();
                return true;
            }
            int listTop = y + 82, listBottom = y + h - 14;
            if (currentMode == CurrentMode.CfgManager) {
                List<String> names = Managers.CONFIG.getConfigList();
                if (names != null) {
                    names.sort(String.CASE_INSENSITIVE_ORDER);
                    for (int i = 0; i < names.size(); i++) {
                        float rowY = listTop + i * 52 + managerScroll;
                        if (rowY + 46 < listTop || rowY > listBottom) continue;
                        if (inside(mx, my, x + w - 171, rowY + 9, 72, 28)) Managers.CONFIG.load(names.get(i));
                        else if (inside(mx, my, x + w - 91, rowY + 9, 75, 28)) {
                            Managers.CONFIG.delete(names.get(i));
                            loadConfigs();
                        }
                    }
                }
            } else {
                List<String> names = Managers.FRIEND.getFriends();
                for (int i = 0; i < names.size(); i++) {
                    float rowY = listTop + i * 52 + managerScroll;
                    if (rowY + 46 < listTop || rowY > listBottom) continue;
                    if (inside(mx, my, x + w - 91, rowY + 9, 75, 28)) {
                        Managers.FRIEND.removeFriend(names.get(i));
                        Managers.FRIEND.saveFriends();
                        loadFriends();
                        break;
                    }
                }
            }
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseReleased(net.minecraft.client.input.MouseButtonEvent event) {
        mouse_state = false;
        dragging = false;
        if (selectedButton != null) selectedButton.mouseReleased((int) toPanelX(event.x()), (int) toPanelY(event.y()), event.button());
        return super.mouseReleased(event);
    }

    @Override
    public boolean charTyped(net.minecraft.client.input.CharacterEvent event) {
        char character = (char) event.codepoint();
        if (searchFocused) {
            if (!Character.isISOControl(character)) {
                if (currentMode == CurrentMode.Modules) {
                    searchText += character;
                    searching = !searchText.isBlank();
                    rebuildModules();
                } else if (currentMode == CurrentMode.CfgManager) configText += character;
                else friendText += character;
            }
            return true;
        }
        if (selectedButton != null) selectedButton.charTyped(character, 0);
        return super.charTyped(event);
    }

    @Override
    public boolean keyPressed(net.minecraft.client.input.KeyEvent event) {
        int key = event.key();
        if (bindingModule != null) {
            if (key == GLFW.GLFW_KEY_ESCAPE || key == GLFW.GLFW_KEY_DELETE)
                bindingModule.setBind(-1, false, false);
            else
                bindingModule.setBind(key, false, false);
            bindingModule = null;
            return true;
        }
        if (key == GLFW.GLFW_KEY_ESCAPE) {
            if (searchFocused || listeningConfig || listeningFriend) {
                searchFocused = false;
                listeningConfig = false;
                listeningFriend = false;
                return true;
            }
            if (selectedButton != null && selectedButton.isCapturingInput()) {
                selectedButton.keyTyped(key);
                return true;
            }
            open_direction = false;
            return true;
        }
        if (event.modifiers() == GLFW.GLFW_MOD_CONTROL && key == GLFW.GLFW_KEY_F) {
            currentMode = CurrentMode.Modules;
            searchFocused = true;
            return true;
        }
        if (searchFocused) {
            if (key == GLFW.GLFW_KEY_BACKSPACE) {
                if (currentMode == CurrentMode.Modules) {
                    if (!searchText.isEmpty()) searchText = searchText.substring(0, searchText.length() - 1);
                    searching = !searchText.isBlank();
                    rebuildModules();
                } else if (currentMode == CurrentMode.CfgManager && !configText.isEmpty()) configText = configText.substring(0, configText.length() - 1);
                else if (currentMode == CurrentMode.FriendManager && !friendText.isEmpty()) friendText = friendText.substring(0, friendText.length() - 1);
                return true;
            }
            if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
                if (currentMode == CurrentMode.CfgManager) saveConfigFromInput();
                else if (currentMode == CurrentMode.FriendManager) addFriendFromInput();
                else searchFocused = false;
                return true;
            }
            return true;
        }
        if (selectedButton != null) selectedButton.keyTyped(key);
        return super.keyPressed(event);
    }

    private void saveConfigFromInput() {
        String name = configText.trim();
        if (!name.isEmpty()) {
            Managers.CONFIG.save(name);
            configText = "";
            listeningConfig = false;
            searchFocused = false;
            loadConfigs();
        }
    }

    private void addFriendFromInput() {
        String name = friendText.trim();
        if (!name.isEmpty() && !Managers.FRIEND.isFriend(name)) {
            Managers.FRIEND.addFriend(name);
            Managers.FRIEND.saveFriends();
            friendText = "";
            listeningFriend = false;
            searchFocused = false;
            loadFriends();
        }
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double horizontalAmount, double verticalAmount) {
        float amount = (float) (verticalAmount * 35);
        int x = (int) toPanelX(mouseX), y = (int) toPanelY(mouseY);
        if (currentMode == CurrentMode.Modules) {
            int bodyX = contentX(), bodyY = pageBodyY(), bodyW = contentWidth(), bodyH = pageBodyHeight();
            int listW = (bodyW - 14) / 2;
            if (inside(x, y, bodyX, bodyY, listW, bodyH)) {
                float visible = Math.max(1, bodyH - 96);
                float max = Math.max(0, visibleModules.size() * 43 - visible);
                moduleScroll = Math.clamp(moduleScroll + amount, -max, 0);
            } else if (inside(x, y, bodyX + listW + 14, bodyY, bodyW - listW - 14, bodyH)) {
                settingsScroll = Math.min(0, settingsScroll + amount);
            }
        } else if (currentMode != CurrentMode.Modules) {
            List<String> configs = currentMode == CurrentMode.CfgManager ? Managers.CONFIG.getConfigList() : null;
            int count = currentMode == CurrentMode.CfgManager ? (configs == null ? 0 : configs.size()) : Managers.FRIEND.getFriends().size();
            int visible = Math.max(1, pageBodyHeight() - 96);
            managerScroll = Math.clamp(managerScroll + amount, -Math.max(0, count * 52 - visible), 0);
        }
        return true;
    }

    private boolean inside(float x, float y, float left, float top, float w, float h) {
        return x >= left && y >= top && x <= left + w && y <= top + h;
    }

    private int headerSearchWidth() { return Math.min(222, Math.max(175, contentWidth() / 3)); }
    private int headerSearchX() { return contentX() + contentWidth() - 32 - headerSearchWidth() - 16; }
    private int headerCloseX() { return contentX() + contentWidth() - 32; }
    private int headerControlY() { return main_posY + 22 + 17; }
    private int tabY() { return main_posY + 96; }
    private int tabCellWidth() { return (contentWidth() - 20) / 3; }

    private void drawGaugeIcon(GuiGraphicsExtractor context, float x, float y, Color color) {
        int ink = color.getRGB();
        Render2DEngine.drawLine(x, y + 10, x + 3, y + 4, 1.4f, ink);
        Render2DEngine.drawLine(x + 3, y + 4, x + 9, y + 1, 1.4f, ink);
        Render2DEngine.drawLine(x + 9, y + 1, x + 15, y + 4, 1.4f, ink);
        Render2DEngine.drawLine(x + 15, y + 4, x + 18, y + 10, 1.4f, ink);
        Render2DEngine.drawLine(x + 4, y + 9, x + 11, y + 5, 1.4f, ink);
        Render2DEngine.drawRound(context.pose(), x + 9, y + 8, 3, 3, 1.5f, color);
    }

    public boolean isHoveringItem(float x, float y, float w, float h, float mouseX, float mouseY) {
        return inside(mouseX, mouseY, x, y, w, h);
    }

    public enum CurrentMode { Modules, CfgManager, FriendManager }
}
