package thunder.hack.gui.clickui;

import com.mojang.blaze3d.platform.InputConstants;
import org.jetbrains.annotations.NotNull;
import org.lwjgl.glfw.GLFW;
import thunder.hack.core.Managers;
import thunder.hack.core.manager.client.ModuleManager;
import thunder.hack.features.cmd.Command;
import thunder.hack.features.hud.impl.TargetHud;
import thunder.hack.features.modules.Module;
import thunder.hack.features.modules.client.ClickGui;
import thunder.hack.features.modules.client.HudEditor;
import thunder.hack.gui.clickui.impl.*;
import thunder.hack.gui.font.FontRenderers;
import thunder.hack.gui.misc.DialogScreen;
import thunder.hack.setting.Setting;
import thunder.hack.setting.impl.*;
import thunder.hack.utility.render.Render2DEngine;
import thunder.hack.utility.render.Render3DEngine;
import thunder.hack.utility.render.TextureStorage;
import thunder.hack.utility.render.animation.AnimationUtility;
import thunder.hack.utility.render.animation.GearAnimation;

import java.awt.*;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.language.I18n;

import static thunder.hack.features.modules.Module.mc;
import static thunder.hack.features.modules.client.ClientSettings.isRu;
import static thunder.hack.utility.render.animation.AnimationUtility.fast;

public class ModuleButton extends AbstractButton {
    private final List<AbstractElement> elements;
    public final Module module;
    private boolean open;
    private boolean hovered, prevHovered;
    private float animation, animation2;
    float category_animation = 0f;
    int ticksOpened;

    private final GearAnimation gearAnimation = new GearAnimation();

    private boolean binding = false;
    private boolean holdbind = false;
    private float clipTop;
    private float clipBottom = Float.POSITIVE_INFINITY;
    private float visibleTop = Float.NEGATIVE_INFINITY;
    private float visibleBottom = Float.POSITIVE_INFINITY;
    private float elementScroll;
    private boolean glassStyle;

    public ModuleButton(Module module) {
        this.module = module;
        elements = new ArrayList<>();

        for (Setting setting : module.getSettings()) {

            if (setting.getValue() instanceof Boolean && !setting.getName().equals("Enabled") && !setting.getName().equals("Drawn")) {
                elements.add(new BooleanElement(setting));
            } else if (setting.getValue() instanceof ColorSetting) {
                elements.add(new ColorPickerElement(setting));
            } else if (setting.getValue() instanceof BooleanSettingGroup) {
                elements.add(new BooleanParentElement(setting));
            } else if (setting.isNumberSetting() && setting.hasRestriction()) {
                elements.add(new SliderElement(setting));
            } else if (setting.getValue() instanceof ItemSelectSetting) {
                elements.add(new ItemSelectElement(setting));
            } else if (setting.getValue() instanceof SettingGroup) {
                elements.add(new ParentElement(setting));
            } else if (setting.isEnumSetting() && !(setting.getValue() instanceof PositionSetting)) {
                elements.add(new ModeElement(setting));
            } else if (setting.getValue() instanceof Bind && !setting.getName().equals("Keybind")) {
                elements.add(new BindElement(setting));
            } else if ((setting.getValue() instanceof String || setting.getValue() instanceof Character) && !setting.getName().equalsIgnoreCase("displayName")) {
                elements.add(new StringElement(setting));
            }
        }
    }

    public void init() {
        elements.forEach(AbstractElement::init);
    }

