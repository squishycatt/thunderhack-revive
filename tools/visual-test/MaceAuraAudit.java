package smoke;

import com.mojang.authlib.GameProfile;
import meteordevelopment.orbit.listeners.ConsumerListener;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.player.RemotePlayer;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.protocol.game.ClientboundDamageEventPacket;
import net.minecraft.network.protocol.game.ServerboundAttackPacket;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.item.Items;
import thunder.hack.ThunderHack;
import thunder.hack.core.Managers;
import thunder.hack.events.impl.PacketEvent;
import thunder.hack.features.modules.combat.MaceAura;

import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

import static thunder.hack.core.manager.client.ModuleManager.maceAura;
import static thunder.hack.core.manager.client.ModuleManager.spearAura;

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
                maceAura.mode.setValue(MaceAura.Mode.Normal);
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
            lockTargetTest(test, command);
            elytraSmash(test, command);
            wornElytraSmash(test, command);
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

    private static void elytraSmash(ClientGameTestContext test, Consumer<String> command) {
        command.accept("fill -20 204 -20 20 204 20 stone");
        command.accept("tp @a 0.5 205 0.5 0 0");
        command.accept("effect give @a minecraft:instant_health 1 4 true");
        command.accept("clear @a");
        command.accept("item replace entity @a armor.chest with minecraft:diamond_chestplate");
        command.accept("item replace entity @a inventory.0 with minecraft:elytra");
        command.accept("item replace entity @a hotbar.0 with minecraft:stick");
        command.accept("item replace entity @a hotbar.6 with minecraft:mace");
        command.accept("item replace entity @a hotbar.7 with minecraft:firework_rocket[minecraft:fireworks={flight_duration:1,explosions:[]}] 3");
        command.accept("item replace entity @a hotbar.5 with minecraft:diamond_spear");
        command.accept("summon minecraft:husk 0.5 205 5.5 {NoAI:1b,PersistenceRequired:1b,Silent:1b}");
        test.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(0));
        test.waitTicks(25);
        int targetId = test.computeOnClient(mc -> {
            var player = mc.player;
            var inv = player.getInventory();
            var rocket = inv.getItem(7);
            var fireworks = rocket.get(DataComponents.FIREWORKS);
            check(player.onGround() && !player.isCreative() && player.getMainHandItem().is(Items.STICK)
                    && player.getItemBySlot(EquipmentSlot.CHEST).is(Items.DIAMOND_CHESTPLATE)
                    && inv.getItem(9).is(Items.ELYTRA) && inv.getItem(6).is(Items.MACE), "flight loadout");
            check(rocket.is(Items.FIREWORK_ROCKET) && rocket.getCount() == 3 && fireworks != null
                    && fireworks.flightDuration() == 1 && fireworks.explosions().isEmpty(), "plain rockets");
            var nearby = mc.level.getEntitiesOfClass(Husk.class, player.getBoundingBox().inflate(8));
            check(nearby.size() == 1, "expected one flight target");
            return nearby.getFirst().getId();
        });
        checkFlight(test, targetId, 205, false);
    }

    private static void lockTargetTest(ClientGameTestContext test, Consumer<String> command) {
        test.runOnClient(mc -> {
            if (maceAura.isEnabled()) maceAura.disable();
        });
        command.accept("fill -3 275 -3 3 275 8 stone");
        command.accept("tp @a 0.5 276 0.5 0 65");
        command.accept("effect give @a minecraft:instant_health 1 4 true");
        command.accept("clear @a");
        command.accept("item replace entity @a hotbar.0 with minecraft:stick");
        command.accept("item replace entity @a hotbar.6 with minecraft:mace");
        command.accept("summon minecraft:husk 0.5 276 1.8 {NoAI:1b,PersistenceRequired:1b,Silent:1b}");
        command.accept("summon minecraft:husk 2.5 276 0.5 {NoAI:1b,PersistenceRequired:1b,Silent:1b}");
        test.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(0));
        test.waitTicks(20);
        int farId = test.computeOnClient(mc -> {
            var husks = mc.level.getEntitiesOfClass(Husk.class, mc.player.getBoundingBox().inflate(5));
            check(husks.size() == 2, "lock fixture expects two husks");
            var far = husks.stream().max(java.util.Comparator.comparingDouble(Entity::getX)).orElseThrow();
            return far.getId();
        });
        var farAttacks = new AtomicInteger();
        var nearAttacks = new AtomicInteger();
        var listener = new ConsumerListener<PacketEvent.SendPost>(PacketEvent.SendPost.class, event -> {
            if (event.getPacket() instanceof ServerboundAttackPacket attack) {
                if (attack.entityId() == farId) farAttacks.incrementAndGet();
                else nearAttacks.incrementAndGet();
            }
        });
        test.runOnClient(mc -> {
            var husks = mc.level.getEntitiesOfClass(Husk.class, mc.player.getBoundingBox().inflate(5));
            var far = husks.stream().max(java.util.Comparator.comparingDouble(Entity::getX)).orElseThrow();
            maceAura.mode.setValue(MaceAura.Mode.Normal);
            maceAura.mobs.setValue(true);
            maceAura.lockTarget.setValue(true);
            maceAura.autoSwitch.setValue(true);
            maceAura.switchBack.setValue(true);
            try {
                var method = MaceAura.class.getDeclaredMethod("lock", net.minecraft.world.entity.LivingEntity.class);
                method.setAccessible(true);
                method.invoke(maceAura, far);
            } catch (ReflectiveOperationException e) {
                throw new AssertionError(e);
            }
            maceAura.enable();
            ThunderHack.EVENT_BUS.subscribe(listener);
        });
        try {
            command.accept("tp @a 0.5 282 0.5 180 0");
            test.waitTicks(45);
            test.runOnClient(mc -> {
                check(farAttacks.get() == 1, "locked target should be attacked once, got " + farAttacks.get());
                check(nearAttacks.get() == 0, "closer target must not replace the locked target, got " + nearAttacks.get());
                check(mc.player.getInventory().getSelectedSlot() == 0, "lock test slot not restored");
            });
        } finally {
            test.runOnClient(mc -> {
                ThunderHack.EVENT_BUS.unsubscribe(listener);
                if (maceAura.isEnabled()) maceAura.disable();
            });
        }
    }

    private static void wornElytraSmash(ClientGameTestContext test, Consumer<String> command) {
        test.runOnClient(mc -> maceAura.disable());
        command.accept("fill -20 235 -20 20 235 20 stone");
        command.accept("tp @a 0.5 236 0.5 0 0");
        command.accept("effect give @a minecraft:instant_health 1 4 true");
        command.accept("clear @a");
        command.accept("item replace entity @a armor.chest with minecraft:elytra");
        command.accept("item replace entity @a inventory.0 with minecraft:mace");
        command.accept("item replace entity @a hotbar.0 with minecraft:stick");
        String rockets = "item replace entity @a weapon.offhand with minecraft:firework_rocket[minecraft:fireworks={flight_duration:1,explosions:";
        command.accept(rockets + "[{shape:small_ball}]}] 3");
        command.accept("summon minecraft:husk 8.5 236 0.5 {NoAI:1b,PersistenceRequired:1b,Silent:1b}");
        test.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(0));
        test.waitTicks(25);
        int targetId = test.computeOnClient(mc -> {
            var p = mc.player;
            check(p.onGround() && p.getItemBySlot(EquipmentSlot.CHEST).is(Items.ELYTRA)
                    && p.getInventory().getItem(9).is(Items.MACE) && p.getMainHandItem().is(Items.STICK),
                    "pre-equipped elytra loadout");
            var nearby = mc.level.getEntitiesOfClass(Husk.class, p.getBoundingBox().inflate(10));
            check(nearby.size() == 1, "expected one lateral flight target");
            return nearby.getFirst().getId();
        });
        checkLaunchBlocked(test, true);
        command.accept("fill -3 239 -3 3 239 3 stone");
        command.accept(rockets + "[]}] 3");
        test.waitTicks(5);
        checkLaunchBlocked(test, false);
        command.accept("fill -3 239 -3 3 239 3 air");
        test.waitTicks(5);
        checkFlight(test, targetId, 236, true);
    }

    private static void checkLaunchBlocked(ClientGameTestContext test, boolean explosive) {
        String reason = explosive ? "explosive rockets" : "low ceiling";
        test.runOnClient(mc -> {
            var fireworks = mc.player.getOffhandItem().get(DataComponents.FIREWORKS);
            check(fireworks != null && fireworks.flightDuration() == 1
                    && fireworks.explosions().isEmpty() != explosive, "rocket fixture for " + reason);
            maceAura.enable();
        });
        for (int i = 0; i < 25; i++) {
            test.waitTick();
            test.runOnClient(mc -> {
                var p = mc.player;
                check(p.onGround() && !p.isFallFlying() && p.getOffhandItem().getCount() == 3,
                        "unexpected launch with " + reason + ", " + maceAura.getDisplayInfo() + " at " + p.position());
            });
        }
        test.runOnClient(mc -> maceAura.disable());
    }

    private static void checkFlight(ClientGameTestContext test, int targetId, int ground, boolean worn) {
        var smashes = new AtomicInteger();
        var incoming = new ConsumerListener<PacketEvent.Receive>(PacketEvent.Receive.class, event -> {
            if (event.getPacket() instanceof ClientboundDamageEventPacket damage && damage.entityId() == targetId
                    && damage.sourceType().is(DamageTypes.MACE_SMASH)) smashes.incrementAndGet();
        });
        try {
            test.runOnClient(mc -> {
                ThunderHack.EVENT_BUS.subscribe(incoming);
                maceAura.mobs.setValue(true);
                maceAura.mode.setValue(MaceAura.Mode.Elytra);
                if (!maceAura.isEnabled()) maceAura.enable();
                if (!worn) {
                    spearAura.mode.setValue(MaceAura.Mode.Elytra);
                    spearAura.mobs.setValue(true);
                    spearAura.enable();
                }
            });
            var trace = new StringBuilder();
            double maxY = ground;
            for (int tick = 5; tick <= 110; tick += 5) {
                test.waitTicks(5);
                int elapsed = tick;
                double y = test.computeOnClient(mc -> {
                    var p = mc.player;
                    check(!spearAura.flying() || !maceAura.flying(), "two simultaneous flight controllers");
                    trace.append(String.format(Locale.ROOT, "%n%d %s xyz=%.2f,%.2f,%.2f vy=%.2f fall=%.2f gliding=%s chest=%s rockets=%d slot=%d",
                            elapsed, maceAura.getDisplayInfo(), p.getX(), p.getY(), p.getZ(), p.getDeltaMovement().y,
                            p.fallDistance, p.isFallFlying(), p.getItemBySlot(EquipmentSlot.CHEST).getItem(),
                            worn ? p.getOffhandItem().getCount() : p.getInventory().countItem(Items.FIREWORK_ROCKET),
                            p.getInventory().getSelectedSlot()));
                    return p.getY();
                });
                maxY = Math.max(maxY, y);
            }
            double climb = maxY - ground;
            test.runOnClient(mc -> {
                var p = mc.player;
                var inv = p.getInventory();
                var rocketsSlot = worn ? p.getOffhandItem() : inv.getItem(7);
                int rockets = rocketsSlot.getCount();
                boolean restored = p.getItemBySlot(EquipmentSlot.CHEST).is(worn ? Items.ELYTRA : Items.DIAMOND_CHESTPLATE)
                        && inv.getItem(9).is(worn ? Items.MACE : Items.ELYTRA) && inv.getSelectedSlot() == 0
                        && p.getMainHandItem().is(Items.STICK) && p.inventoryMenu.getCarried().isEmpty();
                check(climb > 2 && smashes.get() == 1 && rocketsSlot.is(Items.FIREWORK_ROCKET)
                                && rockets == 2 && p.isAlive() && p.onGround() && restored,
                        "flight, worn=" + worn + ", restored=" + restored + ", climb=" + climb + ", smashes=" + smashes.get() + ", rockets left=" + rockets
                                + ", health=" + p.getHealth() + ", pos=" + p.position() + ", state=" + maceAura.getDisplayInfo() + trace);
            });
        } finally {
            test.runOnClient(mc -> {
                if (spearAura.isEnabled()) spearAura.disable();
                ThunderHack.EVENT_BUS.unsubscribe(incoming);
            });
        }
    }
}
