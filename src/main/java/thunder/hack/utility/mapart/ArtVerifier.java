package thunder.hack.utility.mapart;

import net.minecraft.core.BlockPos;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.material.MapColor;

import java.util.*;

import static thunder.hack.features.modules.Module.mc;

final class ArtVerifier {
    enum Difference { Missing, Wrong, State, Height, Shade, Unloaded, Limits, Unknown }
    record Report(BitSet correct, Map<Integer, Difference> differences, Map<Item, Integer> remaining) {}
    private final ArtPlan plan;
    private final BlockPos origin;
    private final BlockState[] actual;
    private final int[] heights;
    private final Difference[] unavailable;
    int cursor;

    ArtVerifier(ArtPlan plan, BlockPos origin) {
        this.plan = plan;
        this.origin = origin;
        int n = plan.cells().size();
        actual = new BlockState[n];
        heights = new int[n];
        unavailable = new Difference[n];
    }

    // Only the client reads chunks. The worker receives a sealed batch after the last sample.
    boolean sample(long deadline) {
        int end = Math.min(cursor + 256, actual.length);
        for (; cursor < end && System.nanoTime() < deadline; cursor++) {
            var cell = plan.cells().get(cursor);
            BlockPos p = origin.offset(cell.pos());
            var issue = ArtPlacement.check(p);
            if (issue != null) {
                unavailable[cursor] = issue == ArtPlacement.Result.Limits ? Difference.Limits : Difference.Unloaded;
                continue;
            }
            actual[cursor] = mc.level.getBlockState(p);
            if (plan.surface().get(cell.pos().atY(0)) != cursor) continue;
            int y = mc.level.getHeight(Heightmap.Types.WORLD_SURFACE, p.getX(), p.getZ()) - 1;
            // MapItem skips blocks with no map color, e.g. glass above the art.
            while (y >= mc.level.getMinY()) {
                BlockPos top = p.atY(y);
                if (mc.level.getBlockState(top).getMapColor(mc.level, top) != MapColor.NONE) break;
                y--;
            }
            heights[cursor] = y - origin.getY();
        }
        return cursor == actual.length;
    }

    Report diff() {
        Map<Integer, Difference> errors = new LinkedHashMap<>();
        Map<Item, Integer> missing = new LinkedHashMap<>();
        BitSet correct = new BitSet(actual.length);
        for (int i = 0; i < actual.length; i++) {
            var cell = plan.cells().get(i);
            BlockState wanted = cell.state();
            BlockPos pos = cell.pos();
            Difference reason = unavailable[i];
            if (reason == null) {
                if (wanted == null) reason = Difference.Unknown;
                else if (actual[i] != wanted) {
                    if (actual[i].isAir()) reason = Difference.Missing;
                    else reason = actual[i].getBlock() == wanted.getBlock() ? Difference.State : Difference.Wrong;
                } else if (plan.surface().get(pos.atY(0)) == i) {
                    if (heights[i] != pos.getY()) reason = Difference.Height;
                    else {
                        // At scale 0, the sign of the north/south height delta selects the three land shades.
                        Integer north = plan.surface().get(pos.north().atY(0));
                        if (north != null && (unavailable[north] != null ||
                                Integer.compare(heights[i], heights[north]) !=
                                Integer.compare(pos.getY(), plan.cells().get(north).pos().getY())))
                            reason = Difference.Shade;
                    }
                }
            }
            if (reason == null) correct.set(i);
            else {
                errors.put(i, reason);
                if (wanted != null && actual[i] != wanted) missing.merge(wanted.getBlock().asItem(), 1, Integer::sum);
            }
        }
        return new Report(correct, Collections.unmodifiableMap(errors), missing);
    }
}
