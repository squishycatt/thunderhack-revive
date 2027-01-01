// Adapted from Meteor Client, copyright (c) Meteor Development, GPL-3.0.
package thunder.hack.features.modules.movement;

import thunder.hack.utility.player.MovementUtility;

import meteordevelopment.orbit.EventHandler;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.network.protocol.game.ServerboundUseItemPacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemUseAnimation;
import thunder.hack.events.impl.EventKeyboardInput;
import thunder.hack.features.modules.Module;
import thunder.hack.setting.Setting;
import thunder.hack.setting.impl.SettingGroup;

public class NoSlow extends Module {
    public NoSlow() {
        super("NoSlow", Category.MOVEMENT);
    }

    public final Setting<Mode> mode = new Setting<>("Mode", Mode.Meteor);
    private final Setting<Boolean> mainHand = new Setting<>("MainHand", true, value -> !mode.is(Mode.Meteor));
    private final Setting<SettingGroup> selection = new Setting<>("Selection", new SettingGroup(false, 0));
    private final Setting<Boolean> food = new Setting<>("Food", true, value -> !mode.is(Mode.Meteor)).addToGroup(selection);
    private final Setting<Boolean> projectiles = new Setting<>("Projectiles", true, value -> !mode.is(Mode.Meteor)).addToGroup(selection);
    private final Setting<Boolean> shield = new Setting<>("Shield", true, value -> !mode.is(Mode.Meteor)).addToGroup(selection);
    private final Setting<Boolean> utilities = new Setting<>("Utilities", false, value -> !mode.is(Mode.Meteor)).addToGroup(selection);
    public final Setting<Boolean> soulSand = new Setting<>("SoulSand", true).addToGroup(selection);
    public final Setting<Boolean> honey = new Setting<>("Honey", true).addToGroup(selection);
    public final Setting<Boolean> slime = new Setting<>("Slime", true).addToGroup(selection);
    public final Setting<Boolean> ice = new Setting<>("Ice", true).addToGroup(selection);
    public final Setting<Boolean> cobweb = new Setting<>("Cobweb", false, value -> !mode.is(Mode.Meteor)).addToGroup(selection);
    public final Setting<Boolean> powderSnow = new Setting<>("PowderSnow", false).addToGroup(selection);
    public final Setting<Boolean> sweetBerryBush = new Setting<>("SweetBerryBush", true).addToGroup(selection);
    public final Setting<Boolean> sneak = new Setting<>("Sneak", false).addToGroup(selection);
    public final Setting<Boolean> crawl = new Setting<>("Crawl", false).addToGroup(selection);

    public enum WebMode { Vanilla, Timer, None }
    public final Setting<Boolean> items = new Setting<>("Items", true);
    public final Setting<Boolean> airStrict = new Setting<>("AirStrict", false);
    public final Setting<Boolean> fluidDrag = new Setting<>("FluidDrag", false);
    public final Setting<Boolean> hunger = new Setting<>("Hunger", false);
    public final Setting<Boolean> slowness = new Setting<>("Slowness", false);
    public final Setting<WebMode> web = new Setting<>("Web", WebMode.Vanilla, v -> mode.is(Mode.Meteor));
    public final Setting<Float> webTimer = new Setting<>("WebTimer", 10f, 0.1f, 20f, v -> mode.is(Mode.Meteor) && web.is(WebMode.Timer));
    private float override, previousTimer;

    public boolean ignoreWeb() {
        return mode.is(Mode.Meteor) ? web.is(WebMode.Vanilla) : cobweb.getValue();
    }

    private void resetTimer() {
        if (override != 0 && thunder.hack.ThunderHack.TICK_TIMER == override)
            thunder.hack.ThunderHack.TICK_TIMER = previousTimer;
        override = 0;
    }

    @Override public void onLogout() { resetTimer(); }
    @Override public void onUnload() { resetTimer(); }

    private boolean returnSneak;
    private boolean previousSneak;
    private boolean previousSprint;

