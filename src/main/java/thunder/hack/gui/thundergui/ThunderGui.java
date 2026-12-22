package thunder.hack.gui.thundergui;

import org.lwjgl.glfw.GLFW;
import thunder.hack.ThunderHack;
import thunder.hack.core.Managers;
import thunder.hack.features.modules.Module;
import thunder.hack.features.modules.client.ThunderHackGui;
import thunder.hack.gui.clickui.ModuleButton;
import thunder.hack.gui.font.FontRenderers;
import thunder.hack.gui.thundergui.components.*;
import thunder.hack.utility.render.Render2DEngine;
import thunder.hack.utility.render.animation.EaseOutBack;

import java.awt.Color;
import java.io.File;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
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

    private static final Color SHELL = new Color(17, 19, 23, 250);
    private static final Color SIDEBAR = new Color(21, 23, 28, 248);
    private static final Color CARD = new Color(27, 30, 36, 248);
    private static final Color CARD_RAISED = new Color(35, 38, 45, 250);
    private static final Color LINE = new Color(255, 255, 255, 18);
    private static final Color MUTED = new Color(151, 158, 170);
    private static final Color TEXT = new Color(235, 238, 243);
    private static final Color ACCENT = new Color(204, 211, 221);

    static {
        INSTANCE = new ThunderGui();
    }

    // Kept for the legacy ThunderGui components, which still use the screen as their owner.
    public final ArrayList<ModulePlate> components = new ArrayList<>();
    public final CopyOnWriteArrayList<CategoryPlate> categories = new CopyOnWriteArrayList<>();
    public final ArrayList<SettingElement> settings = new ArrayList<>();
    public final CopyOnWriteArrayList<ConfigComponent> configs = new CopyOnWriteArrayList<>();
    public final CopyOnWriteArrayList<FriendComponent> friends = new CopyOnWriteArrayList<>();

    private final int main_width = 1000;
    private int main_height = 620;
    public int main_posX = 140;
    public int main_posY = 60;
    private float viewportScale = 1f;
    private float viewportX, viewportY;
    private boolean firstCenter = true;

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
        int y = 0;
        for (Module.Category category : Managers.MODULE.getCategories()) {
            categories.add(new CategoryPlate(category, main_posX + 20, main_posY + 126 + y));
            y += 34;
        }
    }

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
        int margin = 8;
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
        wavePhase += Math.max(0.1f, delta) * 0.08f;

        // Outer frame and sidebar use low contrast rims in the TF2 Internal glass style.
        Render2DEngine.drawRound(context.pose(), main_posX, main_posY, main_width, main_height, 18, new Color(0, 0, 0, 105));
        Render2DEngine.drawRound(context.pose(), main_posX, main_posY, main_width, main_height - 5, 16, SHELL);
        Render2DEngine.drawRound(context.pose(), main_posX + 1, main_posY + 1, main_width - 2, main_height - 7, 15, LINE);
        Render2DEngine.drawRound(context.pose(), main_posX + 2, main_posY + 2, main_width - 4, main_height - 9, 14, SHELL);
        Render2DEngine.drawRound(context.pose(), main_posX + 10, main_posY + 10, 184, main_height - 28, 13, SIDEBAR);

        renderSidebar(context, mx, my);
        renderHeader(context, mx, my);
        renderTabs(context, mx, my);
        if (currentMode == CurrentMode.Modules) renderModules(context, mx, my, delta);
        else renderManager(context, mx, my);
        renderFooter(context);
    }

    private void renderSidebar(GuiGraphicsExtractor context, int mx, int my) {
        int x = main_posX + 25, y = main_posY + 23;
        Render2DEngine.drawRound(context.pose(), x, y, 34, 34, 10, CARD_RAISED);
        FontRenderers.thglitch.drawString(context.pose(), "TH", x + 7, y + 11, TEXT.getRGB());
        FontRenderers.sf_bold.drawString(context.pose(), "THUNDERHACK", x + 44, y + 6, TEXT.getRGB());
        FontRenderers.sf_medium_mini.drawString(context.pose(), "REVIVE  /  " + ThunderHack.VERSION, x + 44, y + 21, MUTED.getRGB());

        FontRenderers.sf_medium_mini.drawString(context.pose(), "WORKSPACE", x + 2, main_posY + 83, MUTED.getRGB());
        for (CategoryPlate category : categories) category.render(context.pose(), mx, my);
        FontRenderers.sf_medium_mini.drawString(context.pose(), "FEEDBACK  ·  DANYAJOJO", x + 2, main_posY + main_height - 35, MUTED.getRGB());
    }

    private void renderHeader(GuiGraphicsExtractor context, int mx, int my) {
        int x = main_posX + 220, y = main_posY + 20;
        String title = currentMode == CurrentMode.Modules ? current_category.getName() : currentMode == CurrentMode.CfgManager ? "Configs" : "Friends";
        FontRenderers.sf_bold.drawString(context.pose(), title, x, y + 1, TEXT.getRGB());
        String subtitle = currentMode == CurrentMode.Modules
                ? visibleModules.size() + " modules  ·  right click a module to inspect settings"
                : currentMode == CurrentMode.CfgManager ? "Local profiles and saved settings" : "Player list and trusted contacts";
        FontRenderers.sf_medium.drawString(context.pose(), subtitle, x, y + 20, MUTED.getRGB());

        // Tiny live audio-wave inspired ornament from the TF2 menu preview.
        int waveX = main_posX + 572, waveY = main_posY + 28;
        for (int i = 0; i < 28; i++) {
            float h = 4 + (float) Math.abs(Math.sin(wavePhase + i * 0.31)) * 13;
            Render2DEngine.drawRound(context.pose(), waveX + i * 5, waveY + (17 - h) / 2, 2.4f, h, 1.2f,
                    new Color(210, 216, 226, 95 + (int) (Math.abs(Math.sin(wavePhase + i * .31)) * 130)));
        }

        int searchX = main_posX + 756, searchY = main_posY + 20;
        Render2DEngine.drawRound(context.pose(), searchX, searchY, 190, 30, 8, searchFocused ? CARD_RAISED : CARD);
        Render2DEngine.drawRound(context.pose(), searchX, searchY, 190, 30, 8, LINE);
        String shown = currentMode == CurrentMode.Modules
                ? (searchFocused ? searchText + "_" : (searchText.isEmpty() ? "Search modules" : searchText))
                : "LOCAL  /  " + (currentMode == CurrentMode.CfgManager ? "CONFIGS" : "FRIENDS");
        FontRenderers.sf_medium.drawString(context.pose(), shown, searchX + 12, searchY + 11,
                currentMode != CurrentMode.Modules || searchText.isEmpty() && !searchFocused ? MUTED.getRGB() : TEXT.getRGB());
        FontRenderers.sf_medium_mini.drawString(context.pose(), "CTRL  K", searchX + 146, searchY + 11, MUTED.getRGB());
        Render2DEngine.drawRound(context.pose(), main_posX + 958, main_posY + 21, 28, 28, 8,
                Render2DEngine.isHovered(mx, my, main_posX + 958, main_posY + 21, 28, 28) ? CARD_RAISED : CARD);
        FontRenderers.sf_medium.drawCenteredString(context.pose(), "×", main_posX + 972, main_posY + 28, TEXT.getRGB());
    }

    private void renderTabs(GuiGraphicsExtractor context, int mx, int my) {
        int x = main_posX + 215, y = main_posY + 70;
        Render2DEngine.drawRound(context.pose(), x, y, 426, 34, 9, CARD);
        renderTab(context, mx, my, x + 3, y + 3, 137, "Modules", CurrentMode.Modules);
        renderTab(context, mx, my, x + 143, y + 3, 137, "Configs", CurrentMode.CfgManager);
        renderTab(context, mx, my, x + 283, y + 3, 140, "Friends", CurrentMode.FriendManager);
        if (currentMode == CurrentMode.Modules) {
            int activeX = x + (currentMode == CurrentMode.Modules ? 3 : currentMode == CurrentMode.CfgManager ? 143 : 283);
            Render2DEngine.drawRound(context.pose(), activeX, y + 3, 137, 28, 7, CARD_RAISED);
            FontRenderers.sf_medium.drawCenteredString(context.pose(), "Modules", activeX + 68, y + 13, TEXT.getRGB());
        }
        if (currentMode == CurrentMode.CfgManager) {
            Render2DEngine.drawRound(context.pose(), x + 143, y + 3, 137, 28, 7, CARD_RAISED);
            FontRenderers.sf_medium.drawCenteredString(context.pose(), "Configs", x + 211, y + 13, TEXT.getRGB());
        }
        if (currentMode == CurrentMode.FriendManager) {
            Render2DEngine.drawRound(context.pose(), x + 283, y + 3, 140, 28, 7, CARD_RAISED);
            FontRenderers.sf_medium.drawCenteredString(context.pose(), "Friends", x + 353, y + 13, TEXT.getRGB());
        }
    }

    private void renderTab(GuiGraphicsExtractor context, int mx, int my, int x, int y, int w, String label, CurrentMode mode) {
        int color = currentMode == mode ? TEXT.getRGB() : MUTED.getRGB();
        FontRenderers.sf_medium.drawCenteredString(context.pose(), label, x + w / 2f, y + 10, color);
    }

    private void renderModules(GuiGraphicsExtractor context, int mx, int my, float delta) {
        int listX = main_posX + 215, listY = main_posY + 117, listW = 360, listH = 478;
        int detailX = main_posX + 589, detailY = listY, detailW = 397;
        drawCard(context, listX, listY, listW, listH);
        drawCard(context, detailX, detailY, detailW, listH);
        FontRenderers.sf_bold.drawString(context.pose(), "MODULES", listX + 17, listY + 17, TEXT.getRGB());
        FontRenderers.sf_medium_mini.drawString(context.pose(), visibleModules.size() + " FOUND", listX + listW - 66, listY + 19, MUTED.getRGB());

        float top = listY + 49, bottom = listY + listH - 12;
        Render2DEngine.addWindow(context.pose(), listX + 8, top, listX + listW - 8, bottom, 1);
        int rowX = listX + 12;
        for (int i = 0; i < visibleModules.size(); i++) {
            Module module = visibleModules.get(i);
            float rowY = top + i * 43 + moduleScroll;
            if (rowY + 36 < top || rowY > bottom) continue;
            boolean selected = module == selectedModule;
            boolean hovered = Render2DEngine.isHovered(mx, my, rowX, rowY, listW - 24, 36);
            Render2DEngine.drawRound(context.pose(), rowX, rowY, listW - 24, 36, 8,
                    selected ? new Color(47, 51, 59, 255) : hovered ? CARD_RAISED : new Color(0, 0, 0, 0));
            if (selected) Render2DEngine.drawRound(context.pose(), rowX + 1, rowY + 7, 2, 22, 1, ACCENT);
            FontRenderers.sf_medium.drawString(context.pose(), module.getName(), rowX + 12, rowY + 13, TEXT.getRGB());
            String state = bindingModule == module ? "PRESS KEY" : module.isEnabled() ? "ON" : "OFF";
            FontRenderers.sf_medium_mini.drawString(context.pose(), state, rowX + listW - 72, rowY + 14,
                    module.isEnabled() || bindingModule == module ? new Color(218, 228, 238).getRGB() : MUTED.getRGB());
            Render2DEngine.drawRound(context.pose(), rowX + listW - 48, rowY + 12, 24, 12, 6,
                    module.isEnabled() ? new Color(187, 198, 211, 230) : new Color(61, 65, 73, 255));
            Render2DEngine.drawRound(context.pose(), rowX + listW - (module.isEnabled() ? 32 : 46), rowY + 14, 8, 8, 4,
                    module.isEnabled() ? new Color(30, 34, 40) : new Color(169, 176, 187));
        }
        Render2DEngine.popWindow();

        FontRenderers.sf_bold.drawString(context.pose(), selectedModule == null ? "MODULE DETAILS" : selectedModule.getName().toUpperCase(), detailX + 18, detailY + 17, TEXT.getRGB());
        FontRenderers.sf_medium_mini.drawString(context.pose(), selectedModule == null ? "Choose a module from the list" : "SETTINGS  ·  MIDDLE CLICK TO BIND", detailX + 18, detailY + 36, MUTED.getRGB());
        Render2DEngine.drawRound(context.pose(), detailX + 15, detailY + 59, detailW - 30, 1, .5f, LINE);
        if (selectedButton != null) {
            selectedButton.setX(detailX + 15);
            selectedButton.setY(detailY + 70);
            selectedButton.setWidth(detailW - 30);
            selectedButton.setHeight(28);
            settingsScroll = Math.clamp(settingsScroll, -Math.max(0, (float) selectedButton.getElementsHeight() - (listH - 120)), 0);
            selectedButton.setElementScroll(settingsScroll);
            selectedButton.setClipBounds(detailY + 101, detailY + listH - 12);
            selectedButton.render(context, mx, my, delta);
        } else {
            FontRenderers.sf_medium.drawCenteredString(context.pose(), "No modules in this category", detailX + detailW / 2f, detailY + 230, MUTED.getRGB());
        }
    }

    private void renderManager(GuiGraphicsExtractor context, int mx, int my) {
        int x = main_posX + 215, y = main_posY + 117, w = 771, h = 478;
        drawCard(context, x, y, w, h);
        String label = currentMode == CurrentMode.CfgManager ? "SAVED CONFIGS" : "FRIEND LIST";
        FontRenderers.sf_bold.drawString(context.pose(), label, x + 18, y + 17, TEXT.getRGB());
        FontRenderers.sf_medium_mini.drawString(context.pose(), currentMode == CurrentMode.CfgManager
                ? "Select a profile to load it, or remove old profiles" : "Manage players on your trusted list", x + 18, y + 37, MUTED.getRGB());
        String field = currentMode == CurrentMode.CfgManager ? configText : friendText;
        boolean listening = currentMode == CurrentMode.CfgManager ? listeningConfig : listeningFriend;
        String placeholder = currentMode == CurrentMode.CfgManager ? "New config name" : "Minecraft username";
        int fieldX = x + w - 260, fieldY = y + 15;
        Render2DEngine.drawRound(context.pose(), fieldX, fieldY, 175, 31, 8, CARD_RAISED);
        FontRenderers.sf_medium.drawString(context.pose(), listening ? field + "_" : field.isEmpty() ? placeholder : field, fieldX + 11, fieldY + 11,
                field.isEmpty() && !listening ? MUTED.getRGB() : TEXT.getRGB());
        int buttonX = x + w - 76;
        Render2DEngine.drawRound(context.pose(), buttonX, fieldY, 60, 31, 8, new Color(192, 201, 213, 230));
        FontRenderers.sf_medium.drawCenteredString(context.pose(), currentMode == CurrentMode.CfgManager ? "SAVE" : "ADD", buttonX + 30, fieldY + 11, new Color(27, 30, 35).getRGB());
        Render2DEngine.drawRound(context.pose(), x + 16, y + 59, w - 32, 1, .5f, LINE);

        int listTop = y + 72, listBottom = y + h - 12;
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
                    drawManagerRow(context, x + 16, rowY, w - 32, 42, active);
                    FontRenderers.sf_medium.drawString(context.pose(), name, x + 31, rowY + 9, TEXT.getRGB());
                    FontRenderers.sf_medium_mini.drawString(context.pose(), active ? "CURRENT PROFILE" : "LOCAL PROFILE", x + 31, rowY + 25, MUTED.getRGB());
                    buttonPill(context, x + w - 141, rowY + 8, 65, "LOAD", mx, my);
                    buttonPill(context, x + w - 68, rowY + 8, 52, "DELETE", mx, my);
                }
            }
        } else {
            List<String> names = Managers.FRIEND.getFriends();
            for (int i = 0; i < names.size(); i++) {
                String name = names.get(i);
                float rowY = listTop + i * 52 + managerScroll;
                if (rowY + 42 < listTop || rowY > listBottom) continue;
                drawManagerRow(context, x + 16, rowY, w - 32, 42, false);
                Render2DEngine.drawRound(context.pose(), x + 31, rowY + 10, 22, 22, 7, CARD_RAISED);
                FontRenderers.sf_medium.drawCenteredString(context.pose(), name.isEmpty() ? "?" : name.substring(0, 1).toUpperCase(), x + 42, rowY + 17, TEXT.getRGB());
                FontRenderers.sf_medium.drawString(context.pose(), name, x + 64, rowY + 15, TEXT.getRGB());
                buttonPill(context, x + w - 88, rowY + 8, 72, "REMOVE", mx, my);
            }
        }
        Render2DEngine.popWindow();
    }

    private void drawManagerRow(GuiGraphicsExtractor context, int x, float y, int w, int h, boolean active) {
        Render2DEngine.drawRound(context.pose(), x, y, w, h, 9, active ? new Color(43, 48, 56, 255) : CARD_RAISED);
        if (active) Render2DEngine.drawRound(context.pose(), x + 1, y + 9, 2, 24, 1, ACCENT);
    }

    private void buttonPill(GuiGraphicsExtractor context, int x, float y, int w, String label, int mx, int my) {
        boolean hovered = Render2DEngine.isHovered(mx, my, x, y, w, 26);
        Render2DEngine.drawRound(context.pose(), x, y, w, 26, 7, hovered ? new Color(68, 73, 83, 255) : new Color(47, 51, 59, 255));
        FontRenderers.sf_medium_mini.drawCenteredString(context.pose(), label, x + w / 2f, y + 9, TEXT.getRGB());
    }

    private void drawCard(GuiGraphicsExtractor context, int x, int y, int w, int h) {
        Render2DEngine.drawRound(context.pose(), x, y, w, h, 13, LINE);
        Render2DEngine.drawRound(context.pose(), x + 1, y + 1, w - 2, h - 2, 12, CARD);
    }

    private void renderFooter(GuiGraphicsExtractor context) {
        String config = Managers.CONFIG.currentConfig == null ? "none" : Managers.CONFIG.currentConfig.getName();
        FontRenderers.sf_medium_mini.drawString(context.pose(), "PROFILE  " + config.toUpperCase(), main_posX + main_width - 184, main_posY + main_height - 24, MUTED.getRGB());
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
        if (inside(mx, my, main_posX + 958, main_posY + 21, 28, 28)) {
            open_direction = false;
            return true;
        }
        if (currentMode == CurrentMode.Modules && inside(mx, my, main_posX + 756, main_posY + 20, 190, 30)) {
            searchFocused = true;
            if (currentMode != CurrentMode.Modules) {
                if (currentMode == CurrentMode.CfgManager) listeningConfig = true;
                else listeningFriend = true;
            }
            return true;
        }
        if (button == 0 && inside(mx, my, main_posX + 8, main_posY + 8, main_width - 16, 54)
                && !inside(mx, my, main_posX + 756, main_posY + 20, 190, 30)) {
            dragging = true;
            dragOffsetX = mx - main_posX;
            dragOffsetY = my - main_posY;
            return true;
        }
        if (inside(mx, my, main_posX + 215, main_posY + 70, 426, 34)) {
            int relative = mx - (main_posX + 215);
            currentMode = relative < 143 ? CurrentMode.Modules : relative < 283 ? CurrentMode.CfgManager : CurrentMode.FriendManager;
            searchFocused = false;
            managerScroll = 0;
            return true;
        }
        if (currentMode == CurrentMode.Modules) {
            for (CategoryPlate category : categories) {
                if (inside(mx, my, category.getPosX(), category.getPosY(), 154, 28)) {
                    current_category = category.getCategory();
                    new_category = current_category;
                    searchText = "";
                    searching = false;
                    rebuildModules();
                    return true;
                }
            }
            int listX = main_posX + 227, listY = main_posY + 166, listW = 336;
            for (int i = 0; i < visibleModules.size(); i++) {
                float rowY = listY + i * 43 + moduleScroll;
                if (rowY + 36 < listY || rowY > main_posY + 117 + 466) continue;
                if (!inside(mx, my, listX, rowY, listW, 36)) continue;
                Module module = visibleModules.get(i);
                if (button == 1) selectModule(module);
                else if (button == 0) module.toggle();
                else if (button == 2) {
                    selectModule(module);
                    bindingModule = module;
                }
                return true;
            }
            if (selectedButton != null && inside(mx, my, main_posX + 589, main_posY + 117, 397, 478)) {
                selectedButton.mouseClicked(mx, my, button);
                return true;
            }
        } else {
            int x = main_posX + 215, y = main_posY + 117, w = 771;
            int fieldX = x + w - 260, fieldY = y + 15, buttonX = x + w - 76;
            if (inside(mx, my, fieldX, fieldY, 175, 31)) {
                if (currentMode == CurrentMode.CfgManager) listeningConfig = true;
                else listeningFriend = true;
                return true;
            }
            if (inside(mx, my, buttonX, fieldY, 60, 31)) {
                if (currentMode == CurrentMode.CfgManager) saveConfigFromInput(); else addFriendFromInput();
                return true;
            }
            int listTop = y + 72;
            if (currentMode == CurrentMode.CfgManager) {
                List<String> names = Managers.CONFIG.getConfigList();
                if (names != null) {
                    names.sort(String.CASE_INSENSITIVE_ORDER);
                    for (int i = 0; i < names.size(); i++) {
                    float rowY = listTop + i * 52 + managerScroll;
                    if (rowY + 42 < listTop || rowY > y + 466) continue;
                    if (inside(mx, my, x + w - 141, rowY + 8, 65, 26)) Managers.CONFIG.load(names.get(i));
                    else if (inside(mx, my, x + w - 68, rowY + 8, 52, 26)) { Managers.CONFIG.delete(names.get(i)); loadConfigs(); }
                    }
                }
            } else {
                List<String> names = Managers.FRIEND.getFriends();
                for (int i = 0; i < names.size(); i++) {
                    float rowY = listTop + i * 52 + managerScroll;
                    if (rowY + 42 < listTop || rowY > y + 466) continue;
                    if (inside(mx, my, x + w - 88, rowY + 8, 72, 26)) {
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
        if (event.modifiers() == GLFW.GLFW_MOD_CONTROL && key == GLFW.GLFW_KEY_K) {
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
        if (currentMode == CurrentMode.Modules && inside(x, y, main_posX + 215, main_posY + 117, 360, 478)) {
            float max = Math.max(0, visibleModules.size() * 43 - 415);
            moduleScroll = Math.clamp(moduleScroll + amount, -max, 0);
        } else if (currentMode == CurrentMode.Modules && inside(x, y, main_posX + 589, main_posY + 117, 397, 478)) {
            settingsScroll = Math.min(0, settingsScroll + amount);
        } else if (currentMode != CurrentMode.Modules) {
            List<String> configs = currentMode == CurrentMode.CfgManager ? Managers.CONFIG.getConfigList() : null;
            int count = currentMode == CurrentMode.CfgManager ? (configs == null ? 0 : configs.size()) : Managers.FRIEND.getFriends().size();
            managerScroll = Math.clamp(managerScroll + amount, -Math.max(0, count * 52 - (main_height - 190)), 0);
        }
        return true;
    }

    private boolean inside(float x, float y, float left, float top, float w, float h) {
        return x >= left && y >= top && x <= left + w && y <= top + h;
    }

    public boolean isHoveringItem(float x, float y, float w, float h, float mouseX, float mouseY) {
        return inside(mouseX, mouseY, x, y, w, h);
    }

    public enum CurrentMode { Modules, CfgManager, FriendManager }
}
