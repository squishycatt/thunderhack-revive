package smoke;

import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.*;
import net.minecraft.world.level.block.Blocks;
import thunder.hack.utility.mapart.*;

import java.io.IOException;
import java.nio.file.*;
import java.util.function.Consumer;
import java.util.concurrent.atomic.AtomicReference;

import static thunder.hack.core.manager.client.ModuleManager.mapArt;

final class MapArtAudit {
    private static void check(boolean value, String message) {
        if (!value) throw new AssertionError(message);
    }

    private static CompoundTag dimensions(int w, int h, int d) {
        var tag = new CompoundTag();
        tag.putShort("Width", (short)w);
        tag.putShort("Height", (short)h);
        tag.putShort("Length", (short)d);
        return tag;
    }

    private static CompoundTag sponge(int w, int d) {
        var tag = dimensions(w, 1, d);
        tag.putInt("Version", 2);
        var palette = new CompoundTag();
        palette.putInt("minecraft:red_wool", 0);
        tag.put("Palette", palette);
        tag.putByteArray("BlockData", new byte[w * d]);
        return tag;
    }

    private static ListTag vec(int x, int y, int z) {
        var list = new ListTag();
        for (int n : new int[]{x,y,z}) list.add(IntTag.valueOf(n));
        return list;
    }

    private static CompoundTag xyz(int x, int y, int z) {
        var tag = new CompoundTag();
        tag.putInt("x", x);
        tag.putInt("y", y);
        tag.putInt("z", z);
        return tag;
    }

    private static ListTag palette() {
        var list = new ListTag();
        for (String id : new String[]{"air","red_wool","white_carpet","stone","furnace"}) {
            var entry = new CompoundTag();
            entry.putString("Name", "minecraft:" + id);
            list.add(entry);
        }
        return list;
    }

    private static void formats(Path folder) throws IOException {
        var legacy = dimensions(1,1,1);
        legacy.putByteArray("Blocks", new byte[]{35});
        legacy.putByteArray("Data", new byte[]{14});
        check(Blueprint.decode(legacy, "-").cells().getFirst().state() == Blueprint.parse("minecraft:red_wool"), "legacy metadata");
        var tile = new CompoundTag();
        tile.put("Position", xyz(-10, 4, 7));
        tile.put("Size", xyz(-22, 1, 1));
        tile.put("BlockStatePalette", palette());
        tile.putLongArray("BlockStates", new long[]{1L | (1L << 63), 1L});
        var regions = new CompoundTag();
        regions.put("test", tile);
        var root = new CompoundTag();
        root.put("Regions", regions);
        var lite = Blueprint.decode(root, "-");
        check(lite.cells().size() == 2 && lite.cells().stream().anyMatch(c -> c.pos().getX() == 21
                && c.state().is(Blocks.STONE)), "Litematica cross-word index");
        var structure = new CompoundTag();
        structure.put("size", vec(3, 5, 2));
        structure.put("palette", palette());
        var blocks = new ListTag();
        var block = new CompoundTag();
        block.put("pos", vec(2, 4, 1));
        block.putInt("state", 4);
        blocks.add(block);
        structure.put("blocks", blocks);
        var rotated = ArtPlan.build(Blueprint.decode(structure, "-"), new ArtPlan.Transform(1, true, false, false, false));
        check(rotated.cells().getFirst().pos().equals(new BlockPos(0,4,0)), "preserve Y and rotate mirror");
        check(rotated.cells().getFirst().state() == Blueprint.parse("minecraft:furnace[facing=east]"), "facing");
        var data = dimensions(2,1,1);
        data.putInt("Version", 3);
        var section = new CompoundTag();
        var palette = new CompoundTag();
        palette.putInt("minecraft:unknown_color", 0);
        palette.putInt("minecraft:stone", 130);
        section.put("Palette", palette);
        section.putByteArray("Data", new byte[]{0, (byte)130, 1});
        data.put("Blocks", section);
        root = new CompoundTag();
        root.put("Schematic", data);
        var v3 = Blueprint.decode(root, "-");
        check(v3.unknown().size() == 1 && v3.cells().stream().anyMatch(c -> c.pos().getX() == 1
                && c.state().is(Blocks.STONE)), "v3 and unknown palette");
        section.putByteArray("Data", new byte[]{-1});
        try {
            Blueprint.decode(root, "-");
            throw new AssertionError("truncated VarInt accepted");
        } catch (IOException expected) {
            check(expected.getMessage().contains("VarInt"), "bad VarInt error");
        }
        var huge = ArtPlan.build(Blueprint.decode(sponge(256,257), "-"), new ArtPlan.Transform(0,false,false,false,false));
        check(huge.cells().size() == 65792 && huge.origin(new BlockPos(-65,75,-64), true)
                .equals(new BlockPos(-192,75,-65)), "negative map grid and apron");
        Files.createDirectories(folder);
        NbtIo.writeCompressed(sponge(2,2), folder.resolve("audit.unknown"));
        NbtIo.writeCompressed(sponge(256,257), folder.resolve("large.schem"));
        NbtIo.writeCompressed(sponge(10,1), folder.resolve("row.schem"));
        var rug = sponge(1,1);
        var carpet = new CompoundTag();
        carpet.putInt("minecraft:white_carpet", 0);
        rug.put("Palette", carpet);
        NbtIo.write(rug, folder.resolve("carpet.nbt"));
        Files.write(folder.resolve("broken.schem"), new byte[]{31, -117, 0, 0});
    }

