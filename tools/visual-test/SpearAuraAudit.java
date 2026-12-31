package smoke;

import meteordevelopment.orbit.listeners.ConsumerListener;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.protocol.game.ClientboundDamageEventPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.monster.zombie.Husk;
import net.minecraft.world.item.Items;
import thunder.hack.ThunderHack;
import thunder.hack.core.manager.client.ModuleManager;
import thunder.hack.events.impl.PacketEvent;
import thunder.hack.features.modules.combat.MaceAura;

import java.util.Locale;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Consumer;

final class SpearAuraAudit {
    private static void check(boolean value, String message) {
        if (!value) throw new AssertionError("SpearAura: " + message);
    }

    static void run(ClientGameTestContext test, Consumer<String> command) {
        command.accept("fill -3 305 -3 3 305 8 stone");
        command.accept("tp @a 0.5 306 0.5 0 65");
        command.accept("gamemode survival @a");
        command.accept("effect give @a minecraft:instant_health 1 4 true");
        command.accept("clear @a");
        command.accept("item replace entity @a hotbar.0 with minecraft:stick");
        command.accept("item replace entity @a hotbar.6 with minecraft:diamond_spear");
        command.accept("summon minecraft:husk -1.8 306 0.5 {NoAI:1b,PersistenceRequired:1b,Silent:1b}");
        command.accept("summon minecraft:husk 3.0 306 0.5 {NoAI:1b,PersistenceRequired:1b,Silent:1b}");
        test.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(0));
        test.waitTicks(20);
        int[] ids = test.computeOnClient(mc -> {
            var husks = mc.level.getEntitiesOfClass(Husk.class, mc.player.getBoundingBox().inflate(6));
            check(husks.size() == 2, "fixture expects two husks");
            int far = husks.stream().max(java.util.Comparator.comparingDouble(Entity::getX)).orElseThrow().getId();
            int near = husks.stream().min(java.util.Comparator.comparingDouble(Entity::getX)).orElseThrow().getId();
            return new int[]{far, near};
        });
        int farId = ids[0], nearId = ids[1];
        var stabs = new AtomicInteger();
        var farDamage = new AtomicInteger();
        var nearDamage = new AtomicInteger();
        var attacks = new ConsumerListener<PacketEvent.SendPost>(PacketEvent.SendPost.class, event -> {
            if (event.getPacket() instanceof ServerboundPlayerActionPacket action
                    && action.getAction() == ServerboundPlayerActionPacket.Action.STAB)
                stabs.incrementAndGet();
        });
        var incoming = new ConsumerListener<PacketEvent.Receive>(PacketEvent.Receive.class, event -> {
            if (event.getPacket() instanceof ClientboundDamageEventPacket hurt) {
                if (hurt.entityId() == farId) farDamage.incrementAndGet();
                else if (hurt.entityId() == nearId) nearDamage.incrementAndGet();
            }
        });
        test.runOnClient(mc -> {
            if (ModuleManager.spearAura.isEnabled()) ModuleManager.spearAura.disable();
            var husks = mc.level.getEntitiesOfClass(Husk.class, mc.player.getBoundingBox().inflate(6));
            var far = husks.stream().max(java.util.Comparator.comparingDouble(Entity::getX)).orElseThrow();
            ModuleManager.spearAura.mode.setValue(MaceAura.Mode.Normal);
            ModuleManager.spearAura.mobs.setValue(true);
            ModuleManager.spearAura.lockTarget.setValue(true);
            ModuleManager.spearAura.autoSwitch.setValue(true);
            ModuleManager.spearAura.switchBack.setValue(true);
            try {
                var method = MaceAura.class.getDeclaredMethod("lock", net.minecraft.world.entity.LivingEntity.class);
                method.setAccessible(true);
                method.invoke(ModuleManager.spearAura, far);
            } catch (ReflectiveOperationException e) {
                throw new AssertionError(e);
            }
            ThunderHack.EVENT_BUS.subscribe(attacks);
            ThunderHack.EVENT_BUS.subscribe(incoming);
            ModuleManager.spearAura.enable();
        });
        try {
            command.accept("tp @a 0.5 312 0.5 180 0");
            test.waitTicks(45);
            test.runOnClient(mc -> {
                check(stabs.get() == 1, "locked target should be stabbed once, got " + stabs.get());
                check(farDamage.get() >= 1, "spear damage was not observed (far=" + farDamage.get()
                        + ", near=" + nearDamage.get() + ", player=" + mc.player.position()
                        + ", farHealth=" + ((Husk) mc.level.getEntity(farId)).getHealth() + ")");
                check(nearDamage.get() == 0, "closer target must not replace locked target, got " + nearDamage.get());
                check(mc.player.onGround() && mc.player.getInventory().getSelectedSlot() == 0,
                        "spear test did not restore the slot or land");
            });
        } finally {
            test.runOnClient(mc -> {
                ThunderHack.EVENT_BUS.unsubscribe(incoming);
                ThunderHack.EVENT_BUS.unsubscribe(attacks);
                if (ModuleManager.spearAura.isEnabled()) ModuleManager.spearAura.disable();
            });
        }
        elytra(test, command);
    }

    private static void elytra(ClientGameTestContext test, Consumer<String> command) {
        command.accept("fill -20 244 -20 20 244 20 stone");
        command.accept("tp @a 0.5 245 0.5 0 0");
        command.accept("effect give @a minecraft:instant_health 1 4 true");
        command.accept("clear @a");
        command.accept("item replace entity @a armor.chest with minecraft:diamond_chestplate");
        command.accept("item replace entity @a inventory.0 with minecraft:elytra");
        command.accept("item replace entity @a hotbar.0 with minecraft:stick");
        command.accept("item replace entity @a hotbar.6 with minecraft:diamond_spear");
        command.accept("item replace entity @a hotbar.7 with minecraft:firework_rocket[minecraft:fireworks={flight_duration:1,explosions:[]}] 3");
        command.accept("summon minecraft:husk 0.5 245 5.5 {NoAI:1b,PersistenceRequired:1b,Silent:1b}");
        test.runOnClient(mc -> mc.player.getInventory().setSelectedSlot(0));
        test.waitTicks(25);
        int targetId = test.computeOnClient(mc -> {
            var p = mc.player;
            var inv = p.getInventory();
            var rocket = inv.getItem(7);
            var fireworks = rocket.get(DataComponents.FIREWORKS);
            check(p.onGround() && !p.isCreative() && p.getMainHandItem().is(Items.STICK)
                    && p.getItemBySlot(EquipmentSlot.CHEST).is(Items.DIAMOND_CHESTPLATE)
                    && inv.getItem(9).is(Items.ELYTRA) && inv.getItem(6).is(Items.DIAMOND_SPEAR)
                    && rocket.is(Items.FIREWORK_ROCKET) && rocket.getCount() == 3 && fireworks != null
                    && fireworks.flightDuration() == 1 && fireworks.explosions().isEmpty(), "spear flight loadout");
            var nearby = mc.level.getEntitiesOfClass(Husk.class, p.getBoundingBox().inflate(8));
            check(nearby.size() == 1, "expected one spear flight target");
            return nearby.getFirst().getId();
        });
        var hits = new AtomicInteger();
        var stabs = new AtomicInteger();
        var incoming = new ConsumerListener<PacketEvent.Receive>(PacketEvent.Receive.class, event -> {
            if (event.getPacket() instanceof ClientboundDamageEventPacket damage && damage.entityId() == targetId
                    && damage.sourceType().is(DamageTypes.SPEAR)) hits.incrementAndGet();
        });
        var outgoing = new ConsumerListener<PacketEvent.SendPost>(PacketEvent.SendPost.class, event -> {
            if (event.getPacket() instanceof ServerboundPlayerActionPacket action
                    && action.getAction() == ServerboundPlayerActionPacket.Action.STAB) stabs.incrementAndGet();
        });
        try {
            test.runOnClient(mc -> {
                ThunderHack.EVENT_BUS.subscribe(incoming);
                ThunderHack.EVENT_BUS.subscribe(outgoing);
                ModuleManager.spearAura.mobs.setValue(true);
                ModuleManager.spearAura.mode.setValue(MaceAura.Mode.Elytra);
                ModuleManager.spearAura.repeat.setValue(false);
                if (!ModuleManager.spearAura.isEnabled()) ModuleManager.spearAura.enable();
            });
            var trace = new StringBuilder();
            double maxY = 245;
            for (int tick = 5; tick <= 110; tick += 5) {
                test.waitTicks(5);
                int elapsed = tick;
                double y = test.computeOnClient(mc -> {
                    var p = mc.player;
                    trace.append(String.format(Locale.ROOT, "%n%d %s xyz=%.2f,%.2f,%.2f vy=%.2f fall=%.2f gliding=%s chest=%s rockets=%d slot=%d",
                            elapsed, ModuleManager.spearAura.getDisplayInfo(), p.getX(), p.getY(), p.getZ(),
                            p.getDeltaMovement().y, p.fallDistance, p.isFallFlying(),
                            p.getItemBySlot(EquipmentSlot.CHEST).getItem(), p.getInventory().countItem(Items.FIREWORK_ROCKET),
                            p.getInventory().getSelectedSlot()));
                    return p.getY();
                });
                maxY = Math.max(maxY, y);
            }
            double climb = maxY - 245;
            test.runOnClient(mc -> {
                var p = mc.player;
                var inv = p.getInventory();
                int rockets = inv.getItem(7).getCount();
                boolean restored = p.getItemBySlot(EquipmentSlot.CHEST).is(Items.DIAMOND_CHESTPLATE)
                        && inv.getItem(9).is(Items.ELYTRA) && inv.getItem(6).is(Items.DIAMOND_SPEAR)
                        && inv.getSelectedSlot() == 0 && p.getMainHandItem().is(Items.STICK)
                        && p.inventoryMenu.getCarried().isEmpty();
                check(climb > 2 && hits.get() == 1 && stabs.get() == 1 && inv.getItem(7).is(Items.FIREWORK_ROCKET)
                                && rockets == 2 && p.isAlive() && p.onGround() && restored,
                        "spear flight, restored=" + restored + ", climb=" + climb + ", hits=" + hits.get()
                                + ", stabs=" + stabs.get()
                                + ", rockets left=" + rockets + ", health=" + p.getHealth() + ", pos=" + p.position()
                                + ", state=" + ModuleManager.spearAura.getDisplayInfo() + trace);
            });
        } finally {
            test.runOnClient(mc -> {
                ThunderHack.EVENT_BUS.unsubscribe(incoming);
                ThunderHack.EVENT_BUS.unsubscribe(outgoing);
                if (ModuleManager.spearAura.isEnabled()) ModuleManager.spearAura.disable();
            });
        }
    }
}
