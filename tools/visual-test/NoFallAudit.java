package smoke;

import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.core.BlockPos;
import net.minecraft.stats.Stats;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;

import java.util.Arrays;

import static thunder.hack.core.manager.client.ModuleManager.noFall;

final class NoFallAudit {
    private static final BlockPos LANDING = new BlockPos(0, 285, 0);

    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError("NoFall: " + message);
    }

    static void run(ClientGameTestContext test, TestServerContext server) {
        server.runCommand("difficulty normal");
        server.runCommand("gamemode survival @a");
        // CombatAudit grants resistance. Without this reset a missed clutch could pass.
        server.runCommand("effect clear @a");
        server.runCommand("effect give @a minecraft:instant_health 1 4 true");
        server.runCommand("clear @a");
        server.runCommand("fill -6 284 -6 6 284 6 stone");
        server.runCommand("fill -6 285 -6 6 312 6 air");
        server.runCommand("tp @a 0.5 285 0.5 45 0");
        server.runCommand("item replace entity @a hotbar.0 with minecraft:stick");
        test.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(0));
        test.waitTicks(25);
        var previous = test.computeOnClient(mc -> noFall.mode.currentEnumName());
        boolean inventory = test.computeOnClient(mc -> noFall.inventory.getValue());
        try {
            test.runOnClient(mc -> {
                noFall.mode.setEnumByNumber(Arrays.asList(noFall.mode.getModes()).indexOf("Items"));
                check(noFall.mode.currentEnumName().equals("Items"), "Items mode unavailable");
                noFall.enable();
            });
            drop(test, server, 13);
            server.runOnServer(s -> {
                var player = s.getPlayerList().getPlayers().getFirst();
                check(player.onGround() && player.getHealth() < 20, "control drop without a rescue item did not hurt");
            });
            server.runCommand("effect give @a minecraft:instant_health 1 4 true");
            server.runCommand("item replace entity @a hotbar.6 with minecraft:ender_pearl");
            test.waitTicks(15);
            drop(test, server, 5);
            server.runOnServer(s -> check(s.getPlayerList().getPlayers().getFirst().getInventory()
                    .getItem(6).is(Items.ENDER_PEARL), "small drop wasted a pearl"));
            server.runCommand("effect give @a minecraft:instant_health 1 4 true");
            server.runCommand("item replace entity @a hotbar.6 with minecraft:water_bucket");
            test.waitTicks(20);
            int uses = server.computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().getStats()
                    .getValue(Stats.ITEM_USED, Items.WATER_BUCKET));
            int damage = server.computeOnServer(s -> s.getPlayerList().getPlayers().getFirst().getStats()
                    .getValue(Stats.CUSTOM, Stats.DAMAGE_TAKEN));
            test.runOnClient(mc -> mc.player.jumpFromGround());
            test.waitFor(mc -> mc.player.getY() > LANDING.getY() + 0.25, 10);
            test.waitTicks(20);
            checkBucket(server, uses, damage, 6, "short jump");
            for (int height : new int[]{13, 25}) {
                drop(test, server, height);
                checkBucket(server, ++uses, damage, 6, "water drop " + height);
                test.runOnClient(mc -> check(mc.player.getInventory().getSelectedSlot() == 0
                        && mc.player.getInventory().getItem(6).is(Items.WATER_BUCKET), "client slot or bucket not restored"));
            }
            test.runOnClient(mc -> noFall.inventory.setValue(true));
            for (int slot = 1; slot < 9; slot++)
                server.runCommand("item replace entity @a hotbar." + slot + " with minecraft:stone 64");
            server.runCommand("item replace entity @a weapon.offhand with minecraft:totem_of_undying");
            server.runCommand("item replace entity @a inventory.4 with minecraft:water_bucket");
            test.waitTicks(5);
            drop(test, server, 17);
            checkBucket(server, ++uses, damage, 13, "full hotbar");
            server.runOnServer(s -> {
                var player = s.getPlayerList().getPlayers().getFirst();
                check(player.getOffhandItem().is(Items.TOTEM_OF_UNDYING), "offhand totem changed");
                for (int i = 1; i < 9; i++)
                    check(player.getInventory().getItem(i).is(Items.STONE) && player.getInventory().getItem(i).getCount() == 64,
                            "hotbar changed at " + i);
            });
            server.runCommand("item replace entity @a inventory.4 with minecraft:air");
            server.runCommand("item replace entity @a weapon.offhand with minecraft:water_bucket");
            test.waitTicks(5);
            drop(test, server, 14);
            checkBucket(server, ++uses, damage, net.minecraft.world.entity.player.Inventory.SLOT_OFFHAND, "offhand");
            server.runCommand("item replace entity @a weapon.offhand with minecraft:air");
            server.runCommand("item replace entity @a hotbar.6 with minecraft:cobweb");
            test.waitTicks(5);
            drop(test, server, 8);
            server.runOnServer(s -> {
                var player = s.getPlayerList().getPlayers().getFirst();
                check(player.level().getBlockState(LANDING).is(Blocks.COBWEB) && player.getInventory().getItem(6).isEmpty()
                        && player.getMainHandItem().is(Items.STICK), "web placement or slot restoration");
                // A cobweb can slow descent for several seconds before the feet hit the floor.
                check(player.getY() < LANDING.getY() + 1 && player.fallDistance < 1 && player.getHealth() == 20
                        && player.getStats().getValue(Stats.CUSTOM, Stats.DAMAGE_TAKEN) == damage, "web did not arrest fall");
            });
        } finally {
            test.runOnClient(mc -> {
                noFall.disable();
                noFall.inventory.setValue(inventory);
                noFall.mode.setEnumByNumber(Arrays.asList(noFall.mode.getModes()).indexOf(previous));
            });
        }
    }

    private static void drop(ClientGameTestContext test, TestServerContext server, int height) {
        server.runCommand("tp @a 0.5 " + (LANDING.getY() + height) + " 0.5 45 0");
        test.waitFor(mc -> mc.player.getY() > LANDING.getY() + height - 3, 20);
        test.waitFor(mc -> mc.player.getY() < LANDING.getY() + 1, 60);
        test.waitTicks(40);
    }

    private static void checkBucket(TestServerContext server, int uses, int damage, int slot, String label) {
        server.runOnServer(s -> {
            var player = s.getPlayerList().getPlayers().getFirst();
            int actual = player.getStats().getValue(Stats.ITEM_USED, Items.WATER_BUCKET);
            check(player.onGround() && player.getHealth() == 20
                    && player.getStats().getValue(Stats.CUSTOM, Stats.DAMAGE_TAKEN) == damage,
                    label + " hp=" + player.getHealth() + " pos=" + player.position() + " uses=" + actual);
            check(actual == uses && player.getInventory().getItem(slot).is(Items.WATER_BUCKET)
                    && player.getMainHandItem().is(Items.STICK) && player.level().getBlockState(LANDING).isAir(),
                    label + " uses=" + actual + " expected=" + uses + " slot=" + player.getInventory().getItem(slot));
        });
    }
}
