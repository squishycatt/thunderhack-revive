package smoke;

import com.mojang.authlib.GameProfile;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.Items;
import thunder.hack.core.Managers;
import thunder.hack.events.impl.EventPostSync;
import thunder.hack.events.impl.EventTick;
import thunder.hack.features.modules.Module;
import thunder.hack.features.modules.combat.AutoCrystal;
import thunder.hack.gui.mainmenu.MainMenuScreen;
import thunder.hack.setting.Setting;

import java.lang.reflect.Method;
import java.util.Map;
import java.util.UUID;
import java.util.function.Consumer;

import static thunder.hack.core.manager.client.ModuleManager.autoCrystal;
import static thunder.hack.core.manager.client.ModuleManager.autoCrystalBase;

/** Run as a fabric-client-gametest entrypoint or call run in a disposable local world. */
public final class CrystalStateAudit implements FabricClientGameTest {
    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }

    @SuppressWarnings("unchecked")
    private static <T> Setting<T> setting(Module module, String name) {
        return (Setting<T>) java.util.Objects.requireNonNull(module.getSettingByName(name), name);
    }

    @Override public void runTest(ClientGameTestContext test) {
        test.waitForScreen(MainMenuScreen.class);
        test.runOnClient(mc -> {
            check(mc.player == null, "expected title screen");
            autoCrystal.calcRotations();
        });
        try (var world = test.worldBuilder().create()) {
            test.waitFor(mc -> mc.player != null && mc.level != null && mc.gui.screen() == null);
            run(test, world.getServer()::runCommand);
        }
    }

    public static void run(ClientGameTestContext test, Consumer<String> command) {
        command.accept("difficulty normal");
        command.accept("gamemode survival @a");
        command.accept("fill -6 99 -6 10 99 8 stone");
        command.accept("fill -6 100 -6 10 109 8 air");
        command.accept("tp @a 0.5 100 0.5 -90 25");
        command.accept("effect give @a minecraft:resistance 60 4 true");
        command.accept("clear @a");
        command.accept("item replace entity @a hotbar.0 with minecraft:stick");
        command.accept("item replace entity @a hotbar.7 with minecraft:obsidian 4");
        test.waitTicks(25);
        test.runOnClient(mc -> {
            check(!autoCrystal.isEnabled() && !autoCrystalBase.isEnabled(), "fixture needs disabled modules");
            var enemy = new RemotePlayer(mc.level, new GameProfile(UUID.randomUUID(), "CSEnemy"));
            var ally = new RemotePlayer(mc.level, new GameProfile(UUID.randomUUID(), "CSFriend"));
            enemy.setId(-31841);
            ally.setId(-31842);
            enemy.setPos(5.5, 100, 0.5);
            ally.setPos(32.5, 100, 0.5);
            mc.level.addEntity(enemy);
            mc.level.addEntity(ally);
            var delay = CrystalStateAudit.<Integer>setting(autoCrystalBase, "CalcDelay");
            int prevDelay = delay.getValue();
            boolean prevProtect = autoCrystal.protectFriends.getValue();
            try {
                mc.player.getInventory().setSelectedSlot(0);
                Managers.FRIEND.addFriend("CSFriend");
                autoCrystal.enable();
                autoCrystalBase.enable();
                delay.setValue(0);
                BlockPos ghost = new BlockPos(3, 100, 0);
                autoCrystal.protectFriends.setValue(false);
                var baseline = autoCrystalBase.getPlaceData(ghost, enemy);
                check(baseline != null && baseline.damage() > autoCrystal.maxSelfDamage.getValue(), "invalid ghost fixture");
                autoCrystal.protectFriends.setValue(true);
                check(autoCrystalBase.getPlaceData(ghost, enemy) != null, "far friend incorrectly inherited enemy damage");
                ally.setPos(3.5, 100, 3.5);
                check(autoCrystalBase.getPlaceData(ghost, enemy) == null, "near friend not protected");
                ally.setPos(32.5, 100, 0.5);
                autoCrystalBase.onTick(new EventTick());
                check(autoCrystalBase.isWorth(), "expected valid base plan");
                var cancelled = new EventPostSync();
                cancelled.cancel();
                autoCrystalBase.onPostSync(cancelled);
                check(autoCrystalBase.isWorth() && mc.player.getInventory().getItem(7).getCount() == 4, "cancelled event consumed plan or inventory");
                enemy.setPos(40.5, 100, 0.5);
                check(!autoCrystalBase.isWorth(), "out-of-range target retained");
                autoCrystalBase.onPostSync(new EventPostSync());
                check(mc.player.getInventory().getItem(7).getCount() == 4 && mc.player.getMainHandItem().is(Items.STICK),
                        "stale plan modified inventory");
                enemy.setPos(5.5, 100, 0.5);
                autoCrystalBase.onTick(new EventTick());
                check(autoCrystalBase.isWorth(), "replacement plan not computed");
                autoCrystalBase.disable();
                autoCrystalBase.enable();
                check(!autoCrystalBase.isWorth(), "plan survived toggle");
                autoCrystalBase.onTick(new EventTick());
                check(autoCrystalBase.isWorth(), "expected plan before logout");
                autoCrystalBase.onLogout();
                check(!autoCrystalBase.isWorth(), "plan survived logout");
                renderHistory();
                System.out.println("REVIVE_VISUAL_TEST CrystalStateAudit PASS: ghost friends, stale target, toggle/logout, render TTL");
            } finally {
                if (autoCrystalBase.isEnabled()) autoCrystalBase.disable();
                if (autoCrystal.isEnabled()) autoCrystal.disable();
                delay.setValue(prevDelay);
                autoCrystal.protectFriends.setValue(prevProtect);
                Managers.FRIEND.removeFriend("CSFriend");
                mc.level.removeEntity(enemy.getId(), Entity.RemovalReason.DISCARDED);
                mc.level.removeEntity(ally.getId(), Entity.RemovalReason.DISCARDED);
            }
        });
    }

    private static void renderHistory() {
        var flag = CrystalStateAudit.<Boolean>setting(autoCrystal, "Render");
        boolean before = flag.getValue();
        try {
            Method record = AutoCrystal.class.getDeclaredMethod("recordRenderPosition", BlockPos.class, long.class);
            Method expire = AutoCrystal.class.getDeclaredMethod("expireRenderHistory", long.class);
            var points = AutoCrystal.class.getDeclaredField("renderPositions");
            record.setAccessible(true);
            expire.setAccessible(true);
            points.setAccessible(true);
            Map<?, ?> map = (Map<?, ?>) points.get(autoCrystal);
            flag.setValue(false);
            expire.invoke(autoCrystal, 1000L);
            for (int i = 0; i < 32; ++i) record.invoke(autoCrystal, new BlockPos(i, 100, 0), 1000L);
            check(map.isEmpty(), "disabled renderer retained positions");
            flag.setValue(true);
            record.invoke(autoCrystal, BlockPos.ZERO, 1200L);
            record.invoke(autoCrystal, BlockPos.ZERO.above(), 1400L);
            expire.invoke(autoCrystal, 1701L);
            check(map.size() == 1 && map.containsKey(BlockPos.ZERO.above()), "incorrect render TTL");
            flag.setValue(false);
            expire.invoke(autoCrystal, 1702L);
            check(map.isEmpty(), "render trail survived hiding");
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        } finally {
            flag.setValue(before);
        }
    }
}
