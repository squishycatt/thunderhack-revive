package smoke;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.concurrent.atomic.AtomicReference;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.item.Items;
import thunder.hack.features.modules.combat.ElytraTarget;
import thunder.hack.gui.mainmenu.MainMenuScreen;
import static thunder.hack.core.manager.client.ModuleManager.*;

/** Local, disposable Minecraft world: no public servers, no account input. */
public final class ElytraTargetAutoAudit implements FabricClientGameTest {
    private static void check(boolean ok, String message) { if (!ok) throw new AssertionError(message); }
    private static Entity target() {
        try {
            var f = ElytraTarget.class.getDeclaredField("target");
            f.setAccessible(true);
            return (Entity) f.get(elytraTarget);
        } catch (ReflectiveOperationException e) { throw new AssertionError(e); }
    }
    @Override public void runTest(ClientGameTestContext test) {
        test.waitForScreen(MainMenuScreen.class);
        try (var world = test.worldBuilder().create()) {
            test.waitFor(mc -> mc.player != null && mc.level != null && mc.gui.screen() == null);
            var server = world.getServer();
            server.runCommand("gamemode survival @a");
            server.runCommand("difficulty normal");
            server.runCommand("clear @a");
            server.runCommand("fill -6 201 -6 6 218 40 air");
            server.runCommand("fill -8 200 -8 8 200 44 stone");
            server.runCommand("tp @a 0.5 201 0.5 0 0");
            server.runCommand("item replace entity @a armor.chest with minecraft:elytra");
            server.runCommand("item replace entity @a hotbar.0 with minecraft:stick");
            server.runCommand("item replace entity @a hotbar.5 with minecraft:diamond_sword");
            server.runCommand("item replace entity @a hotbar.7 with minecraft:firework_rocket[minecraft:fireworks={flight_duration:1,explosions:[]}] 4");
            server.runCommand("summon minecraft:husk 0.5 204 15.5 {NoAI:1b,NoGravity:1b,PersistenceRequired:1b,Silent:1b,Health:5f}");
            server.runCommand("summon minecraft:husk 0.5 204 28.5 {NoAI:1b,NoGravity:1b,PersistenceRequired:1b,Silent:1b}");
            test.waitTicks(20);
            int near = test.computeOnClient(mc -> mc.level.getEntitiesOfClass(Husk.class, mc.player.getBoundingBox().inflate(40)).stream()
                    .min(java.util.Comparator.comparingDouble(e -> mc.player.distanceToSqr(e))).orElseThrow().getId());
            var glide = new AtomicInteger(); var rockets = new AtomicInteger(4);
            var health = new AtomicReference<Float>(5f);
            var travel = new AtomicReference<Double>(0d);
            try {
                test.runOnClient(mc -> {
                    mc.player.getInventory().setSelectedSlot(0);
                    check(mc.player.onGround(), "launch fixture not grounded");
                    check(!aura.isEnabled() && !spearAura.isEnabled() && !maceAura.isEnabled(), "other aura active");
                    elytraTarget.targetMobs.setValue(true);
                    elytraTarget.autoTakeoff.setValue(true);
                    elytraTarget.autoAttack.setValue(true);
                    elytraTarget.autoWeapon.setValue(true);
                    elytraTarget.lockTarget.setValue(true);
                    elytraTarget.enable();
                });
                test.waitTicks(3);
                test.runOnClient(mc -> {
                    check(target() != null && target().getId() == near, "nearest target not selected");
                    check(mc.player.getMainHandItem().is(Items.DIAMOND_SWORD), "automatic weapon selection");
                });
                server.runCommand("summon minecraft:husk -3.5 205 6.5 {NoAI:1b,NoGravity:1b,PersistenceRequired:1b,Silent:1b}");
                test.waitTicks(2);
                test.runOnClient(mc -> check(target() != null && target().getId() == near, "target lock stolen by new nearby mob"));
                for (int i=0; i<100 && health.get()>0; ++i) {
                    test.waitTicks(1);
                    server.runOnServer(s -> {
                        var p = s.getPlayerList().getPlayers().getFirst();
                        if (p.isFallFlying()) glide.incrementAndGet();
                        travel.accumulateAndGet(p.getZ(), Math::max);
                        rockets.accumulateAndGet(p.getInventory().countItem(Items.FIREWORK_ROCKET), Math::min);
                        Entity e = p.level().getEntity(near);
                        if (e instanceof Husk h) health.accumulateAndGet(h.getHealth(), Math::min);
                    });
                }
                System.out.println("ELYTRA_AUTO_RESULT glidingSamples="+glide.get()+" rockets="+rockets.get()+" z="+travel.get()+" HP="+health.get());
                check(glide.get()>0 && rockets.get()<4 && travel.get()>4, "automatic flight or rocket failed");
                check(health.get()<=0, "internal attack did not kill local test mob");
            } finally {
                test.runOnClient(mc -> {
                    if (elytraTarget.isEnabled()) elytraTarget.disable();
                    check(mc.player.getMainHandItem().is(Items.STICK), "original hotbar item not restored");
                });
            }
        }
        test.runOnClient(mc -> {var menu = MainMenuScreen.getInstance(); menu.confirm=true; try { mc.gui.setScreen(new TitleScreen()); } finally { menu.confirm=true; }});
        test.waitForScreen(TitleScreen.class);
        System.out.println("ELYTRA_AUTO_TEST_PASS");
    }
}
