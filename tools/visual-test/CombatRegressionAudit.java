package smoke;

import java.util.Arrays;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import thunder.hack.core.manager.client.ModuleManager;
import thunder.hack.gui.mainmenu.MainMenuScreen;

public final class CombatRegressionAudit implements FabricClientGameTest {
    @Override public void runTest(ClientGameTestContext test) {
        test.waitForScreen(MainMenuScreen.class);
        test.runOnClient(mc -> ModuleManager.autoCrystal.calcRotations());
        try (var world = test.worldBuilder().create()) {
            test.waitFor(mc -> mc.player != null && mc.level != null && mc.gui.screen() == null);
            var server = world.getServer();
            int oldMode = test.computeOnClient(mc -> Arrays.asList(ModuleManager.noFall.mode.getModes()).indexOf(ModuleManager.noFall.mode.currentEnumName()));
            test.runOnClient(mc -> {
                var mode = ModuleManager.noFall.mode;
                mode.setEnumByNumber(Arrays.asList(mode.getModes()).indexOf("Items"));
                ModuleManager.noFall.enable();
                ModuleManager.strafe.enable();
            });
            try {
                MaceAuraAudit.run(test, server::runCommand);
                System.out.println("REVIVE_COMBAT_REGRESSION MaceAura PASS");
                SpearAuraAudit.run(test, server::runCommand);
                System.out.println("REVIVE_COMBAT_REGRESSION SpearAura PASS");
                CombatAudit.run(test, server::runCommand);
                System.out.println("REVIVE_COMBAT_REGRESSION AutoCrystal PASS");
            } finally {
                test.runOnClient(mc -> {
                    ModuleManager.strafe.disable();
                    ModuleManager.noFall.disable();
                    ModuleManager.noFall.mode.setEnumByNumber(oldMode);
                });
            }
            CrystalStateAudit.run(test, server::runCommand);
        }
        // Fabric's runner requires the vanilla TitleScreen, while the mod normally
        // redirects it into its own main menu. Mirror FeatureAudit's cleanup.
        test.runOnClient(mc -> {
            var menu = MainMenuScreen.getInstance();
            menu.confirm = true;
            try {
                mc.gui.setScreen(new net.minecraft.client.gui.screens.TitleScreen());
            } finally {
                menu.confirm = true;
            }
        });
        test.waitForScreen(net.minecraft.client.gui.screens.TitleScreen.class);
        System.out.println("REVIVE_COMBAT_REGRESSION PASS");
    }
}
