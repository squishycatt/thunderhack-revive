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
    private boolean compact;

    public CategoryPlate(Module.Category cat, int posX, int posY) {
        this.cat = cat;
        this.posX = posX;
        this.posY = posY;
    }

    public void render(Matrix3x2fStack matrixStack, int MouseX, int MouseY) {
        category_animation = fast(category_animation, isHovered(MouseX, MouseY) ? 1 : 0, 15f);
        boolean selected = ThunderGui.getInstance().current_category == cat;
        int width = compact ? 44 : 178;
        if (selected || category_animation > .02f) {
            int alpha = selected ? 255 : (int) MathUtility.clamp(38 * category_animation, 0, 255);
            if (selected) {
                Render2DEngine.drawGradientRound(matrixStack, posX, posY, width, 34, 12,
                        new Color(174, 175, 177, alpha), new Color(174, 175, 177, alpha),
                        new Color(216, 217, 219, alpha), new Color(216, 217, 219, alpha));
                Render2DEngine.drawRound(matrixStack, posX, posY, width, 34, 12, new Color(255, 255, 255, 46));
            } else {
                Render2DEngine.drawRound(matrixStack, posX, posY, width, 34, 12, new Color(255, 255, 255, alpha));
            }
        }
        Color glyph = selected ? new Color(29, 30, 32) : new Color(184, 185, 189);
        Render2DEngine.drawRound(matrixStack, posX + 8, posY + 8, 20, 18, 6,
                selected ? new Color(28, 29, 31, 35) : new Color(255, 255, 255, 14));
        drawIcon(matrixStack, posX + 9, posY + 8, cat.getName().toLowerCase(), glyph);
        if (!compact) FontRenderers.sf_medium.drawString(matrixStack, cat.getName(), posX + 38, posY + 11,
                selected ? new Color(29, 30, 32).getRGB() : new Color(186, 187, 190).getRGB());
    }

    private void drawIcon(Matrix3x2fStack matrix, float x, float y, String name, Color color) {
        int ink = color.getRGB();
        switch (name) {
            case "combat" -> {
                Render2DEngine.drawLine(x + 2, y + 9, x + 7, y + 9, 1.4f, ink);
                Render2DEngine.drawLine(x + 11, y + 9, x + 16, y + 9, 1.4f, ink);
                Render2DEngine.drawLine(x + 9, y + 1, x + 9, y + 6, 1.4f, ink);
                Render2DEngine.drawLine(x + 9, y + 12, x + 9, y + 17, 1.4f, ink);
                Render2DEngine.drawRound(matrix, x + 6.5f, y + 6.5f, 5, 5, 2.5f, color);
                Render2DEngine.drawRound(matrix, x + 8, y + 8, 2, 2, 1, new Color(31, 32, 34));
            }
            case "render" -> {
                Render2DEngine.drawLine(x + 1, y + 9, x + 5, y + 5, 1.4f, ink);
                Render2DEngine.drawLine(x + 5, y + 5, x + 9, y + 3, 1.4f, ink);
                Render2DEngine.drawLine(x + 9, y + 3, x + 13, y + 5, 1.4f, ink);
                Render2DEngine.drawLine(x + 13, y + 5, x + 17, y + 9, 1.4f, ink);
                Render2DEngine.drawLine(x + 1, y + 9, x + 5, y + 13, 1.4f, ink);
                Render2DEngine.drawLine(x + 5, y + 13, x + 9, y + 15, 1.4f, ink);
                Render2DEngine.drawLine(x + 9, y + 15, x + 13, y + 13, 1.4f, ink);
                Render2DEngine.drawLine(x + 13, y + 13, x + 17, y + 9, 1.4f, ink);
                Render2DEngine.drawRound(matrix, x + 7, y + 7, 4, 4, 2, color);
            }
            case "movement", "player" -> {
                Render2DEngine.drawLine(x + 3, y + 14, x + 13, y + 4, 1.8f, ink);
                Render2DEngine.drawLine(x + 8, y + 4, x + 13, y + 4, 1.8f, ink);
                Render2DEngine.drawLine(x + 13, y + 4, x + 13, y + 9, 1.8f, ink);
                Render2DEngine.drawLine(x + 3, y + 14, x + 6, y + 14, 1.8f, ink);
                Render2DEngine.drawLine(x + 3, y + 14, x + 3, y + 11, 1.8f, ink);
            }
            case "hud" -> {
                Render2DEngine.drawRound(matrix, x + 2, y + 3, 14, 10, 2, color);
                Render2DEngine.drawRound(matrix, x + 3.5f, y + 4.5f, 11, 7, 1, new Color(31, 32, 34));
                Render2DEngine.drawLine(x + 9, y + 13, x + 9, y + 16, 1.5f, ink);
                Render2DEngine.drawLine(x + 6, y + 16, x + 12, y + 16, 1.5f, ink);
            }
            case "misc", "client" -> {
                for (int i = 0; i < 3; i++) {
                    float lineY = y + 4 + i * 5;
                    Render2DEngine.drawLine(x + 2, lineY, x + 16, lineY, 1.2f, ink);
                }
                Render2DEngine.drawRound(matrix, x + 5, y + 2, 3, 4, 1.5f, color);
                Render2DEngine.drawRound(matrix, x + 11, y + 7, 3, 4, 1.5f, color);
                Render2DEngine.drawRound(matrix, x + 6, y + 12, 3, 4, 1.5f, color);
            }
            default -> {
                for (int row = 0; row < 2; row++) for (int col = 0; col < 2; col++)
                    Render2DEngine.drawRound(matrix, x + 4 + col * 7, y + 4 + row * 7, 4, 4, 1.5f, color);
            }
        }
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
        return mouseX > posX && mouseX < posX + (compact ? 44 : 178) && mouseY > posY && mouseY < posY + 34;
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

    public int getWidth() { return compact ? 44 : 178; }
    public int getHeight() { return 34; }
    public void setCompact(boolean compact) { this.compact = compact; }
}