    public void render(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
        hovered = Render2DEngine.isHovered(mouseX, mouseY, x, y, width, height);
        animation = fast(animation, module.isEnabled() ? 1 : 0, 8f);
        animation2 = fast(animation2, 1f, 10f);

        if (hovered) {
            if (!prevHovered)
                Managers.SOUND.playScroll();
            ClickGUI.currentDescription = I18n.get(module.getDescription());
        }

        prevHovered = hovered;

        float ix = x + 5;
        float iy = y + height / 2f - 3f;

        float offsetY = 0;

        if (isOpen()) {
            if (glassStyle) {
                Render2DEngine.drawGradientRound(context.pose(), x + 3, y + 1, width - 6, height + (float) getElementsHeight() + 1,
                        10, new Color(28, 29, 31), new Color(28, 29, 31), new Color(42, 43, 46), new Color(42, 43, 46));
                Render2DEngine.drawRound(context.pose(), x + 3, y + 1, width - 6, height + (float) getElementsHeight() + 1,
                        10, new Color(255, 255, 255, 24));
            } else {
                Render2DEngine.drawGuiBase(context.pose(), x + 4, y + 2f, width - 8, height + (float) getElementsHeight(), 1f, 0);
            }
            Render2DEngine.addWindow(context.pose(), new Render2DEngine.Rectangle(x + 1, y + height - 2, width + x - 2, (float) (height + y + 1f + getElementsHeight())));

            if (!glassStyle && mc.player != null && ModuleManager.clickGui.gear.getValue().isEnabled()) {
                Render2DEngine.addWindow(context.pose(), new Render2DEngine.Rectangle(x, y + height + 1, (width) + x + 6, (float) ((height) + y + 1f + getElementsHeight())));
                float px = x + 4 + (width - 8) / 2f;
                float py = y + 12f + (height + (float) getElementsHeight()) / 2f;
                int gScale = ModuleManager.clickGui.gearScale.getValue();
                context.pose().pushMatrix();
                context.pose().translate(px, py);
                context.pose().rotate((float) Math.toRadians(gearAnimation.getValue()));
                context.pose().translate(-px, -py);
                Render2DEngine.setTexture(TextureStorage.Gear);


                Render2DEngine.renderGradientTexture(context.pose(), px - gScale / 2f, py - gScale / 2f, gScale, gScale, 0, 0, gScale, gScale, gScale, gScale,
                        Render2DEngine.injectAlpha(HudEditor.getColor(270).darker(), 110),
                        Render2DEngine.injectAlpha(HudEditor.getColor(0).darker(), 110),
                        Render2DEngine.injectAlpha(HudEditor.getColor(180).darker(), 110),
                        Render2DEngine.injectAlpha(HudEditor.getColor(90).darker(), 110));

                context.pose().translate(px, py);
                context.pose().rotate((float) Math.toRadians((float) Render2DEngine.interpolate(mc.player.tickCount - 1, mc.player.tickCount, Render3DEngine.getTickDelta()) * -4f));
                context.pose().translate(-px, -py);
                context.pose().popMatrix();
                Render2DEngine.popWindow();
            }

            if (Render2DEngine.isHovered(mouseX, mouseY, x + 4, y + height - 12f, width - 8, height + (float) getElementsHeight())) {
                /* blurred decorative shadow removed for responsiveness */
            }

            for (AbstractElement element : elements) {
                if (!element.isVisible())
                    continue;

                element.setOffsetY(offsetY);
                element.setX(x);
                element.setY(y + height + 2 + elementScroll);
                element.setWidth(width);
                element.setHeight(13);

                if (element instanceof ColorPickerElement picker)
                    element.setHeight(picker.getHeight());

                else if (element instanceof SliderElement)
                    element.setHeight(18);

                if (element instanceof ModeElement combobox) {
                    combobox.setWHeight(13);
                    if (combobox.isOpen()) {
                        element.setHeight(13 + (combobox.getSetting().getModes().length * 12));
                    } else element.setHeight(13);
                }
                offsetY += element.getHeight();
            }

            context.pose().pushMatrix();
            TargetHud.sizeAnimation(context.pose(), x + width / 2f + 6, y + height / 2f - 12, ticksOpened < 5 ? Math.clamp(category_animation / offsetY, 0f, 1f) : 1f);
            elements.forEach(e -> {
                if (e.isVisible() && e.getY() + e.getHeight() >= clipTop && e.getY() <= clipBottom)
                    e.render(context, mouseX, mouseY, delta);
            });
            context.pose().popMatrix();

            /* blurred decorative shadow removed for responsiveness */
            if (!module.isEnabled() && !glassStyle)
                Render2DEngine.draw2DGradientRect(context.pose(), x + 4, y + height - 1f, x + 3f + width - 7f, 3f + y + height, Render2DEngine.applyOpacity(HudEditor.getColor(0), 0), HudEditor.getColor(0), Render2DEngine.applyOpacity(HudEditor.getColor(90), 0), HudEditor.getColor(90));
            Render2DEngine.popWindow();
        } else {
            if (hovered) {
                Render2DEngine.addWindow(context.pose(), x + 1, y, x + width - 2, y + height, 1.);
                /* blurred decorative shadow removed for responsiveness */
                Render2DEngine.popWindow();
            }
        }

        category_animation = fast(category_animation, offsetY, 20);

        if (glassStyle) {
            Color top = module.isEnabled() ? new Color(224, 225, 227) : new Color(45, 46, 49);
            Color bottom = module.isEnabled() ? new Color(194, 195, 197) : new Color(33, 34, 37);
            Render2DEngine.drawGradientRound(context.pose(), x + 4, y + 1, width - 8, height - 2, 10,
                    bottom, bottom, top, top);
            Render2DEngine.drawRound(context.pose(), x + 4, y + 1, width - 8, height - 2, 10,
                    new Color(255, 255, 255, module.isEnabled() ? 130 : 27));
        } else if (animation < 0.05)
            Render2DEngine.drawRect(context.pose(), x + 4f, y + 1f, width - 8, height - 2, Render2DEngine.applyOpacity(HudEditor.plateColor.getValue().getColorObject().darker(), 0.15f));
        else {

            switch (ModuleManager.clickGui.gradientMode.getValue()) {
                case both -> {
                    Render2DEngine.draw2DGradientRect(context.pose(), x + 4, y + 1f, x + 4 + width - 8, y + 1f + height - 2,
                            Render2DEngine.applyOpacity(HudEditor.getColor(270), animation * 2f),
                            Render2DEngine.applyOpacity(HudEditor.getColor(0), animation * 2f),
                            Render2DEngine.applyOpacity(HudEditor.getColor(180), animation),
                            Render2DEngine.applyOpacity(HudEditor.getColor(90), animation));
                }
                case UpsideDown -> {
                    Render2DEngine.draw2DGradientRect(context.pose(), x + 4, y + 1f, x + 4 + width - 8, y + 1f + height - 2,
                            Render2DEngine.applyOpacity(HudEditor.getColor(270), animation * 2f),
                            Render2DEngine.applyOpacity(HudEditor.getColor(0), animation * 2f),
                            Render2DEngine.applyOpacity(HudEditor.getColor(270), animation),
                            Render2DEngine.applyOpacity(HudEditor.getColor(0), animation));
                }
                case LeftToRight -> {
                    Render2DEngine.draw2DGradientRect(context.pose(), x + 4, y + 1f, x + 4 + width - 8, y + 1f + height - 2,
                            Render2DEngine.applyOpacity(HudEditor.getColor(270), animation * 2f),
                            Render2DEngine.applyOpacity(HudEditor.getColor(270), animation * 2f),
                            Render2DEngine.applyOpacity(HudEditor.getColor(0), animation),
                            Render2DEngine.applyOpacity(HudEditor.getColor(0), animation));
                }
            }
        }

        if (!module.getBind().getBind().equalsIgnoreCase("none") && !binding)
            FontRenderers.sf_medium_modules.drawString(context.pose(), getSbind(), x + width - 11 - FontRenderers.sf_medium_modules.getStringWidth(getSbind()), y + 6,
                    glassStyle ? new Color(module.isEnabled() ? 30 : 190, module.isEnabled() ? 31 : 191, module.isEnabled() ? 33 : 194).getRGB() : module.isEnabled() ? HudEditor.textColor2.getValue().getColor() : HudEditor.textColor.getValue().getColor());

        if (binding)
            FontRenderers.sf_medium_modules.drawString(context.pose(), holdbind ? (ChatFormatting.GRAY + "Toggle / " + ChatFormatting.RESET + "Hold") : (ChatFormatting.RESET + "Toggle " + ChatFormatting.GRAY + "/ Hold"), x + width - 11 - FontRenderers.sf_medium_modules.getStringWidth("Toggle/Hold"), iy + 2,
                    glassStyle ? new Color(35, 36, 38).getRGB() : Render2DEngine.applyOpacity(Color.WHITE.getRGB(), animation2));

        if (hovered && InputConstants.isKeyDown(mc.getWindow(), InputConstants.KEY_LSHIFT)) {
            FontRenderers.sf_medium_modules.drawString(context.pose(), "Drawn " + (module.isDrawn() ? ChatFormatting.GREEN + "TRUE" : ChatFormatting.RED + "FALSE"), ix + 1f, iy + 2, module.isEnabled() ? HudEditor.textColor2.getValue().getColor() : HudEditor.textColor.getValue().getColor());
        } else {
            if (binding)
                FontRenderers.sf_medium_modules.drawString(context.pose(), "PressKey", ix, iy + 2,
                        glassStyle ? new Color(35, 36, 38).getRGB() : module.isEnabled() ? Render2DEngine.applyOpacity(HudEditor.textColor2.getValue().getColor(), animation2) : Render2DEngine.applyOpacity(HudEditor.textColor.getValue().getColor(), animation2));
            else {
                if (glassStyle)
                    FontRenderers.sf_medium_modules.drawString(context.pose(), module.getName(), ix + 2, iy + 2,
                            module.isEnabled() ? new Color(31, 32, 34).getRGB() : new Color(218, 219, 221).getRGB());
                else if (ModuleManager.clickGui.textSide.getValue() == ClickGui.TextSide.Left)
                    FontRenderers.sf_medium_modules.drawString(context.pose(), module.getName(), ix + 2, iy + 2, module.isEnabled() ? HudEditor.textColor2.getValue().getColor() : HudEditor.textColor.getValue().getColor());
                else
                    FontRenderers.sf_medium_modules.drawCenteredString(context.pose(), module.getName(), ix + getWidth() / 2 - 4, iy + 2, module.isEnabled() ? HudEditor.textColor2.getValue().getColor() : HudEditor.textColor.getValue().getColor());
            }
        }
    }