    @Override
    public void onUpdate() {
        if (mc.player == null || mc.level == null) return;

        restoreMusteryInput();
        if (mode.is(Mode.Meteor) && web.is(WebMode.Timer) && !mc.player.onGround()
                && mc.player.getInBlockState().is(net.minecraft.world.level.block.Blocks.COBWEB)) {
            if (override == 0) previousTimer = thunder.hack.ThunderHack.TICK_TIMER;
            thunder.hack.ThunderHack.TICK_TIMER = override = webTimer.getValue();
        } else resetTimer();
        if (mode.is(Mode.Meteor) || !items.getValue()) return;

        if (mc.player.isUsingItem() && !mc.player.isHandsBusy() && !mc.player.isFallFlying()) {
            switch (mode.getValue()) {
                case StrictNCP -> sendPacket(new ServerboundSetCarriedItemPacket(mc.player.getInventory().getSelectedSlot()));
                case MusteryGrief -> {
                    if (mc.player.onGround() && mc.options.keyJump.isDown()) {
                        previousSneak = mc.options.keyShift.isDown();
                        previousSprint = mc.player.isSprinting();
                        mc.options.keyShift.setDown(true);
                        returnSneak = true;
                    }
                }
                case Grim -> {
                    if (mc.player.getUsedItemHand() == InteractionHand.OFF_HAND) {
                        sendPacket(new ServerboundSetCarriedItemPacket(mc.player.getInventory().getSelectedSlot() % 8 + 1));
                        sendPacket(new ServerboundSetCarriedItemPacket(mc.player.getInventory().getSelectedSlot() % 7 + 2));
                        sendPacket(new ServerboundSetCarriedItemPacket(mc.player.getInventory().getSelectedSlot()));
                    } else if (mainHand.getValue()) {
                        // TODO rotations
                        sendSequencedPacket(id -> new ServerboundUseItemPacket(InteractionHand.OFF_HAND, id, mc.player.getYRot(), mc.player.getXRot()));
                    }
                }
                case Matrix -> {
                    if (mc.player.onGround() && !mc.options.keyJump.isDown()) {
                        mc.player.setDeltaMovement(mc.player.getDeltaMovement().x * 0.3, mc.player.getDeltaMovement().y, mc.player.getDeltaMovement().z * 0.3);
                    } else if (mc.player.fallDistance > 0.2f)
                        mc.player.setDeltaMovement(mc.player.getDeltaMovement().x * 0.95f, mc.player.getDeltaMovement().y, mc.player.getDeltaMovement().z * 0.95f);
                }
                case GrimNew -> {
                    if (mc.player.getUsedItemHand() == InteractionHand.OFF_HAND) {
                        sendPacket(new ServerboundSetCarriedItemPacket(mc.player.getInventory().getSelectedSlot() % 8 + 1));
                        sendPacket(new ServerboundSetCarriedItemPacket(mc.player.getInventory().getSelectedSlot() % 7 + 2));
                        sendPacket(new ServerboundSetCarriedItemPacket(mc.player.getInventory().getSelectedSlot()));
                    } else if (mainHand.getValue() && (mc.player.getTicksUsingItem() <= 3 || mc.player.tickCount % 2 == 0)) {
                        sendSequencedPacket(id -> new ServerboundUseItemPacket(InteractionHand.OFF_HAND, id, mc.player.getYRot(), mc.player.getXRot()));
                    }
                }
                case Matrix2 -> {
                    if (mc.player.onGround())
                        if (mc.player.tickCount % 2 == 0)
                            mc.player.setDeltaMovement(mc.player.getDeltaMovement().x * 0.5f, mc.player.getDeltaMovement().y, mc.player.getDeltaMovement().z * 0.5f);
                        else
                            mc.player.setDeltaMovement(mc.player.getDeltaMovement().x * 0.95f, mc.player.getDeltaMovement().y, mc.player.getDeltaMovement().z * 0.95f);
                }
                case LFCraft -> {
                    if (mc.player.getTicksUsingItem() <= 3)
                        sendSequencedPacket(id -> new ServerboundPlayerActionPacket(ServerboundPlayerActionPacket.Action.ABORT_DESTROY_BLOCK, mc.player.blockPosition().above(), Direction.NORTH, id));
                }
                case Intave -> {
                    sendPacket(new ServerboundPlayerActionPacket(ServerboundPlayerActionPacket.Action.RELEASE_USE_ITEM, mc.player.blockPosition(), Direction.UP));
                    if (mc.player.getTicksUsingItem() >= 3) {
                        mc.player.releaseUsingItem();
                        sendPacket(new ServerboundPlayerActionPacket(ServerboundPlayerActionPacket.Action.RELEASE_USE_ITEM, mc.player.blockPosition(), Direction.UP));
                    }
                }
                case FunTime -> {
                    if (mc.player.getUsedItemHand() == InteractionHand.OFF_HAND) {
                        sendPacket(new ServerboundSetCarriedItemPacket(mc.player.getInventory().getSelectedSlot() % 8 + 1));
                        sendPacket(new ServerboundSetCarriedItemPacket(mc.player.getInventory().getSelectedSlot() % 7 + 2));
                        sendPacket(new ServerboundSetCarriedItemPacket(mc.player.getInventory().getSelectedSlot()));
                    } else if (mainHand.getValue()) {
                        sendSequencedPacket(id -> new ServerboundUseItemPacket(InteractionHand.OFF_HAND, id, mc.player.getYRot(), mc.player.getXRot()));
                    }
                }
            }
        }
    }

