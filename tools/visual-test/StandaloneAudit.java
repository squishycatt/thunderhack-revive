package smoke;

import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.fabricmc.fabric.api.client.gametest.v1.context.TestServerContext;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket;
import thunder.hack.features.modules.movement.NoFall;
import thunder.hack.features.modules.movement.ElytraPlus;
import thunder.hack.gui.clickui.ModuleButton;
import thunder.hack.core.Managers;

import static thunder.hack.core.manager.client.ModuleManager.*;

final class StandaloneAudit {
    static void run(ClientGameTestContext test, TestServerContext server) {
        server.runCommand("gamemode survival @a");
        server.runCommand("clear @a");
        server.runCommand("effect clear @a");
        server.runCommand("effect give @a minecraft:instant_health 1 4 true");
        server.runCommand("fill -10 200 -10 10 200 50 stone");
        server.runCommand("fill -2 201 -2 2 232 50 air");
        server.runCommand("tp @a 0.5 201 0.5 0 0");
        test.waitTicks(25);
        test.runOnClient(mc -> {
            for (var mod : java.util.List.of(elytraPlus, noFall, noSlow, multitask)) {
                var button = new ModuleButton(mod);
                for (var setting : mod.getSettings()) {
                    if (setting.getName().equals("Meteor")) throw new AssertionError("bridge " + mod.getName());
                    if (java.util.Set.of("Enabled", "Keybind", "Drawn").contains(setting.getName())) continue;
                    if (button.getElements().stream().noneMatch(widget -> widget.getSetting() == setting))
                        throw new AssertionError("missing widget " + setting.getName());
                }
            }
        });
        server.runCommand("item replace entity @a weapon.mainhand with minecraft:shield");
        test.waitTicks(8);
        test.runOnClient(mc -> {
            var hit = mc.hitResult;
            try {
                var player = mc.player;
                var modify = player.getClass().getDeclaredMethod("modifyInput", net.minecraft.world.phys.Vec2.class);
                var attack = net.minecraft.client.Minecraft.class.getDeclaredMethod("continueAttack", boolean.class);
                modify.setAccessible(true);
                attack.setAccessible(true);
                player.startUsingItem(net.minecraft.world.InteractionHand.MAIN_HAND);
                if (!player.isUsingItem()) throw new AssertionError("shield not active");
                var input = new net.minecraft.world.phys.Vec2(0, 1);
                var slow = (net.minecraft.world.phys.Vec2) modify.invoke(player, input);
                noSlow.enable();
                var fast = (net.minecraft.world.phys.Vec2) modify.invoke(player, input);
                if (fast.y <= slow.y || fast.y < 0.9f) throw new AssertionError("shield speed " + slow.y + " -> " + fast.y);
                var floor = player.blockPosition().below();
                mc.hitResult = new net.minecraft.world.phys.BlockHitResult(net.minecraft.world.phys.Vec3.atCenterOf(floor),
                        net.minecraft.core.Direction.UP, floor, false);
                attack.invoke(mc, true);
                if (mc.gameMode.isDestroying()) throw new AssertionError("unexpected control mining");
                multitask.enable();
                attack.invoke(mc, true);
                if (!mc.gameMode.isDestroying() || !player.isUsingItem()) throw new AssertionError("shield mining");
                System.out.println("REVIVE_VISUAL_TEST shield mining and speed " + slow.y + " -> " + fast.y);
            } catch (ReflectiveOperationException e) {
                throw new AssertionError(e);
            } finally {
                mc.hitResult = hit;
                mc.gameMode.stopDestroyBlock();
                mc.player.stopUsingItem();
                multitask.disable();
                noSlow.disable();
            }
        });
        server.runCommand("clear @a");
        test.waitTicks(5);
        drop(test, server, false);
        server.runCommand("effect give @a minecraft:instant_health 1 4 true");
        test.waitTicks(20);
        test.runOnClient(mc -> {
            noFall.mode.setValue(NoFall.Mode.Packet);
            noFall.enable();
            multitask.enable();
            noSlow.enable();
            Managers.CONFIG.save(new java.io.File(mc.gameDirectory, "native.th"));
        });
        drop(test, server, true);
        test.runOnClient(mc -> {
            noFall.disable();
            multitask.disable();
            noSlow.disable();
        });
        server.runCommand("item replace entity @a armor.chest with minecraft:elytra");
        server.runCommand("tp @a 0.5 230 0.5 0 0");
        test.waitTicks(4);
        test.runOnClient(mc -> {
            elytraPlus.flightMode.setValue(ElytraPlus.ElytraFlightModes.Vanilla);
            elytraPlus.enable();
            if (!mc.player.tryToStartFallFlying()) throw new AssertionError("start glide");
            mc.player.connection.send(new ServerboundPlayerCommandPacket(mc.player, ServerboundPlayerCommandPacket.Action.START_FALL_FLYING));
            mc.options.keyUp.setDown(true);
        });
        test.waitTicks(10);
        test.runOnClient(mc -> {
            mc.options.keyUp.setDown(false);
            if (!mc.player.isFallFlying() || mc.player.getZ() < 5) throw new AssertionError("flight " + mc.player.position());
            elytraPlus.flightMode.setValue(ElytraPlus.ElytraFlightModes.Pitch40);
        });
        test.waitTicks(2);
        test.runOnClient(mc -> {
            if (!elytraPlus.isEnabled() || Math.abs(mc.player.getXRot() - 37.72f) > 2)
                throw new AssertionError("Pitch40 " + mc.player.getXRot());
            elytraPlus.flightMode.setValue(ElytraPlus.ElytraFlightModes.Bounce);
        });
        test.waitTicks(2);
        test.runOnClient(mc -> {
            if (!mc.options.keyUp.isDown() || Math.abs(mc.player.getXRot() - 85) > 1)
                throw new AssertionError("Bounce " + mc.player.getXRot());
            elytraPlus.flightMode.setValue(ElytraPlus.ElytraFlightModes.Packet);
        });
        test.waitTicks(2);
        test.runOnClient(mc -> {
            if (!elytraPlus.canPacketEfly() || mc.options.keyUp.isDown() || mc.options.keyJump.isDown())
                throw new AssertionError("Packet transition or lingering movement");
            elytraPlus.disable();
            if (mc.player.getAbilities().flying) throw new AssertionError("flight flag not restored");
            elytraPlus.flightMode.setValue(ElytraPlus.ElytraFlightModes.Vanilla);
            System.out.println("REVIVE_VISUAL_TEST Vanilla/Pitch40/Bounce/Packet transition passed");
        });
        server.runCommand("tp @a 0.5 201 0.5 0 0");
        server.runCommand("clear @a");
        test.waitTicks(10);
    }

    private static void drop(ClientGameTestContext test, TestServerContext server, boolean enabled) {
        server.runCommand("tp @a 0.5 214 0.5 0 0");
        test.waitFor(mc -> mc.player.getY() > 211, 20);
        test.waitTicks(43);
        server.runOnServer(s -> {
            var player = s.getPlayerList().getPlayers().getFirst();
            if (!player.onGround() || !player.getInventory().isEmpty() || (player.getHealth() == 20) != enabled)
                throw new AssertionError("NoFall enabled=" + enabled + " health=" + player.getHealth());
            System.out.println("REVIVE_VISUAL_TEST NoFall " + enabled + " HP " + player.getHealth());
        });
    }
}
