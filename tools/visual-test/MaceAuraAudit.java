package smoke;

import com.mojang.authlib.GameProfile;
import meteordevelopment.orbit.listeners.ConsumerListener;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.network.protocol.game.ClientboundDamageEventPacket;
import net.minecraft.network.protocol.game.ServerboundAttackPacket;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.item.Items;
import thunder.hack.ThunderHack;
import thunder.hack.core.Managers;
import thunder.hack.events.impl.PacketEvent;

import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

import static thunder.hack.core.manager.client.ModuleManager.maceAura;

final class MaceAuraAudit {
    private static void check(boolean value, String message) {
        if (!value) throw new AssertionError("MaceAura: " + message);
    }

    static void run(ClientGameTestContext test, Consumer<String> command) {
        command.accept("difficulty normal");
        command.accept("fill -3 175 -3 3 175 4 stone");
        command.accept("tp @a 0.5 176 0.5 0 65");
        command.accept("gamemode survival @a");
        command.accept("clear @a");
        command.accept("item replace entity @a hotbar.0 with minecraft:stick");
        command.accept("item replace entity @a hotbar.6 with minecraft:mace");
        command.accept("summon minecraft:husk 0.5 176 1.65 {NoAI:1b,PersistenceRequired:1b,Silent:1b}");
        test.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(0));
        test.waitTicks(40);
        var target = test.computeOnClient(mc -> {
            check(mc.player.getMainHandItem().is(Items.STICK) && mc.player.getInventory().getItem(6).is(Items.MACE),
                    "test hotbar");
            var nearby = mc.level.getEntitiesOfClass(Husk.class, mc.player.getBoundingBox().inflate(3));
            check(nearby.size() == 1, "expected one husk");
            return nearby.getFirst();
        });
        var attacks = new AtomicInteger();
        var smashes = new AtomicInteger();
        var outgoing = new ConsumerListener<PacketEvent.SendPost>(PacketEvent.SendPost.class, event -> {
            if (event.getPacket() instanceof ServerboundAttackPacket) attacks.incrementAndGet();
        });
        // A swing alone doesn't prove the integrated server saw the mace and sufficient fall distance.
        int targetId = target.getId();
        var incoming = new ConsumerListener<PacketEvent.Receive>(PacketEvent.Receive.class, event -> {
            if (event.getPacket() instanceof ClientboundDamageEventPacket damage && damage.entityId() == targetId
                    && damage.sourceType().is(DamageTypes.MACE_SMASH)) smashes.incrementAndGet();
        });
        test.runOnClient(mc -> {
            ThunderHack.EVENT_BUS.subscribe(outgoing);
            ThunderHack.EVENT_BUS.subscribe(incoming);
        });
        try {
            test.runOnClient(mc -> {
                maceAura.mobs.setValue(true);
                maceAura.autoSwitch.setValue(true);
                maceAura.switchBack.setValue(true);
                maceAura.enable();
            });
            test.waitTicks(20);
            test.runOnClient(mc -> {
                check(mc.player.onGround() && attacks.get() == 0, "grounded attack");
                maceAura.mobs.setValue(false);
            });
            String drop = "tp @a 0.5 182 0.5 180 0";
            command.accept(drop);
            test.waitTicks(40);
            test.runOnClient(mc -> {
                check(mc.player.onGround() && attacks.get() == 0, "mob filter");
                maceAura.mobs.setValue(true);
                maceAura.autoSwitch.setValue(false);
            });
            command.accept(drop);
            test.waitTicks(35);
            test.runOnClient(mc -> {
                check(mc.player.onGround() && attacks.get() == 0, "auto-switch disabled");
                maceAura.autoSwitch.setValue(true);
                maceAura.rotate.setValue(false);
            });
            command.accept(drop);
            test.waitTicks(35);
            test.runOnClient(mc -> {
                check(mc.player.onGround() && attacks.get() == 0, "manual aim facing away");
                maceAura.rotate.setValue(true);
            });
            command.accept(drop);
            test.waitTicks(45);
            test.runOnClient(mc -> {
                check(mc.player.onGround(), "failed to land");
                check(attacks.get() == 1, "expected one attack, got " + attacks.get());
                check(smashes.get() == 1, "expected one server-confirmed smash, got " + smashes.get()
                        + ", target health " + target.getHealth());
                check(mc.player.getInventory().getSelectedSlot() == 0 && mc.player.getMainHandItem().is(Items.STICK),
                        "original slot not restored");
            });
            playerFilter(test, command, drop);
        } finally {
            test.runOnClient(mc -> {
                if (maceAura.isEnabled()) maceAura.disable();
                ThunderHack.EVENT_BUS.unsubscribe(incoming);
                ThunderHack.EVENT_BUS.unsubscribe(outgoing);
            });
        }
    }

    private static void playerFilter(ClientGameTestContext test, Consumer<String> command, String drop) {
        command.accept("effect give @a minecraft:instant_health 1 4 true");
        String name = "MaceAudit";
        int id = test.computeOnClient(mc -> {
            check(!Managers.FRIEND.isFriend(name), "fixture name is already in friends");
            maceAura.mobs.setValue(false);
            maceAura.players.setValue(true);
            var player = new RemotePlayer(mc.level, new GameProfile(UUID.randomUUID(), name));
            int localId = -1;
            while (mc.level.getEntity(localId) != null) localId--;
            player.setId(localId);
            player.setPos(1.65, 176, 0.5);
            mc.level.addEntity(player);
            Managers.FRIEND.addFriend(name);
            return localId;
        });
        // This player only exists on the client. Count the target decision without sending a fictitious ID.
        var attempts = new AtomicInteger();
        var listener = new ConsumerListener<PacketEvent.Send>(PacketEvent.Send.class, event -> {
            if (event.getPacket() instanceof ServerboundAttackPacket attack && attack.entityId() == id) {
                attempts.incrementAndGet();
                event.cancel();
            }
        });
        try {
            test.runOnClient(mc -> ThunderHack.EVENT_BUS.subscribe(listener));
            command.accept(drop);
            test.waitTicks(40);
            test.runOnClient(mc -> {
                check(mc.player.onGround() && attempts.get() == 0, "attacked a friend");
                Managers.FRIEND.removeFriend(name);
            });
            command.accept(drop);
            test.waitTicks(40);
            test.runOnClient(mc -> {
                check(mc.player.onGround() && attempts.get() == 1, "expected one attack after unfriending, got " + attempts.get());
                check(mc.player.getInventory().getSelectedSlot() == 0, "player target slot not restored");
            });
        } finally {
            test.runOnClient(mc -> {
                ThunderHack.EVENT_BUS.unsubscribe(listener);
                Managers.FRIEND.removeFriend(name);
                mc.level.removeEntity(id, Entity.RemovalReason.DISCARDED);
            });
        }
    }
}
