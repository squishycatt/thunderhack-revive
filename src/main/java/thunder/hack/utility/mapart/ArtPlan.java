package thunder.hack.utility.mapart;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import thunder.hack.utility.mapart.Blueprint.Cell;

import java.util.*;

public record ArtPlan(Blueprint source, Transform transform, BlockPos size, List<Cell> cells,
                      Map<BlockPos, Integer> surface, Map<Item, Integer> materials,
                      Map<Long, List<Integer>> chunks, boolean staircase, int helpers) {
    public record Transform(int turns, boolean mirrorX, boolean mirrorZ, boolean foundation, boolean columns) {
        BlockPos apply(BlockPos p, BlockPos size) {
            int w = size.getX() - 1, d = size.getZ() - 1;
            int x = mirrorX ? w - p.getX() : p.getX(), z = mirrorZ ? d - p.getZ() : p.getZ();
            // Mirror in source space, then rotate clockwise. Never resample Y, even at tile seams.
            return switch (turns) {
                case 1 -> new BlockPos(d - z, p.getY(), x);
                case 2 -> new BlockPos(w - x, p.getY(), d - z);
                case 3 -> new BlockPos(z, p.getY(), w - x);
                default -> new BlockPos(x, p.getY(), z);
            };
        }

        BlockState apply(BlockState state) {
            if (mirrorX) state = state.mirror(Mirror.FRONT_BACK);
            if (mirrorZ) state = state.mirror(Mirror.LEFT_RIGHT);
            return state.rotate(switch (turns) {
                case 1 -> Rotation.CLOCKWISE_90;
                case 2 -> Rotation.CLOCKWISE_180;
                case 3 -> Rotation.COUNTERCLOCKWISE_90;
                default -> Rotation.NONE;
            });
        }
    }

    public static ArtPlan build(Blueprint source, Transform transform) {
        BlockPos s = source.size();
        BlockPos size = transform.turns % 2 == 0 ? s : new BlockPos(s.getZ(), s.getY(), s.getX());
        List<Cell> cells = new ArrayList<>();
        Map<BlockState, BlockState> states = new IdentityHashMap<>();
        boolean carpet = transform.foundation && source.cells().stream()
                .allMatch(c -> c.state() != null && c.state().getBlock() instanceof CarpetBlock);
        int helpers = 0;
        for (Cell cell : source.cells()) {
            BlockPos p = transform.apply(cell.pos(), s);
            BlockState state = cell.state() == null ? null : states.computeIfAbsent(cell.state(), transform::apply);
            if (carpet) {
                cells.add(new Cell(p.below(), Blocks.COBBLESTONE.defaultBlockState(), true));
                helpers++;
            }
            cells.add(new Cell(p, state, false));
        }
        // A column is built bottom-up. Traverse north to south, including the generator's apron.
        cells.sort(Comparator.comparingInt((Cell c) -> transform.columns ? c.pos().getX() : c.pos().getZ())
                .thenComparingInt(c -> transform.columns ? c.pos().getZ() : c.pos().getX())
                .thenComparingInt(c -> c.pos().getY()));
        Map<BlockPos, Integer> surface = new HashMap<>();
        Map<Item, Integer> materials = new LinkedHashMap<>();
        Map<Long, List<Integer>> chunks = new HashMap<>();
        for (int i = 0; i < cells.size(); i++) {
            Cell cell = cells.get(i);
            BlockPos p = cell.pos();
            surface.put(p.atY(0), i);
            if (cell.state() != null) materials.merge(cell.state().getBlock().asItem(), 1, Integer::sum);
            chunks.computeIfAbsent(chunk(p.getX() >> 4, p.getZ() >> 4), k -> new ArrayList<>()).add(i);
        }
        chunks.replaceAll((k, v) -> List.copyOf(v));
        boolean stairs = surface.values().stream().map(i -> cells.get(i).pos().getY()).distinct().limit(2).count() > 1;
        return new ArtPlan(source, transform, size, List.copyOf(cells), Map.copyOf(surface),
                Collections.unmodifiableMap(materials), Map.copyOf(chunks), stairs, helpers);
    }

    public static long chunk(int x, int z) {
        return ((long)x << 32) | (z & 0xffffffffL);
    }

    // MapItemSavedData.createFresh at scale zero uses floor((coordinate + 64) / 128).
    public static int grid(int coordinate) {
        return Math.floorDiv(coordinate + 64, 128) * 128 - 64;
    }

    public boolean border() {
        return source.size().getZ() > 128 && source.size().getZ() % 128 == 1;
    }

    public BlockPos inset() {
        if (!border()) return BlockPos.ZERO;
        int offset = transform.mirrorZ ? 1 : 0;
        return switch (transform.turns) {
            case 1 -> new BlockPos(offset, 0, 0);
            case 2 -> new BlockPos(0, 0, offset);
            case 3 -> new BlockPos(1 - offset, 0, 0);
            default -> new BlockPos(0, 0, 1 - offset);
        };
    }

    public BlockPos origin(BlockPos min, boolean snap) {
        if (!snap) return min;
        BlockPos delta = inset();
        return new BlockPos(grid(min.getX()), min.getY(), grid(min.getZ())).subtract(delta);
    }

    public String bounds(BlockPos min) {
        BlockPos first = min.offset(inset());
        int x = grid(first.getX()), z = grid(first.getZ());
        int lastX = grid(first.getX() + size.getX() - 1 - (border() && transform.turns % 2 == 1 ? 1 : 0));
        int lastZ = grid(first.getZ() + size.getZ() - 1 - (border() && transform.turns % 2 == 0 ? 1 : 0));
        return ((lastX - x) / 128 + 1) + "×" + ((lastZ - z) / 128 + 1) + "  " + x + "," + z + " … "
                + (lastX + 127) + "," + (lastZ + 127) + "  ⊕ " + (x + 64) + "," + (z + 64)
                + (x == lastX && z == lastZ ? "" : " … " + (lastX + 64) + "," + (lastZ + 64));
    }

    public static String item(Item item) {
        return BuiltInRegistries.ITEM.getKey(item).getPath();
    }
}
