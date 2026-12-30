package thunder.hack.gui.clickui.impl;

import org.lwjgl.glfw.GLFW;
import thunder.hack.ThunderHack;
import thunder.hack.core.Managers;
import thunder.hack.features.modules.client.HudEditor;
import thunder.hack.gui.clickui.AbstractElement;
import thunder.hack.gui.clickui.ClickGUI;
import thunder.hack.gui.font.FontRenderers;
import thunder.hack.setting.Setting;
import thunder.hack.utility.math.MathUtility;
import thunder.hack.utility.render.Render2DEngine;

import java.awt.*;
import java.util.Objects;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.util.Mth;
import net.minecraft.util.StringUtil;

import static thunder.hack.core.manager.IManager.mc;

import org.joml.Matrix3x2fStack;

public class SliderElement extends AbstractElement {
    private final float min, max;
    private float animation, prevValue;
    private boolean dragging, listening;
    public String Stringnumber = "";

    public SliderElement(Setting setting) {
        super(setting);
        min = ((Number) setting.getMin()).floatValue();
        max = ((Number) setting.getMax()).floatValue();
    }

    public boolean isListening() {
        return listening;
    }

    @Override
    public void render(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);
        animation = Render2DEngine.scrollAnimate(animation, (((Number) setting.getValue()).floatValue() - min) / (max - min), 0.4f);

        Matrix3x2fStack matrixStack = context.pose();

        if (setting.group != null)
            Render2DEngine.drawRect(context.pose(), x + 4, y, 1f, 18, HudEditor.getColor(1));

        if (!dragging) {
            FontRenderers.sf_medium_mini.drawString(matrixStack, setting.getName(), (setting.group != null ? 2f : 0f) + x + 8, y + 3.5f, new Color(-1).getRGB());
            FontRenderers.sf_medium_mini.drawString(matrixStack, listening ? (Objects.equals(Stringnumber, "") ? "..." : Stringnumber) : setting.getValue() + "",
                    (int) (x + width - 8 - FontRenderers.sf_medium_mini.getStringWidth(listening ? (Objects.equals(Stringnumber, "") ? "..." : Stringnumber) : setting.getValue() + "")), y + 4.5f, new Color(-1).getRGB());
        } else {
            if (animation > 0.2f)
                FontRenderers.sf_medium_mini.drawString(matrixStack, setting.getMin() + "", x + 8, y + 3.5f, new Color(-1).getRGB());
            if (animation < 0.8f)
                FontRenderers.sf_medium_mini.drawString(matrixStack, setting.getMax() + "", x + width - FontRenderers.sf_medium_mini.getStringWidth(setting.getMax() + "") - 8, y + 3.5f, new Color(-1).getRGB());

            FontRenderers.sf_medium_mini.drawString(matrixStack, listening ? (Objects.equals(Stringnumber, "") ? "..." : Stringnumber) : setting.getValue() + "", animation > 0.2f ? animation < 0.8f ? x + 8 + (width - 16) * animation - FontRenderers.sf_medium_mini.getStringWidth(setting.getValue() + "") / 2f : x + width - FontRenderers.sf_medium_mini.getStringWidth(setting.getMax() + "") - 8 : x + 8, y + 3.5f, new Color(-1).getRGB());
        }

        float trackX = x + 8;
        float trackY = y + height - 5.5f;
        float trackWidth = width - 16;
        Render2DEngine.drawRound(matrixStack, trackX, trackY, trackWidth, 3, 1.5f, new Color(0x26FFFFFF, true));
        if (animation > 0.001f)
            Render2DEngine.drawGradientRound(matrixStack, trackX, trackY, trackWidth * animation, 3, 1.5f,
                    HudEditor.getColor(180), HudEditor.getColor(0), HudEditor.getColor(0), HudEditor.getColor(180));
        Render2DEngine.drawRound(matrixStack, trackX + trackWidth * animation - 2.5f, trackY - 2f, 5, 7, 2.5f, new Color(0xFFF2F2F2));

        animation = MathUtility.clamp(animation, 0, 1);

        if (dragging)
            setValue(mouseX, x + 7, width - 14);

        if (Render2DEngine.isHovered(mouseX, mouseY, trackX, y + height - 8, trackWidth, 5)) {
            Render2DEngine.graphics().requestCursor(com.mojang.blaze3d.platform.cursor.CursorTypes.RESIZE_EW);
            ClickGUI.anyHovered = true;
        }
    }

    private void setValue(int mouseX, double x, double width) {
        float value = Render2DEngine.interpolateFloat(((Number) setting.getMin()).floatValue(), ((Number) setting.getMax()).floatValue(), Mth.clamp(((float) mouseX - x) / width, 0.0, 1.0));
        if (setting.getValue() instanceof Float) {
            setting.setValue(MathUtility.round2(value));
        } else if (setting.getValue() instanceof Integer) {
            setting.setValue((int) value);
        }

        if (value != prevValue)
            Managers.SOUND.playSlider();

        prevValue = value;
    }

    @Override
    public void mouseClicked(int mouseX, int mouseY, int button) {
        if (button == 0 && hovered) {
            dragging = true;
        } else if (hovered) {
            Stringnumber = "";
            listening = true;
        }
        if (listening)
            ThunderHack.currentKeyListener = ThunderHack.KeyListening.Sliders;
        super.mouseClicked(mouseX, mouseY, button);
    }

    @Override
    public void mouseReleased(int mouseX, int mouseY, int button) {
        dragging = false;
    }

    @Override
    public void keyTyped(int keyCode) {
        if (ThunderHack.currentKeyListener != ThunderHack.KeyListening.Sliders)
            return;

        if (listening) {
            switch (keyCode) {
                case GLFW.GLFW_KEY_ESCAPE -> {
                    listening = false;
                    Stringnumber = "";
                    return;
                }
                case GLFW.GLFW_KEY_ENTER -> {
                    try {
                        searchNumber();
                    } catch (Exception e) {
                        Stringnumber = "";
                        listening = false;
                    }
                    return;
                }
                case GLFW.GLFW_KEY_BACKSPACE -> {
                    Stringnumber = removeLastChar(Stringnumber);
                    return;
                }

                case GLFW.GLFW_KEY_DELETE -> {
                    Stringnumber = "";
                    listening = false;
                    return;
                }
            }
        }
    }

    @Override
    public void charTyped(char key, int keyCode) {
        if (StringUtil.isAllowedChatCharacter(key)) {
            String k = (key == '-' ? "-" : ".");
            try {
                k = String.valueOf(Integer.parseInt(String.valueOf(key)));
            } catch (Exception ignored) {
            }
            Stringnumber = Stringnumber + k;
        }
    }

    public static String removeLastChar(String str) {
        String output = "";
        if (str != null && !str.isEmpty()) {
            output = str.substring(0, str.length() - 1);
        }
        return output;
    }

    private void searchNumber() {
        if (setting.getValue() instanceof Float) {
            setting.setValue(Float.valueOf(Stringnumber));
            Stringnumber = "";
            listening = false;
        } else if (setting.getValue() instanceof Integer) {
            setting.setValue(Integer.valueOf(Stringnumber));
            Stringnumber = "";
            listening = false;
        }
    }
}
