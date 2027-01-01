/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 * Adapted for ThunderHack Revive, upstream d55aa7ab3a5f44d4d2d150abc4af78d5ae8ffda7, GPL-3.0.
 */
package thunder.hack.features.modules.combat;

import meteordevelopment.orbit.EventHandler;
import meteordevelopment.orbit.EventPriority;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ClientboundEntityEventPacket;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityEvent;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.BedBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.attribute.EnvironmentAttributes;
import net.minecraft.world.phys.Vec3;
import thunder.hack.core.Managers;
import thunder.hack.core.manager.client.ModuleManager;
import thunder.hack.events.impl.EventTick;
import thunder.hack.events.impl.PacketEvent;
import thunder.hack.features.modules.Module;
import thunder.hack.setting.Setting;
import thunder.hack.utility.player.MeteorTotemDamage;

public final class AutoTotem extends Module {
    public final Setting<Mode> mode = new Setting<>("Mode", Mode.Smart);
    public final Setting<Integer> delay = new Setting<>("Delay", 0, 0, 200);
    public final Setting<Integer> health = new Setting<>("Health", 10, 0, 36, v -> mode.is(Mode.Smart));
    public final Setting<Boolean> elytra = new Setting<>("Elytra", true, v -> mode.is(Mode.Smart));
    public final Setting<Boolean> fall = new Setting<>("Fall", true, v -> mode.is(Mode.Smart));
    public final Setting<Boolean> explosion = new Setting<>("Explosion", true, v -> mode.is(Mode.Smart));

    public boolean locked;
    private int totems, ticks;
    private LocalPlayer owner;
    private ClientLevel world;

    public AutoTotem() {
        super("AutoTotem", Category.COMBAT);
    }

    @Override public void onEnable() { reset(); }
    @Override public void onDisable() { reset(); }
    @Override public void onLogin() { reset(); }
    @Override public void onLogout() { reset(); }

    private void reset() {
        locked = false;
        totems = ticks = 0;
        owner = mc.player;
        world = mc.level;
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    private void onTick(EventTick event) {
        if (fullNullCheck()) { reset(); return; }
        if (owner != mc.player || world != mc.level) reset();
        if (!mc.player.isAlive()) { reset(); return; }

        int slot = -1;
        totems = 0;
        for (int i = 0; i < 36; i++) {
            var stack = mc.player.getInventory().getItem(i);
            if (stack.is(Items.TOTEM_OF_UNDYING)) {
                if (slot < 0) slot = i;
                totems += stack.getCount();
            }
        }
        if (mc.player.getOffhandItem().is(Items.TOTEM_OF_UNDYING))
            totems += mc.player.getOffhandItem().getCount();

        if (totems <= 0) locked = false;
        else if (ticks >= delay.getValue()) {
            boolean low = mode.is(Mode.Smart) && mc.player.getHealth() + mc.player.getAbsorptionAmount()
                    - possibleHealthReductions(explosion.getValue(), fall.getValue()) <= health.getValue();
            boolean ely = elytra.getValue() && mc.player.getItemBySlot(EquipmentSlot.CHEST).is(Items.ELYTRA)
                    && mc.player.isFallFlying();
            locked = mode.is(Mode.Strict) || (mode.is(Mode.Smart) && (low || ely));

            // Meteor InvUtils.move().from(slot).toOffhand(), with player-menu/cursor guards.
            if (locked && !mc.player.getOffhandItem().is(Items.TOTEM_OF_UNDYING) && slot >= 0
                    && mc.gameMode != null && mc.player.containerMenu == mc.player.inventoryMenu
                    && mc.player.inventoryMenu.getCarried().isEmpty()) {
                int menuSlot = slot < 9 ? slot + 36 : slot;
                clickSlot(menuSlot);
                clickSlot(45);
                if (!mc.player.inventoryMenu.getCarried().isEmpty()) clickSlot(menuSlot);
            }
            ticks = 0;
            return;
        }
        if (ticks < Integer.MAX_VALUE) ticks++;
    }

    @EventHandler(priority = EventPriority.HIGH)
    private void onReceivePacket(PacketEvent.Receive event) {
        if (fullNullCheck()) return;
        if (!(event.getPacket() instanceof ClientboundEntityEventPacket p)) return;
        if (p.getEventId() != EntityEvent.PROTECTED_FROM_DEATH) return;
        LocalPlayer player = mc.player;
        ClientLevel level = mc.level;
        mc.execute(() -> {
            if (isEnabled() && player == mc.player && level == mc.level && p.getEntity(level) == player) ticks = 0;
        });
    }

    // Meteor PlayerUtils.possibleHealthReductions: maximum predicted damage, not sum.
    private float possibleHealthReductions(boolean entities, boolean fall) {
        float damageTaken = 0;
        if (entities) {
            for (Entity entity : mc.level.entitiesForRendering()) {
                if (entity instanceof EndCrystal)
                    damageTaken = Math.max(damageTaken, MeteorTotemDamage.crystalDamage(mc.player, entity.position()));
                else if (entity instanceof Player player && player != mc.player
                        && !Managers.FRIEND.isFriend(player) && mc.player.distanceToSqr(player) <= 25)
                    damageTaken = Math.max(damageTaken, MeteorTotemDamage.getAttackDamage(player, mc.player));
            }

            if (mc.level.environmentAttributes().getValue(EnvironmentAttributes.BED_RULE, mc.player.blockPosition()).explodes()) {
                BlockPos pos = mc.player.blockPosition();
                int range = 6;
                for (BlockPos bp : BlockPos.betweenClosed(pos.offset(-range, -range, -range), pos.offset(range, range, range))) {
                    if (mc.level.getBlockState(bp).getBlock() instanceof BedBlock)
                        damageTaken = Math.max(damageTaken, MeteorTotemDamage.bedDamage(mc.player,
                                new Vec3(bp.getX(), bp.getY(), bp.getZ())));
                }
            }
        }
        if (fall && !ModuleManager.noFall.isEnabled() && mc.player.fallDistance > 3) {
            float damage = MeteorTotemDamage.fallDamage(mc.player);
            if (damage > damageTaken && !isAboveWater(mc.player)) damageTaken = damage;
        }
        return damageTaken;
    }

    // Meteor EntityUtils.isAboveWater, down to the actual dimension bottom.
    private boolean isAboveWater(Entity entity) {
        BlockPos.MutableBlockPos pos = entity.blockPosition().mutable();
        while (pos.getY() > mc.level.getMinY()) {
            var state = mc.level.getBlockState(pos);
            var block = state.getBlock();
            if (block != Blocks.COBWEB && block != Blocks.BAMBOO_SAPLING && state.isSolid()) break;
            if (state.getFluidState().getType() == Fluids.WATER) return true;
            pos.move(0, -1, 0);
        }
        return false;
    }

    public boolean isLocked() { return isEnabled() && locked; }
    @Override public String getDisplayInfo() { return String.valueOf(totems); }

    public enum Mode { Smart, Strict }
}
