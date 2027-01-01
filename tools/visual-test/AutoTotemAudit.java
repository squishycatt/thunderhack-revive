package smoke;

import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.world.item.Items;
import thunder.hack.features.modules.combat.AutoTotem;
import thunder.hack.gui.mainmenu.MainMenuScreen;
import static thunder.hack.core.manager.client.ModuleManager.autoTotem;

public final class AutoTotemAudit implements FabricClientGameTest {
    private static void check(boolean ok, String message) { if (!ok) throw new AssertionError(message); }

    @Override public void runTest(ClientGameTestContext test) {
        test.waitForScreen(MainMenuScreen.class);
        try (var world = test.worldBuilder().create()) {
            test.waitFor(mc -> mc.player != null && mc.level != null && mc.gui.screen() == null);
            var server = world.getServer();
            server.runCommand("gamemode survival @a");
            server.runCommand("difficulty normal");
            server.runCommand("clear @a");
            server.runCommand("fill -5 200 -5 5 200 5 stone");
            server.runCommand("tp @a 0.5 201 0.5");
            server.runCommand("item replace entity @a hotbar.0 with minecraft:stick");
            server.runCommand("item replace entity @a hotbar.5 with minecraft:totem_of_undying");
            server.runCommand("item replace entity @a inventory.0 with minecraft:totem_of_undying");
            server.runCommand("item replace entity @a weapon.offhand with minecraft:shield");
            test.waitTicks(10);
            try {
                test.runOnClient(mc -> {
                    mc.player.getInventory().setSelectedSlot(0);
                    autoTotem.mode.setValue(AutoTotem.Mode.Smart);
                    autoTotem.health.setValue(10);
                    autoTotem.delay.setValue(0);
                    autoTotem.explosion.setValue(true);
                    autoTotem.fall.setValue(true);
                    autoTotem.enable();
                });
                test.waitTicks(5);
                test.runOnClient(mc -> {
                    check(!autoTotem.isLocked() && mc.player.getOffhandItem().is(Items.SHIELD), "Smart: safe shield retained");
                    check(autoTotem.getDisplayInfo().equals("2"), "totem count");
                    autoTotem.mode.setValue(AutoTotem.Mode.Strict);
                });
                test.waitTicks(5);
                server.runOnServer(s -> {
                    var p = s.getPlayerList().getPlayers().getFirst();
                    check(p.getOffhandItem().is(Items.TOTEM_OF_UNDYING), "Strict: server offhand missing totem");
                    check(p.getInventory().getItem(5).is(Items.SHIELD), "previous shield lost");
                    check(p.getMainHandItem().is(Items.STICK), "selected item changed");
                });
                // Actual survival pop: remaining totem in inventory must refill offhand.
                server.runCommand("damage @p 100 minecraft:generic");
                test.waitTicks(10);
                server.runOnServer(s -> {
                    var p = s.getPlayerList().getPlayers().getFirst();
                    check(p.isAlive(), "totem did not save player");
                    check(p.getOffhandItem().is(Items.TOTEM_OF_UNDYING), "replacement after real pop");
                });
                test.runOnClient(mc -> {
                    check(mc.player.inventoryMenu.getCarried().isEmpty(), "nonempty cursor after swap");
                    check(autoTotem.getDisplayInfo().equals("1"), "count after pop");
                    autoTotem.disable();
                });
                // Smart threshold, independent of Strict and explosion.
                server.runCommand("clear @a");
                server.runCommand("effect clear @a");
                server.runOnServer(s -> s.getPlayerList().getPlayers().getFirst().setHealth(3f));
                server.runCommand("item replace entity @a inventory.0 with minecraft:totem_of_undying");
                server.runCommand("item replace entity @a weapon.offhand with minecraft:shield");
                test.waitTicks(5);
                test.runOnClient(mc -> {
                    autoTotem.mode.setValue(AutoTotem.Mode.Smart);
                    autoTotem.explosion.setValue(false);
                    autoTotem.enable();
                });
                test.waitTicks(5);
                check(test.computeOnClient(mc -> mc.player.getOffhandItem().is(Items.TOTEM_OF_UNDYING)), "Smart low-health equip");
                test.runOnClient(mc -> autoTotem.disable());

                // Meteor Smart must also react to predicted crystal damage at full HP.
                server.runOnServer(s -> s.getPlayerList().getPlayers().getFirst().setHealth(20f));
                server.runCommand("clear @a");
                server.runCommand("item replace entity @a inventory.1 with minecraft:totem_of_undying");
                server.runCommand("item replace entity @a weapon.offhand with minecraft:shield");
                test.waitTicks(5);
                test.runOnClient(mc -> {
                    check(mc.player.getHealth() > 10, "crystal fixture not healed");
                    autoTotem.explosion.setValue(true);
                    autoTotem.enable();
                });
                test.waitTicks(3);
                check(test.computeOnClient(mc -> mc.player.getOffhandItem().is(Items.SHIELD)), "Smart at full health");
                server.runCommand("summon minecraft:end_crystal 2.5 201 0.5");
                test.waitTicks(6);
                check(test.computeOnClient(mc -> mc.player.getOffhandItem().is(Items.TOTEM_OF_UNDYING)), "Smart crystal prediction");
                test.runOnClient(mc -> autoTotem.disable());
            } finally {
                test.runOnClient(mc -> { if (autoTotem.isEnabled()) autoTotem.disable(); });
            }
        }
        test.runOnClient(mc -> { var menu = MainMenuScreen.getInstance(); menu.confirm=true; mc.gui.setScreen(new TitleScreen()); });
        test.waitForScreen(TitleScreen.class);
        System.out.println("AUTO_TOTEM_TEST_PASS");
    }
}
