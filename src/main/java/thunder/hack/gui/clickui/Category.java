package thunder.hack.gui.clickui;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.resources.Identifier;
import thunder.hack.ThunderHack;
import thunder.hack.core.manager.client.ModuleManager;
import thunder.hack.features.modules.Module;
import thunder.hack.features.modules.client.BaritoneSettings;
import thunder.hack.features.modules.client.ClickGui;
import thunder.hack.features.modules.client.HudEditor;
import thunder.hack.gui.clickui.impl.SearchBar;
import thunder.hack.gui.font.FontRenderers;
import thunder.hack.utility.render.Render2DEngine;
import thunder.hack.utility.render.animation.AnimationUtility;

import java.awt.*;
import java.util.ArrayList;
import java.util.List;

public class Category extends AbstractCategory {
    private final Identifier ICON;

    private boolean scrollHover;
    private final List<AbstractButton> buttons;

    public float catHeight;

    public Category(Module.Category category, ArrayList<Module> features, float x, float y, float width, float height) {
        super(category.getName(), x, y, width, height);
        buttons = new ArrayList<>();
        ICON = Identifier.fromNamespaceAndPath("thunderhack", "textures/gui/headers/" + (Module.Category.isCustomCategory(category) ? "stock" : category.getName().toLowerCase()) + ".png");

        if (category.getName().equals("Client"))
            buttons.add(new SearchBar());

        features.forEach(feature -> {
            if (!(feature instanceof BaritoneSettings) || ThunderHack.baritone)
                buttons.add(new ModuleButton(feature));
        });
    }

    @Override
    public void init() {
        buttons.forEach(AbstractButton::init);
    }

    @Override
    public void render(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);

        setWidth(ModuleManager.clickGui.moduleWidth.getValue());

        scrollHover = Render2DEngine.isHovered(mouseX, mouseY, getX(), getY() + height, width, catHeight + 20);

        context.pose().pushMatrix();

        boolean popStack = false;
        double buttonsHeight = getButtonsHeight();

        float height1;
        if (ModuleManager.clickGui.scrollMode.getValue() == ClickGui.scrollModeEn.Old || buttonsHeight < ModuleManager.clickGui.catHeight.getValue())
            height1 = (float) buttonsHeight;
        else
            height1 = (float) ((ModuleManager.clickGui.catHeight.getValue()));

        catHeight = AnimationUtility.fast(catHeight, height1, 30f);
        moduleOffset = Math.clamp(moduleOffset, Math.min(0f, height1 - (float) buttonsHeight), 0f);

        Color m1 = HudEditor.getColor(270);
        Color m2 = HudEditor.getColor(0);
        Color m3 = HudEditor.getColor(180);
        Color m4 = HudEditor.getColor(90);
        float radius = Math.min(5f, Math.max(2f, HudEditor.hudRound.getValue()));

        if (isOpen()) {
            Render2DEngine.drawFlatHudBase(context.pose(), getX() + 3, getY() + height - 6, width - 6, catHeight, radius);
            Render2DEngine.drawRound(context.pose(), getX() + 3, getY() + height - 6, width - 6, catHeight, radius, new Color(255, 255, 255, 10));

            if (!(ModuleManager.clickGui.scrollMode.getValue() == ClickGui.scrollModeEn.Old || buttonsHeight < ModuleManager.clickGui.catHeight.getValue())) {
                Render2DEngine.addWindow(context.pose(), getX() + 3, getY() + height - 6, getX() + 3 + width - 6, (getY() + height - 6) + (float) ((ModuleManager.clickGui.catHeight.getValue())), 1f);
                popStack = true;
            }

            /* blurred decorative shadow removed for responsiveness */
            for (AbstractButton button : buttons) {
                if (button instanceof ModuleButton mb && SearchBar.listening && !mb.module.getName().toLowerCase().contains(SearchBar.moduleName.toLowerCase()))
                    continue;

                // Advance layout even for rows that are currently outside the viewport.
                // Otherwise clipped rows can stay stuck at their old expanded positions.
                if (button instanceof ModuleButton)
                    button.setOffset(AnimationUtility.fast(button.offsetY, button.target_offset, 20f));
                button.setY(getY() + height + moduleOffset);
                button.setX(getX() + 2);
                button.setWidth(width - 4);
                button.setHeight(ModuleManager.clickGui.moduleHeight.getValue());
                float visibleTop = popStack ? getY() + height : 0;
                float visibleBottom = popStack ? visibleTop + catHeight
                        : net.minecraft.client.Minecraft.getInstance().getWindow().getGuiScaledHeight() / context.pose().m11();
                if (button instanceof ModuleButton mb)
                    mb.setClipBounds(visibleTop, visibleBottom);
                float contentBottom = button.getY() + button.getHeight();
                if (button instanceof ModuleButton mb && mb.isOpen())
                    contentBottom += (float) mb.getElementsHeight();
                if (contentBottom < visibleTop || button.getY() > visibleBottom)
                    continue;
                button.render(context, mouseX, mouseY, delta);
            }

            if (popStack && buttonsHeight > height1 + 1) {
                float trackX = getX() + width - 5.5f;
                float trackY = getY() + height - 5;
                float trackHeight = Math.max(12f, height1 - 2);
                float thumbHeight = Math.max(18f, trackHeight * (height1 / (float) buttonsHeight));
                float maxScroll = Math.max(1f, (float) buttonsHeight - height1);
                float thumbY = trackY + (trackHeight - thumbHeight) * (-moduleOffset / maxScroll);
                Render2DEngine.drawRound(context.pose(), trackX, trackY, 2f, trackHeight, 1f, new Color(255, 255, 255, 22));
                Render2DEngine.drawRound(context.pose(), trackX, thumbY, 2f, thumbHeight, 1f, Render2DEngine.applyOpacity(HudEditor.getColor(0), 0.9f));
            }
        }

