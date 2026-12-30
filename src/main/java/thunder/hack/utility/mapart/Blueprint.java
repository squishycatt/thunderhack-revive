package thunder.hack.utility.mapart;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.*;
import net.minecraft.util.datafix.fixes.BlockStateData;
import net.minecraft.world.level.block.state.BlockState;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.zip.GZIPInputStream;

/** Coordinates are relative to the minimum corner of the declared box, including empty margins. */
public record Blueprint(String format, String title, BlockPos size, List<Cell> cells, Set<String> unknown) {
    public record Cell(BlockPos pos, BlockState state, boolean helper) {}
    private static final int MAX_VOLUME = 32_000_000, MAX_BLOCKS = 1_000_000;
    private static final int LIMIT = 128 * 1024 * 1024;

    public static Blueprint read(Path path, String fallback) throws IOException {
        if (!Files.isRegularFile(path, LinkOption.NOFOLLOW_LINKS) || Files.size(path) > LIMIT)
            throw new IOException("Invalid schematic file");
        try (var source = new BufferedInputStream(Files.newInputStream(path, LinkOption.NOFOLLOW_LINKS))) {
            source.mark(2);
            boolean gzip = source.read() == 31 && source.read() == 139;
            source.reset();
            try (var input = new DataInputStream(gzip ? new GZIPInputStream(source) : source)) {
                CompoundTag tag = NbtIo.read(input, new NbtAccounter(LIMIT, 128));
                if (input.read() != -1) throw new IOException("Trailing NBT");
                return decode(tag, fallback);
            }
        }
    }

    public static Blueprint decode(CompoundTag root, String fallback) throws IOException {
        Reader r = new Reader();
        if (!fallback.isBlank() && !fallback.equals("-")) {
            r.fallback = parse(fallback);
            if (r.fallback == null || r.fallback.isAir()) throw new IOException("Invalid fallback");
        }
        CompoundTag tag = root.getCompound("Schematic").orElse(root);
        String format;
        if (tag.contains("Regions")) {
            format = "Litematica";
            r.litematic(tag.getCompoundOrEmpty("Regions"));
        } else if (tag.contains("blocks") && tag.contains("size")) {
            format = "Structure";
            r.vanilla(tag);
        } else {
            int volume = r.box(BlockPos.ZERO, new BlockPos(tag.getIntOr("Width", 0),
                    tag.getIntOr("Height", 0), tag.getIntOr("Length", 0)));
            if (tag.get("Blocks") instanceof ByteArrayTag) {
                format = "MCEdit";
                r.legacy(tag, volume);
            } else {
                int version = tag.getIntOr("Version", 0);
                if (version != 2 && version != 3) throw new IOException("Unsupported schematic");
                format = "Sponge " + version;
                r.sponge(version == 3 ? tag.getCompoundOrEmpty("Blocks") : tag, version, volume);
            }
        }
        if (r.cells.isEmpty()) throw new IOException("Empty schematic");
        List<Cell> relative = new ArrayList<>(r.cells.size());
        for (Cell cell : r.cells.values())
            relative.add(new Cell(cell.pos.subtract(r.min), cell.state, false));
        return new Blueprint(format, tag.getCompoundOrEmpty("Metadata").getStringOr("Name",
                tag.getStringOr("author", "")), r.max.subtract(r.min), List.copyOf(relative), Set.copyOf(r.unknown));
    }

