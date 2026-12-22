package thunder.hack.gui.thundergui.components;

import thunder.hack.features.modules.Module;
import thunder.hack.gui.font.FontRenderers;
import thunder.hack.gui.thundergui.ThunderGui;
import thunder.hack.utility.math.MathUtility;
import thunder.hack.utility.render.Render2DEngine;

import java.awt.*;

import static thunder.hack.utility.render.animation.AnimationUtility.fast;

import org.joml.Matrix3x2fStack;

public class CategoryPlate {
    float category_animation = 0f;
    private final Module.Category cat;
    private int posX;
    private int posY;

    public CategoryPlate(Module.Category cat, int posX, int posY) {
        this.cat = cat;
        this.posX = posX;
        this.posY = posY;
    }

    public void render(Matrix3x2fStack matrixStack, int MouseX, int MouseY) {
        category_animation = fast(category_animation, isHovered(MouseX, MouseY) ? 1 : 0, 15f);
        boolean selected = ThunderGui.getInstance().current_category == cat;
        if (selected || category_animation > .02f) {
            int alpha = selected ? 255 : (int) MathUtility.clamp(65 * category_animation, 0, 255);
            Render2DEngine.drawRound(matrixStack, posX, posY, 154, 28, 8,
                    selected ? new Color(47, 51, 59, alpha) : new Color(35, 38, 45, alpha));
        }
        if (selected) Render2DEngine.drawRound(matrixStack, posX + 1, posY + 7, 2, 14, 1, new Color(211, 218, 228));
        FontRenderers.sf_medium.drawString(matrixStack, cat.getName(), posX + 13, posY + 10,
                selected ? new Color(238, 241, 245).getRGB() : new Color(157, 164, 176).getRGB());
    }

    public void movePosition(float deltaX, float deltaY) {
        this.posY += deltaY;
        this.posX += deltaX;
    }

    public void mouseClicked(int mouseX, int mouseY, int clickedButton) {
        if (isHovered(mouseX, mouseY)) {
            ThunderGui.getInstance().new_category = this.cat;
            if (ThunderGui.getInstance().current_category == null) {
                ThunderGui.getInstance().current_category = Module.Category.HUD;
                ThunderGui.getInstance().new_category = this.cat;
            }
        }
    }

    private boolean isHovered(int mouseX, int mouseY) {
        return mouseX > posX && mouseX < posX + 154 && mouseY > posY && mouseY < posY + 28;
    }

    public Module.Category getCategory() {
        return this.cat;
    }

    public int getPosY() {
        return this.posY;
    }

    public int getPosX() {
        return this.posX;
    }
}
