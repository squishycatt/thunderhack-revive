package thunder.hack.utility.mapart;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.AABB;
import thunder.hack.gui.font.FontRenderers;
import thunder.hack.utility.render.Render2DEngine;
import thunder.hack.utility.render.Render3DEngine;

import java.awt.Color;

import static thunder.hack.features.modules.Module.mc;

public final class ArtPreview {
    private static final Color GHOST = new Color(120, 209, 255, 115);
    private static final Color ERROR = new Color(255, 68, 61, 220);
    private static final Color SUPPORT = new Color(255, 194, 77, 130);

    private ArtPreview() {}

    public static void draw(ArtPlan plan, BlockPos origin, ArtJob job) {
        BlockPos player = mc.player.blockPosition().subtract(origin);
        Render3DEngine.drawBoxOutline(new AABB(origin.getX(), origin.getY(), origin.getZ(),
                origin.getX() + plan.size().getX(), origin.getY() + plan.size().getY(),
                origin.getZ() + plan.size().getZ()), GHOST, 1);
        int budget = 220, examined = 0;
        for (int ring = 0; ring <= 2; ring++) {
            for (int x = -ring; x <= ring; x++) for (int z = -ring; z <= ring; z++) {
                if (Math.max(Math.abs(x), Math.abs(z)) != ring) continue;
                var chunk = plan.chunks().get(ArtPlan.chunk((player.getX() >> 4) + x, (player.getZ() >> 4) + z));
                if (chunk == null) continue;
                for (int i : chunk) {
                    if (++examined > 2048) return;
                    if (job != null && job.confirmed(i)) continue;
                    var cell = plan.cells().get(i);
                    if (cell.pos().distSqr(player) > 1024) continue;
                    boolean error = cell.state() == null || job != null && job.mismatch(i);
                    Render3DEngine.drawBoxOutline(new AABB(origin.offset(cell.pos())).deflate(0.02),
                            error ? ERROR : cell.helper() ? SUPPORT : GHOST, error ? 2 : 1);
                    if (--budget == 0) return;
                }
            }
        }
    }

    public static void hud(GuiGraphicsExtractor context, ArtJob job) {
        String text = "MapArt  " + job.status();
        var font = FontRenderers.sf_medium;
        Render2DEngine.drawFlatHudBase(context.pose(), 6, 28, font.getStringWidth(text) + 10, 15, 3);
        font.drawString(context.pose(), text, 11, 33, -1);
    }
}