    @NotNull
    private String getSbind() {
        String sbind = module.getBind().getBind();
        if (sbind.equals("LEFT_CONTROL")) {
            sbind = "LCtrl";
        }
        if (sbind.equals("RIGHT_CONTROL")) {
            sbind = "RCtrl";
        }
        if (sbind.equals("LEFT_SHIFT")) {
            sbind = "LShift";
        }
        if (sbind.equals("RIGHT_SHIFT")) {
            sbind = "RShift";
        }
        if (sbind.equals("LEFT_ALT")) {
            sbind = "LAlt";
        }
        if (sbind.equals("RIGHT_ALT")) {
            sbind = "RAlt";
        }
        return sbind;
    }

    public void mouseClicked(int mouseX, int mouseY, int button) {
        if (binding) {
            if (mouseX > x + 56 && mouseX < x + 67 && mouseY > y && mouseY < y + height) {
                holdbind = false;
                module.getBind().setHold(false);
                return;
            }
            if (mouseX > x + 78 && mouseX < x + 88 && mouseY > y && mouseY < y + height) {
                holdbind = true;
                module.getBind().setHold(true);
                return;
            }
            module.setBind(button, true, holdbind);
            binding = false;
        }

        if (hovered) {
            if (InputConstants.isKeyDown(mc.getWindow(), InputConstants.KEY_LSHIFT) && button == 0) {
                module.setDrawn(!module.isDrawn());
                return;
            }

            if (InputConstants.isKeyDown(mc.getWindow(), InputConstants.KEY_DELETE) && button == 0) {
                DialogScreen dialogScreen = new DialogScreen(
                        TextureStorage.questionPic,
                        isRu() ? "Сброс модуля" : "Reset module",
                        isRu() ? "Ты действительно хочешь сбросить " + module.getName() + "?" : "Are you sure you want to reset " + module.getName() + "?",
                        isRu() ? "Да" : "Yes",
                        isRu() ? "Нет" : "No",
                        () -> {
                            if (module.isEnabled())
                                module.disable("reseting");
                            for (Setting s : module.getSettings()) {
                                if (s.getValue() instanceof ColorSetting cs)
                                    cs.setDefault();
                                else
                                    s.setValue(s.getDefaultValue());
                            }
                            mc.gui.setScreen(null);
                        }, () -> mc.gui.setScreen(null));
                mc.gui.setScreen(dialogScreen);
            }

            if (button == 0) {
                if (module.isToggleable())
                    module.toggle();
            } else if (button == 1 && (module.getSettings().size() > 3)) {
                setOpen(!isOpen());

                if (open) Managers.SOUND.playSwipeIn();
                else Managers.SOUND.playSwipeOut();

                animation = 0.5f;
            } else if (button == 2) {
                animation2 = 0;
                binding = !binding;
            }
        }

        if (open)
            elements.forEach(element -> {
                float elementTop = element.getY();
                float elementBottom = elementTop + element.getHeight();
                if (element.isVisible() && elementBottom >= visibleTop && elementTop <= visibleBottom
                        && mouseY >= visibleTop && mouseY <= visibleBottom)
                    element.mouseClicked(mouseX, mouseY, button);
            });
    }

