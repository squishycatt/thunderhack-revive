package smoke;

import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import thunder.hack.features.modules.MeteorModule;

import static thunder.hack.core.manager.client.ModuleManager.*;

final class MeteorAudit {
    private static boolean active(String name) {
        try {
            var registry = Class.forName("meteordevelopment.meteorclient.systems.modules.Modules");
            var module = registry.getMethod("get", String.class).invoke(registry.getMethod("get").invoke(null), name);
            return (boolean) module.getClass().getMethod("isActive").invoke(module);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(name, e);
        }
    }

    static void run(ClientGameTestContext test, TestServerContext server) {
        var modules = new MeteorModule[]{elytraPlus, noSlow, multitask, noFall};
        String[] names = {"elytra-fly", "no-slow", "multitask", "no-fall"};
        server.runCommand("gamemode survival @a");
        server.runCommand("clear @a");
        server.runCommand("effect clear @a");
        server.runCommand("effect give @a minecraft:instant_health 1 4 true");
        server.runCommand("fill -10 200 -10 10 200 10 stone");
        server.runCommand("fill -2 201 -2 2 216 2 air");
        server.runCommand("tp @a 0.5 201 0.5 0 0");
        test.waitTicks(25);
        try {
            for (int i = 0; i < modules.length; i++) {
                var module = modules[i];
                String name = names[i];
                test.runOnClient(mc -> {
                    module.meteor.setValue(true);
                    module.enable();
                });
                test.waitTicks(4);
                test.runOnClient(mc -> {
                    if (!active(name) || !module.usesMeteor()) throw new AssertionError("enable " + name);
                    module.disable();
                    if (active(name)) throw new AssertionError("disable " + name);
                });
            }
            drop(test, server, false);
            server.runCommand("effect give @a minecraft:instant_health 1 4 true");
            test.waitTicks(20);
            test.runOnClient(mc -> {
                noSlow.enable();
                multitask.enable();
                noFall.enable();
            });
            drop(test, server, true);
        } finally {
            test.runOnClient(mc -> {
                for (var module : modules) {
                    if (module.isEnabled()) module.disable();
                    module.meteor.setValue(false);
                }
            });
        }
    }

    private static void drop(ClientGameTestContext test, TestServerContext server, boolean protectedFall) {
        server.runCommand("tp @a 0.5 214 0.5 0 0");
        test.waitFor(mc -> mc.player.getY() > 211, 20);
        test.waitTicks(43);
        server.runOnServer(s -> {
            var player = s.getPlayerList().getPlayers().getFirst();
            if (!player.onGround() || !player.getInventory().isEmpty() || (player.getHealth() == 20) != protectedFall)
                throw new AssertionError("NoFall enabled=" + protectedFall + " health=" + player.getHealth());
        });
    }
}