        if (popStack)
            Render2DEngine.popWindow();

        Render2DEngine.drawFlatHudBase(context.pose(), getX() + 2, getY() - 5, width - 4, height, radius);
        if (hovered)
            Render2DEngine.drawRound(context.pose(), getX() + 2, getY() - 5, width - 4, height, radius, new Color(255, 255, 255, 14));

        if (isOpen())
            Render2DEngine.drawRound(context.pose(), getX() + 7, getY() - 1.5f, 2f, height - 7, 1f, HudEditor.getColor(0));

        Render2DEngine.setTexture(ICON);
        Render2DEngine.renderGradientTexture(context.pose(), getX() + 13, getY() - 1.5f, 12, 12,
                0, 0, 256, 256, 256, 256, m1, m2, m3, m4);

        /* blurred decorative shadow removed for responsiveness */

        FontRenderers.sf_bold.drawString(context.pose(), getName(), getX() + 30, getY() + 2.5f, new Color(-1).getRGB());
        context.pose().popMatrix();
        updatePosition();
    }

    @Override
    public void mouseClicked(int mouseX, int mouseY, int button) {

        if (button == 1 && hovered) {
            setOpen(!isOpen());
        }
        super.mouseClicked(mouseX, mouseY, button);

        if (isOpen() && scrollHover)
            buttons.forEach(b -> b.mouseClicked(mouseX, mouseY, button));
    }

    @Override
    public void mouseReleased(int mouseX, int mouseY, int button) {
        super.mouseReleased(mouseX, mouseY, button);
        if (isOpen())
            buttons.forEach(b -> b.mouseReleased(mouseX, mouseY, button));
    }

    @Override
    public boolean keyTyped(int keyCode) {
        if (isOpen()) {
            for (AbstractButton button : buttons) {
                button.keyTyped(keyCode);
            }
        }
        return false;
    }

    @Override
    boolean isCapturingKeys() {
        return isOpen() && buttons.stream().anyMatch(button -> button instanceof ModuleButton module && module.isCapturingKeys());
    }

    @Override
    public void charTyped(char key, int keyCode) {
        if (isOpen()) {
            for (AbstractButton button : buttons) {
                button.charTyped(key, keyCode);
            }
        }
    }

    @Override
    public void onClose() {
        super.onClose();
        buttons.forEach(AbstractButton::onGuiClosed);
    }

    @Override
    public void tick() {
        buttons.forEach(AbstractButton::tick);
    }

    private void updatePosition() {
        float offsetY = 0;
        float openY = 0;
        for (AbstractButton button : buttons) {
            if (button instanceof ModuleButton mb && SearchBar.listening && !mb.module.getName().toLowerCase().contains(SearchBar.moduleName.toLowerCase())) {
                continue;
            }
            button.setTargetOffset(offsetY);
            if (button instanceof ModuleButton mbutton) {
                if (mbutton.isOpen()) {
                    for (AbstractElement element : mbutton.getElements()) {
                        if (element.isVisible())
                            offsetY += element.getHeight();
                    }
                    offsetY += 2f;
                }
            }
            offsetY += button.getHeight() + openY;
        }
    }

    @Override
    public void hudClicked(Module module) {
        for (AbstractButton button : buttons) {
            if (button instanceof ModuleButton mbutton && mbutton.module == module)
                mbutton.setOpen(true);
        }
    }

    public double getButtonsHeight() {
        double height = 8;
        for (AbstractButton button : buttons) {
            if (button instanceof ModuleButton mb && SearchBar.listening && !mb.module.getName().toLowerCase().contains(SearchBar.moduleName.toLowerCase()))
                continue;

            if (button instanceof ModuleButton mbutton) {
                if (mbutton.isOpen())
                    height += 2f + mbutton.getElementsHeight();
            }

            height += button.getHeight();
        }
        return height;
    }
}