    public void mouseReleased(int mouseX, int mouseY, int button) {
        if (isOpen())
            elements.forEach(element -> element.mouseReleased(mouseX, mouseY, button));
    }

    public void charTyped(char key, int keyCode) {
        if (isOpen()) {
            for (AbstractElement element : elements)
                element.charTyped(key, keyCode);
        }
    }

    public void keyTyped(int keyCode) {
        if (isOpen()) {
            for (AbstractElement element : elements)
                element.keyTyped(keyCode);
        }

        if (this.binding) {
            if (keyCode == GLFW.GLFW_KEY_ESCAPE || keyCode == GLFW.GLFW_KEY_DELETE) {
                module.setBind(-1, false, holdbind);
                Command.sendMessage((isRu() ? "Удален бинд с модуля " : "Removed bind from ") + module.getName());
            } else {
                module.setBind(keyCode, false, holdbind);
                Command.sendMessage(module.getName() + (isRu() ? " бинд изменен на " : " bind changed to ") + module.getBind().getBind());
            }
            binding = false;
        }
    }

    public void onGuiClosed() {
        elements.forEach(AbstractElement::onClose);
    }

    boolean isCapturingKeys() {
        return binding || isOpen() && elements.stream().anyMatch(element ->
                element instanceof StringElement text && text.listening
                        || element instanceof SliderElement slider && slider.isListening()
                        || element instanceof BindElement bind && bind.isListening);
    }

    public boolean isCapturingInput() {
        return isCapturingKeys();
    }

    public List<AbstractElement> getElements() {
        return elements;
    }

    public void setClipBounds(float top, float bottom) {
        clipTop = top;
        clipBottom = bottom;
        visibleTop = top;
        visibleBottom = bottom;
    }

    public void setElementScroll(float elementScroll) {
        this.elementScroll = elementScroll;
    }

    public void setGlassStyle(boolean glassStyle) {
        this.glassStyle = glassStyle;
    }

    public double getElementsHeight() {
        return category_animation;
    }

    public double interp(double d, double d2, float d3) {
        return d2 + (d - d2) * d3;
    }

    public boolean isOpen() {
        return open;
    }

    public void setOpen(boolean open) {
        this.open = open;
    }

    public void tick() {
        if (isOpen()) {
            gearAnimation.tick();
            ticksOpened++;
        } else {
            ticksOpened = 0;
        }
    }
}
