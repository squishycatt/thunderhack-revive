package thunder.hack.gui.clickui.impl;

import org.lwjgl.glfw.GLFW;
import thunder.hack.core.Managers;
import thunder.hack.features.modules.client.HudEditor;
import thunder.hack.gui.clickui.AbstractElement;
import thunder.hack.gui.clickui.ClickGUI;
import thunder.hack.gui.font.FontRenderers;
import thunder.hack.setting.Setting;
import thunder.hack.utility.render.Render2DEngine;

import java.awt.*;
import net.minecraft.client.gui.GuiGraphicsExtractor;

import static thunder.hack.core.manager.IManager.mc;
import static thunder.hack.utility.render.animation.AnimationUtility.fast;

public class BooleanElement extends AbstractElement {
    public BooleanElement(Setting setting) {
        super(setting);
    }

    float animation = 0f;
    float animation2 = 0f;

    @Override
    public void render(GuiGraphicsExtractor context, int mouseX, int mouseY, float delta) {
        super.render(context, mouseX, mouseY, delta);

        animation = fast(animation, (boolean) setting.getValue() ? 1 : 0, 20f);
        animation2 = fast(animation2, (boolean) setting.getValue() ? 1 : 0, 8f);

        float toggleX = x + width - 25;
        float toggleY = y + height / 2f - 5f;
        Render2DEngine.drawRound(context.pose(), toggleX, toggleY, 18, 10, 5,
                Render2DEngine.interpolateColorC(new Color(0x33FFFFFF, true), HudEditor.getColor(0), animation));
        Render2DEngine.drawRound(context.pose(), toggleX + 1.5f + 8f * animation2, toggleY + 1.5f, 7, 7, 3.5f, Color.WHITE);

        if (Render2DEngine.isHovered(mouseX, mouseY, toggleX, toggleY, 18, 10)) {
            Render2DEngine.graphics().requestCursor(com.mojang.blaze3d.platform.cursor.CursorTypes.POINTING_HAND);
            ClickGUI.anyHovered = true;
        }

        if (setting.group != null)
            Render2DEngine.drawRect(context.pose(), x + 4, y + 2, 1f, height - 4, HudEditor.getColor(1));

        FontRenderers.sf_medium_mini.drawString(context.pose(), setting.getName(), (setting.group != null ? 2f : 0f) + (x + 8), (y + height / 2 - 3) + 2, new Color(-1).getRGB());
    }

    @Override
    public void mouseClicked(int mouseX, int mouseY, int button) {
        if (hovered && button == 0) {
            setting.setValue(!((Boolean) setting.getValue()));
            Managers.SOUND.playBoolean();
        }

        super.mouseClicked(mouseX, mouseY, button);
    }
}
