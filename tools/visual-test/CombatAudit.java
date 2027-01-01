package smoke;

import com.mojang.authlib.GameProfile;
import meteordevelopment.orbit.listeners.ConsumerListener;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundDamageEventPacket;
import net.minecraft.network.protocol.game.ClientboundExplodePacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.item.Items;
import thunder.hack.ThunderHack;
import thunder.hack.core.Managers;
import thunder.hack.events.impl.PacketEvent;
import thunder.hack.features.modules.combat.AutoCrystal;
import thunder.hack.features.modules.combat.MaceAura;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

import static thunder.hack.core.manager.client.ModuleManager.*;

final class CombatAudit {
    private static void check(boolean ok, String message) {
        if (!ok) throw new AssertionError(message);
    }

    static void run(ClientGameTestContext test, Consumer<String> command) {
        command.accept("difficulty normal");
        command.accept("gamemode survival @a");
        command.accept("effect give @a minecraft:instant_health 1 4 true");
        command.accept("fill -10 150 -10 10 150 10 stone");
        command.accept("tp @a 0.5 151 0.5 0 0");
        command.accept("clear @a");
        command.accept("item replace entity @a hotbar.0 with minecraft:stick");
        command.accept("item replace entity @a inventory.1 with minecraft:diamond_spear");
        command.accept("summon minecraft:husk 0.5 151 3.5 {NoAI:1b,PersistenceRequired:1b,Silent:1b}");
        test.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(0));
        test.waitTicks(25);
        int id = test.computeOnClient(mc -> mc.level.getEntitiesOfClass(Husk.class, mc.player.getBoundingBox().inflate(5)).getFirst().getId());
        var stabs = new AtomicInteger();
        var hits = new AtomicInteger();
        var outgoing = new ConsumerListener<PacketEvent.SendPost>(PacketEvent.SendPost.class, event -> {
            if (event.getPacket() instanceof ServerboundPlayerActionPacket packet
                    && packet.getAction() == ServerboundPlayerActionPacket.Action.STAB) stabs.incrementAndGet();
        });
        var incoming = new ConsumerListener<PacketEvent.Receive>(PacketEvent.Receive.class, event -> {
            if (event.getPacket() instanceof ClientboundDamageEventPacket damage && damage.entityId() == id
                    && damage.sourceType().is(DamageTypes.SPEAR)) hits.incrementAndGet();
        });
        try {
            test.runOnClient(mc -> {
                ThunderHack.EVENT_BUS.subscribe(outgoing);
                ThunderHack.EVENT_BUS.subscribe(incoming);
                spearAura.mode.setValue(MaceAura.Mode.Normal);
                var friend = new RemotePlayer(mc.level, new GameProfile(UUID.randomUUID(), "SpearFriend"));
                friend.setId(-21003);
                friend.setPos(0.5, 151, 4.5);
                Managers.FRIEND.addFriend("SpearFriend");
                mc.level.addEntity(friend);
                spearAura.groundStab.setValue(true);
                spearAura.mobs.setValue(true);
                spearAura.enable();
            });
            test.waitTicks(8);
            test.runOnClient(mc -> {
                check(stabs.get() == 0, "piercing through a friend behind the target");
                mc.level.removeEntity(-21003, Entity.RemovalReason.DISCARDED);
            });
            test.waitTicks(15);
            test.runOnClient(mc -> {
                check(stabs.get() == 1 && hits.get() == 1, "ground spear stabs=" + stabs.get() + " hits=" + hits.get());
                check(mc.player.getMainHandItem().is(Items.STICK) && mc.player.getInventory().getItem(10).is(Items.DIAMOND_SPEAR), "ground spear restore");
            });
        } finally {
            test.runOnClient(mc -> {
                spearAura.disable();
                if (mc.level.getEntity(-21003) != null) mc.level.removeEntity(-21003, Entity.RemovalReason.DISCARDED);
                Managers.FRIEND.removeFriend("SpearFriend");
                spearAura.groundStab.setValue(false);
                ThunderHack.EVENT_BUS.unsubscribe(outgoing);
                ThunderHack.EVENT_BUS.unsubscribe(incoming);
            });
        }
        flight(test, command);
        crystals(test, command);
    }

    private static void flight(ClientGameTestContext test, Consumer<String> command) {
        command.accept("clear @a");
        command.accept("fill -6 128 -28 18 128 3 stone");
        command.accept("tp @a 0.5 129 0.5 179 0");
        command.accept("item replace entity @a armor.chest with minecraft:elytra");
        command.accept("item replace entity @a hotbar.0 with minecraft:stick");
        command.accept("item replace entity @a hotbar.7 with minecraft:firework_rocket[minecraft:fireworks={flight_duration:1,explosions:[]}] 4");
        command.accept("summon minecraft:husk 10.5 129 -19.5 {NoAI:1b,PersistenceRequired:1b,Silent:1b}");
        test.waitTicks(20);
        try {
            test.runOnClient(mc -> {
                elytraTarget.fov.setValue(40);
                elytraTarget.targetMobs.setValue(true);
                elytraTarget.alwaysGlide.setValue(true);
                elytraTarget.look.setValue(false);
                elytraTarget.enable();
            });
            command.accept("tp @a 0.5 140 0.5 179 0");
            test.waitTicks(5);
            test.runOnClient(mc -> check(mc.player.isFallFlying() && elytraTarget.hasTarget(),
                    "ElytraTarget failed at yaw wrap, pos=" + mc.player.position() + " target=" + elytraTarget.getDisplayInfo()));
            test.waitTicks(14);
            test.runOnClient(mc -> {
                int rockets = mc.player.getInventory().countItem(Items.FIREWORK_ROCKET);
                check(mc.player.getX() > 1.5 && mc.player.getZ() < -3 && rockets == 3 && mc.player.getMainHandItem().is(Items.STICK)
                        && Math.abs(mc.player.getYRot() - 179) < 1, "ElytraTarget steer/restore pos=" + mc.player.position()
                        + " yaw=" + mc.player.getYRot() + " rockets=" + rockets + " target=" + elytraTarget.getDisplayInfo());
            });
        } finally {
            test.runOnClient(mc -> elytraTarget.disable());
        }
    }

    private static void crystals(ClientGameTestContext test, Consumer<String> command) {
        command.accept("clear @a");
        command.accept("fill -10 100 -10 10 100 10 bedrock");
        command.accept("fill -9 100 -9 9 100 9 stone");
        command.accept("setblock 3 100 0 obsidian");
        command.accept("effect give @a minecraft:resistance 60 4 true");
        command.accept("effect give @a minecraft:instant_health 1 4 true");
        command.accept("tp @a 0.5 101 0.5 -90 25");
        command.accept("item replace entity @a weapon.offhand with minecraft:end_crystal 1");
        test.waitTicks(25);
        var blasts = new AtomicInteger();
        var incoming = new ConsumerListener<PacketEvent.Receive>(PacketEvent.Receive.class, event -> {
            if (event.getPacket() instanceof ClientboundExplodePacket) blasts.incrementAndGet();
        });
        String friend = "CrystalFriend";
        int[] ids = test.computeOnClient(mc -> {
            var enemy = new RemotePlayer(mc.level, new GameProfile(UUID.randomUUID(), "CrystalEnemy"));
            var ally = new RemotePlayer(mc.level, new GameProfile(UUID.randomUUID(), friend));
            enemy.setId(-21001);
            ally.setId(-21002);
            enemy.setPos(5.5, 101, 0.5);
            ally.setPos(3.5, 101, 3.5);
            mc.level.addEntity(enemy);
            mc.level.addEntity(ally);
            Managers.FRIEND.addFriend(friend);
            ThunderHack.EVENT_BUS.subscribe(incoming);
            check(AutoCrystal.matches6b6t("PLAY.6b6t.org:25565") && AutoCrystal.matches6b6t("6b6t.org")
                    && !AutoCrystal.matches6b6t("not6b6t.org") && !AutoCrystal.matches6b6t("6b6t.org.example"), "HvH host selection");
            autoCrystal.hvh.setValue(AutoCrystal.HvH.On);
            autoCrystal.enable();
            return new int[]{enemy.getId(), ally.getId()};
        });
        try {
            test.waitTicks(25);
            test.runOnClient(mc -> {
                check(AutoCrystal.target != null && AutoCrystal.target.getId() == ids[0], "AutoCrystal target selection");
                check(blasts.get() == 0 && mc.player.getOffhandItem().getCount() == 1
                        && autoCrystal.getPlaceData(new BlockPos(3, 100, 0), AutoCrystal.target, mc.player.position()) == null, "AutoCrystal friend protection");
                mc.level.removeEntity(ids[1], Entity.RemovalReason.DISCARDED);
            });
            test.waitTicks(45);
            test.runOnClient(mc -> check(blasts.get() == 1 && mc.player.getOffhandItem().isEmpty(),
                    "AutoCrystal missing placement/explosion, state=" + autoCrystal.getPauseState() + " data=" + autoCrystal.getCurrentData()
                    + " pos=" + mc.player.position() + " stack=" + mc.player.getOffhandItem() + " explosions=" + blasts.get()));
        } finally {
            test.runOnClient(mc -> {
                autoCrystal.disable();
                autoCrystal.hvh.setValue(AutoCrystal.HvH.Auto);
                ThunderHack.EVENT_BUS.unsubscribe(incoming);
                Managers.FRIEND.removeFriend(friend);
                for (int id : ids) if (mc.level.getEntity(id) != null) mc.level.removeEntity(id, Entity.RemovalReason.DISCARDED);
            });
        }
    }
}
