package thunder.hack.features.modules.combat;

import meteordevelopment.orbit.EventHandler;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket;
import net.minecraft.network.protocol.game.ServerboundUseItemPacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.Items;
import thunder.hack.events.impl.PacketEvent;
import thunder.hack.features.modules.Module;
import thunder.hack.setting.Setting;
import thunder.hack.setting.impl.SettingGroup;
import thunder.hack.utility.Timer;

import java.util.Random;

public final class BowPop extends Module {
    public Setting<Boolean> rotation = new Setting<>("Rotation", false);
    public Setting<ModeEn> Mode = new Setting<>("Mode", ModeEn.Maximum);
    public Setting<Float> factor = new Setting<>("Factor", 1f, 1f, 20f);
    public Setting<exploitEn> exploit = new Setting<>("Exploit", exploitEn.Strong);
    public Setting<Float> scale = new Setting<>("Scale", 0.01f, 0.01f, 0.4f);
    public Setting<Boolean> minimize = new Setting<>("Minimize", false);
    public Setting<Float> delay = new Setting<>("Delay", 5f, 0f, 10f);
    public final Setting<SettingGroup> selection = new Setting<>("Selection", new SettingGroup(false, 0));
    public final Setting<Boolean> bow = new Setting<>("Bows", true).addToGroup(selection);
    public final Setting<Boolean> pearls = new Setting<>("EPearls", true).addToGroup(selection);
    public final Setting<Boolean> xp = new Setting<>("XP", true).addToGroup(selection);
    public final Setting<Boolean> eggs = new Setting<>("Eggs", true).addToGroup(selection);
    public final Setting<Boolean> potions = new Setting<>("SplashPotions", true).addToGroup(selection);
    public final Setting<Boolean> snowballs = new Setting<>("Snowballs", true).addToGroup(selection);

    private final Timer delayTimer = new Timer();
    private final Random rnd = new Random();

    public BowPop() {
        super("BowPop", Category.COMBAT);
    }

    @EventHandler
    public void onPacketSend(PacketEvent.Send event) {
        if (fullNullCheck() || !delayTimer.passedMs((long) (delay.getValue() * 1000)))
            return;

        if (!(event.getPacket() instanceof ServerboundPlayerActionPacket action && action.getAction() == ServerboundPlayerActionPacket.Action.RELEASE_USE_ITEM
                && mc.player.getActiveItem().getItem() == Items.BOW && bow.getValue())
                && !(event.getPacket() instanceof ServerboundUseItemPacket use && use.getHand() == InteractionHand.MAIN_HAND && isSelectedProjectile()))
            return;

        sendPacket(new ServerboundPlayerCommandPacket(mc.player, ServerboundPlayerCommandPacket.Action.START_SPRINTING));

        double[] strictDirection = new double[]{
                100f * -Math.sin(Math.toRadians(mc.player.getYRot())),
                100f * Math.cos(Math.toRadians(mc.player.getYRot()))
        };

        switch (exploit.getValue()) {
            case Fast -> {
                for (int i = 0; i < getRuns(); i++) {
                    spoof(mc.player.getX(), minimize.getValue() ? mc.player.getY() : mc.player.getY() - 1e-10, mc.player.getZ(), true);
                    spoof(mc.player.getX(), mc.player.getY() + 1e-10, mc.player.getZ(), false);
                }
            }
            case Strong -> {
                for (int i = 0; i < getRuns(); i++) {
                    spoof(mc.player.getX(), mc.player.getY() + 1e-10, mc.player.getZ(), false);
                    spoof(mc.player.getX(), minimize.getValue() ? mc.player.getY() : mc.player.getY() - 1e-10, mc.player.getZ(), true);
                }
            }
            case Phobos -> {
                for (int i = 0; i < getRuns(); i++) {
                    spoof(mc.player.getX(), mc.player.getY() + 0.00000000000013, mc.player.getZ(), true);
                    spoof(mc.player.getX(), mc.player.getY() + 0.00000000000027, mc.player.getZ(), false);
                }
            }
            case Strict -> {
                for (int i = 0; i < getRuns(); i++) {
                    if (rnd.nextBoolean())
                        spoof(mc.player.getX() - strictDirection[0], mc.player.getY(), mc.player.getZ() - strictDirection[1], false);
                    else
                        spoof(mc.player.getX() + strictDirection[0], mc.player.getY(), mc.player.getZ() + strictDirection[1], true);
                }
            }
            case WB -> {
                for (int i = 0; i < getRuns(); i++)
                    spoof(mc.player.getX() + getWorldBorderRnd(), mc.player.getY(), mc.player.getZ() + getWorldBorderRnd(), false);
            }
        }
        delayTimer.reset();
    }

    private boolean isSelectedProjectile() {
        var item = mc.player.getMainHandItem().getItem();
        return (item == Items.ENDER_PEARL && pearls.getValue())
                || (item == Items.EXPERIENCE_BOTTLE && xp.getValue())
                || (item == Items.EGG && eggs.getValue())
                || (item == Items.SPLASH_POTION && potions.getValue())
                || (item == Items.SNOWBALL && snowballs.getValue());
    }

    private void spoof(double x, double y, double z, boolean ground) {
        if (rotation.getValue())
            sendPacket(new ServerboundMovePlayerPacket.PosRot(x, y, z, mc.player.getYRot(), mc.player.getXRot(), ground, false));
        else
            sendPacket(new ServerboundMovePlayerPacket.Pos(x, y, z, ground, false));
    }

    private int getRuns() {
        return switch (Mode.getValue()) {
            case Normal -> (int) Math.floor(factor.getValue());
            case Maximum -> (int) (30f * factor.getValue());
            case Factorised -> 10 + (int) (factor.getValue() - 1);
        };
    }

    private int getWorldBorderRnd() {
        if (mc.isLocalServer())
            return 1;

        int n = rnd.nextInt(29000000);
        return rnd.nextBoolean() ? n : -n;
    }

    private enum exploitEn {
        Strong, Fast, Strict, Phobos, WB
    }

    private enum ModeEn {
        Normal, Maximum, Factorised
    }
}