    static void run(ClientGameTestContext test, Consumer<String> command) {
        AtomicReference<Path> dir = new AtomicReference<>();
        test.runOnClient(mc -> dir.set(mc.gameDirectory.toPath().resolve("mapart")));
        try {
            formats(dir.get());
        } catch (IOException error) {
            throw new AssertionError(error);
        }
        command.accept("fill -3 149 -3 5 149 5 stone");
        command.accept("fill -3 150 -3 5 155 5 air");
        command.accept("tp @a 0.5 150 0.5");
        command.accept("gamemode survival @a");
        command.accept("clear @a");
        test.waitTicks(15);
        test.runOnClient(mc -> {
            mapArt.open();
            mapArt.debug.setValue(true);
            var coordinates = mc.gui.screen().children().stream()
                    .filter(net.minecraft.client.gui.components.EditBox.class::isInstance)
                    .map(net.minecraft.client.gui.components.EditBox.class::cast).toList();
            check(coordinates.size() == 3, "XYZ fields");
            coordinates.get(0).setValue("1");
            coordinates.get(1).setValue("150");
            coordinates.get(2).setValue("1");
            check(mapArt.input().equals(new BlockPos(1, 150, 1)), "typed origin");
            mapArt.load("audit.unknown");
        });
        test.waitFor(mc -> mapArt.plan() != null);
        test.waitTicks(3);
        test.takeScreenshot("mapart");
        test.runOnClient(mc -> {
            mapArt.action("start");
            check(mapArt.job().phase() == ArtJob.Phase.Building, "Start must not pre-scan");
            mc.gui.setScreen(null);
        });
        test.waitTicks(12);
        test.runOnClient(mc -> check(mapArt.job().phase() == ArtJob.Phase.Waiting, "missing: " + mapArt.status()));
        command.accept("give @a red_wool 8");
        test.waitTicks(65);
        test.runOnClient(mc -> check(mapArt.job().phase() == ArtJob.Phase.Done, "survival: " + mapArt.status()));
        command.accept("setblock 1 150 1 air");
        test.waitTicks(6);
        test.runOnClient(mc -> mapArt.action("verify"));
        test.waitTicks(16);
        test.runOnClient(mc -> {
            check(mapArt.job().errors() == 2 && mapArt.job().error(1).contains(
                    thunder.hack.features.modules.player.MapArt.tr("Shade")), "missing and south shade: " + mapArt.status());
            mapArt.action("repair");
            mapArt.action("pause");
            check(mapArt.job().phase() == ArtJob.Phase.Paused, "pause");
            mapArt.onLogout();
            mapArt.initialize();
        });
        test.waitFor(mc -> mapArt.job() != null);
        test.runOnClient(mc -> {
            check(mapArt.job().phase() == ArtJob.Phase.Paused && mapArt.job().count() == 2, "checkpoint");
            check(mapArt.origin().equals(new BlockPos(1, 150, 1)), "restored origin");
            mapArt.action("resume");
        });
        test.waitTicks(35);
        test.runOnClient(mc -> {
            check(mapArt.job().phase() == ArtJob.Phase.Done, "repair: " + mapArt.status());
            mapArt.action("reset");
            mapArt.foundation.setValue(true);
            mapArt.setInput(new BlockPos(-1,151,1));
            mapArt.load("carpet.nbt");
        });
        command.accept("give @a cobblestone 1");
        command.accept("give @a white_carpet 1");
        test.waitFor(mc -> mapArt.plan() != null);
        test.waitTicks(4);
        test.runOnClient(mc -> {
            check(mapArt.plan().helpers() == 1 && mapArt.plan().cells().getFirst().pos().getY() == -1, "carpet support");
            mapArt.action("start");
        });
        test.waitTicks(44);
        test.runOnClient(mc -> {
            check(mapArt.job().phase() == ArtJob.Phase.Done, "support: " + mapArt.status());
            check(mc.level.getBlockState(new BlockPos(-1,150,1)).is(Blocks.COBBLESTONE), "helper below origin");
            mapArt.action("reset");
            mapArt.travel.setValue(thunder.hack.features.modules.player.MapArt.Travel.Rows);
            mapArt.setInput(new BlockPos(1,150,-1));
            mapArt.load("row.schem");
        });
        command.accept("fill -3 149 -4 13 149 1 stone");
        command.accept("give @a red_wool 16");
        test.waitFor(mc -> mapArt.plan() != null);
        test.runOnClient(mc -> mapArt.action("start"));
        test.waitTicks(200);
        test.runOnClient(mc -> {
            check(mapArt.job().phase() == ArtJob.Phase.Done && mc.player.getX() > 5,
                    "walk row: " + mapArt.status() + " at " + mc.player.position());
            mapArt.travel.setValue(thunder.hack.features.modules.player.MapArt.Travel.Stationary);
            mapArt.load("broken.schem");
        });
        test.waitFor(mc -> mapArt.status().equals(thunder.hack.features.modules.player.MapArt.tr("Failed")));
        test.runOnClient(mc -> {
            mapArt.setInput(new BlockPos(-65, 999, 0));
            mapArt.load("large.schem");
        });
        test.waitFor(mc -> mapArt.plan() != null);
        test.runOnClient(mc -> {
            mapArt.debug.setValue(false);
            mapArt.action("start");
            check(mapArt.job().cursor() == 0 && mapArt.plan().cells().size() == 65792, "instant large Start");
        });
        test.waitTicks(6);
        test.runOnClient(mc -> {
            check(mapArt.job().cursor() > 0 && mapArt.job().cursor() <= 192 * 10, "bounded runtime scan");
            mapArt.action("reset");
            mapArt.disable();
        });
    }
}