    public static BlockState parse(String text) {
        try {
            return BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK, text, false).blockState();
        } catch (CommandSyntaxException invalid) {
            return null;
        }
    }

    private static final class Reader {
        final Map<BlockPos, Cell> cells = new HashMap<>();
        final Set<String> unknown = new LinkedHashSet<>();
        BlockState fallback;
        BlockPos min, max;
        int volume;

        int box(BlockPos base, BlockPos size) throws IOException {
            for (int n : new int[]{size.getX(), size.getY(), size.getZ()})
                if (n <= 0 || n > 131072) throw new IOException("Invalid dimensions");
            long count = (long)size.getX() * size.getY() * size.getZ();
            if (count > MAX_VOLUME - volume) throw new IOException("Schematic too large");
            volume += (int)count;
            BlockPos end = base.offset(size);
            min = min == null ? base : new BlockPos(Math.min(min.getX(), base.getX()),
                    Math.min(min.getY(), base.getY()), Math.min(min.getZ(), base.getZ()));
            max = max == null ? end : new BlockPos(Math.max(max.getX(), end.getX()),
                    Math.max(max.getY(), end.getY()), Math.max(max.getZ(), end.getZ()));
            return (int)count;
        }

        BlockState state(String id) throws IOException {
            if (id.isBlank() || id.length() > 4096) throw new IOException("Invalid palette entry");
            BlockState state = parse(id);
            if (state != null) return state;
            unknown.add(id);
            return fallback;
        }

        BlockState fromTag(CompoundTag tag) throws IOException {
            String name = tag.getStringOr("Name", "");
            CompoundTag props = tag.getCompoundOrEmpty("Properties");
            StringJoiner joined = new StringJoiner(",", "[", "]").setEmptyValue("");
            for (String key : props.keySet()) joined.add(key + "=" + props.getStringOr(key, ""));
            return state(name + joined);
        }

        BlockState[] palette(ListTag entries) throws IOException {
            if (entries.isEmpty() || entries.size() > 65536) throw new IOException("Invalid palette");
            BlockState[] result = new BlockState[entries.size()];
            for (int i = 0; i < result.length; i++) result[i] = fromTag(entries.getCompoundOrEmpty(i));
            return result;
        }

        void put(BlockPos pos, BlockState state) throws IOException {
            if (state != null && state.isAir()) return;
            Cell old = cells.put(pos, new Cell(pos, state, false));
            if (old != null && old.state != state) throw new IOException("Conflicting regions");
            if (cells.size() > MAX_BLOCKS) throw new IOException("Too many blocks");
        }

        void linear(BlockPos base, BlockPos size, int i, BlockState state) throws IOException {
            if (state != null && state.isAir()) return;
            int width = size.getX(), length = size.getZ();
            put(base.offset(i % width, i / width / length, i / width % length), state);
        }

        void sponge(CompoundTag tag, int version, int count) throws IOException {
            CompoundTag palette = tag.getCompoundOrEmpty("Palette");
            Map<Integer, BlockState> states = new HashMap<>();
            for (String id : palette.keySet()) {
                int index = palette.getIntOr(id, -1);
                if (index < 0 || states.containsKey(index) || states.size() >= 65536)
                    throw new IOException("Invalid index");
                states.put(index, state(id));
            }
            byte[] data = tag.getByteArray(version == 2 ? "BlockData" : "Data").orElseThrow();
            int cursor = 0;
            for (int i = 0; i < count; i++) {
                int index = 0;
                for (int shift = 0; ; shift += 7) {
                    if (cursor >= data.length || shift > 28) throw new IOException("Bad VarInt");
                    int b = data[cursor++] & 255;
                    if (shift == 28 && b > 7) throw new IOException("Index overflow");
                    index |= (b & 127) << shift;
                    if (b < 128) break;
                }
                if (!states.containsKey(index)) throw new IOException("Missing palette entry");
                linear(min, max, i, states.get(index));
            }
            if (cursor != data.length) throw new IOException("Invalid data length");
        }

        void legacy(CompoundTag tag, int count) throws IOException {
            byte[] ids = tag.getByteArray("Blocks").orElseThrow();
            byte[] meta = tag.getByteArray("Data").orElseThrow();
            byte[] high = tag.getByteArray("AddBlocks").orElse(null);
            if (ids.length != count || meta.length != count || high != null && high.length != (count + 1) / 2)
                throw new IOException("Invalid MCEdit arrays");
            Map<Integer, BlockState> cache = new HashMap<>();
            for (int i = 0; i < count; i++) {
                int id = ids[i] & 255;
                if (high != null) id |= ((high[i / 2] >> ((i & 1) * 4)) & 15) << 8;
                if (id == 0) continue;
                int key = id * 16 + (meta[i] & 15);
                if (!cache.containsKey(key)) {
                    // Vanilla's flattening table is keyed by (numeric ID << 4) | metadata.
                    CompoundTag entry = id > 255 ? null : (CompoundTag) BlockStateData.getTag(key).convert(NbtOps.INSTANCE).getValue();
                    BlockState result = entry == null ? null : fromTag(entry);
                    if (result == null || result.isAir()) {
                        unknown.add("legacy/" + id + "/" + (meta[i] & 15));
                        result = fallback;
                    }
                    cache.put(key, result);
                }
                linear(min, max, i, cache.get(key));
            }
        }

        private BlockPos vector(CompoundTag value) throws IOException {
            int x = value.getIntOr("x", Integer.MIN_VALUE), y = value.getIntOr("y", Integer.MIN_VALUE),
                    z = value.getIntOr("z", Integer.MIN_VALUE);
            if (Math.abs((long)x) > 1000000 || Math.abs((long)y) > 1000000 || Math.abs((long)z) > 1000000)
                throw new IOException("Invalid region");
            return new BlockPos(x, y, z);
        }

        void litematic(CompoundTag regions) throws IOException {
            for (String name : regions.keySet()) {
                CompoundTag region = regions.getCompoundOrEmpty(name);
                BlockPos pos = vector(region.getCompoundOrEmpty("Position"));
                BlockPos signed = vector(region.getCompoundOrEmpty("Size"));
                // Signed sizes describe the two inclusive corners. Packed data starts at the minimum.
                BlockPos base = pos.offset(Math.min(0, signed.getX() + 1),
                        Math.min(0, signed.getY() + 1), Math.min(0, signed.getZ() + 1));
                BlockPos size = new BlockPos(Math.abs(signed.getX()), Math.abs(signed.getY()), Math.abs(signed.getZ()));
                int count = box(base, size);
                BlockState[] palette = palette(region.getListOrEmpty("BlockStatePalette"));
                long[] words = region.getLongArray("BlockStates").orElseThrow();
                int bits = Math.max(2, 32 - Integer.numberOfLeadingZeros(palette.length - 1));
                if (words.length != ((long)count * bits + 63) / 64) throw new IOException("Invalid bit array");
                for (int i = 0; i < count; i++) {
                    int bit = i * bits, word = bit >>> 6, shift = bit & 63;
                    long value = words[word] >>> shift;
                    if (shift + bits > 64) value |= words[word + 1] << (64 - shift);
                    int index = (int)value & ((1 << bits) - 1);
                    if (index >= palette.length) throw new IOException("Palette overrun");
                    linear(base, size, i, palette[index]);
                }
            }
        }

        BlockPos vector(ListTag v) throws IOException {
            if (v.size() != 3) throw new IOException("Invalid vector");
            return new BlockPos(v.getIntOr(0, -1), v.getIntOr(1, -1), v.getIntOr(2, -1));
        }

        void vanilla(CompoundTag root) throws IOException {
            BlockPos size = vector(root.getListOrEmpty("size"));
            box(BlockPos.ZERO, size);
            ListTag entries = root.getListOrEmpty("palette");
            if (entries.isEmpty()) entries = root.getListOrEmpty("palettes").getListOrEmpty(0);
            BlockState[] palette = palette(entries);
            for (Tag item : root.getListOrEmpty("blocks")) {
                if (!(item instanceof CompoundTag tag)) throw new IOException("Invalid block");
                BlockPos p = vector(tag.getListOrEmpty("pos"));
                int index = tag.getIntOr("state", -1);
                if (index < 0 || index >= palette.length || p.getX() < 0 || p.getY() < 0 || p.getZ() < 0
                        || p.getX() >= size.getX() || p.getY() >= size.getY() || p.getZ() >= size.getZ())
                    throw new IOException("Invalid block position");
                put(p, palette[index]);
            }
        }
    }
}