    @EventHandler
    public void onKeyboardInput(EventKeyboardInput e) {
        if (mc.player == null || mc.player.input == null) return;
        if (mode.getValue() == Mode.Matrix3 && mc.player.isUsingItem() && !mc.player.isFallFlying()) {
            float forward = mc.player.input.getMoveVector().y;
            float left = mc.player.input.getMoveVector().x;
            MovementUtility.setForward(forward * 5f);
            MovementUtility.setLeft(left * 5f);
            float mult = 1f;

            if (mc.player.onGround()) {
                if (forward != 0 && left != 0) {
                    MovementUtility.setForward(forward * 0.35f);
                    MovementUtility.setLeft(left * 0.35f);
                } else {
                    MovementUtility.setForward(forward * 0.5f);
                    MovementUtility.setLeft(left * 0.5f);
                }
            } else {
                if (forward != 0 && left != 0) {
                    mult = 0.47f;
                } else mult = 0.67f;
            }
            MovementUtility.setForward(mc.player.input.getMoveVector().y * mult);
            MovementUtility.setLeft(mc.player.input.getMoveVector().x * mult);
        }
    }

    public boolean canNoSlow() {
        if (!items.getValue()) return false;
        if (mode.is(Mode.Meteor)) return true;
        if (mc.player == null || mc.level == null) return false;

        if (mode.getValue() == Mode.Matrix3)
            return false;

        ItemUseAnimation animation = mc.player.getUseItem().getUseAnimation();
        if (!food.getValue() && (animation == ItemUseAnimation.EAT || animation == ItemUseAnimation.DRINK)) return false;
        if (!shield.getValue() && animation == ItemUseAnimation.BLOCK) return false;
        if (!projectiles.getValue() && (animation == ItemUseAnimation.BOW || animation == ItemUseAnimation.CROSSBOW
                || animation == ItemUseAnimation.TRIDENT || animation == ItemUseAnimation.SPEAR)) return false;
        if (!utilities.getValue() && (animation == ItemUseAnimation.SPYGLASS || animation == ItemUseAnimation.TOOT_HORN
                || animation == ItemUseAnimation.BRUSH || animation == ItemUseAnimation.BUNDLE)) return false;

        if (mode.getValue() == Mode.MusteryGrief && mc.player.onGround() && !mc.options.keyJump.isDown())
            return false;

        if (!mainHand.getValue() && mc.player.getUsedItemHand() == InteractionHand.MAIN_HAND)
            return false;

        ItemUseAnimation offhandAnimation = mc.player.getOffhandItem().getUseAnimation();
        if ((offhandAnimation == ItemUseAnimation.EAT || offhandAnimation == ItemUseAnimation.DRINK || offhandAnimation == ItemUseAnimation.BLOCK)
                && (mode.getValue() == Mode.GrimNew || mode.getValue() == Mode.Grim) && mc.player.getUsedItemHand() == InteractionHand.MAIN_HAND)
            return false;

        return true;
    }

    private void restoreMusteryInput() {
        if (!returnSneak) return;
        mc.options.keyShift.setDown(previousSneak);
        mc.player.setSprinting(previousSprint);
        returnSneak = false;
    }

    @Override
    public void onDisable() {
        resetTimer();
        if (mc.player != null) restoreMusteryInput();
    }

    public enum Mode {
        Meteor,
        NCP, StrictNCP, Matrix, Grim, MusteryGrief, GrimNew, Matrix2, LFCraft, Matrix3, Intave, FunTime
    }
}
