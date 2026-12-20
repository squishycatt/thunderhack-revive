package thunder.hack.features.modules.movement;

import net.minecraft.world.entity.LivingEntity;

import com.mojang.blaze3d.platform.InputConstants;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.network.protocol.game.ServerboundPlayerCommandPacket;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import thunder.hack.ThunderHack;
import thunder.hack.events.impl.EventSync;
import thunder.hack.events.impl.EventTravel;
import thunder.hack.injection.accesors.ILivingEntity;
import thunder.hack.features.modules.Module;
import thunder.hack.setting.Setting;
import thunder.hack.utility.math.MathUtility;

//https://github.com/InLieuOfLuna/elytra-recast <-- Author of this exploit
public class ElytraRecast extends Module {
    public ElytraRecast() {
        super("ElytraRecast", Category.MOVEMENT);
    }

    public Setting<Boolean> changePitch = new Setting<>("ChangePitch", true);
    public Setting<Float> pitchValue = new Setting<>("PitchValue", 55f, -90f, 90f, v -> changePitch.getValue());
    public Setting<Boolean> autoWalk = new Setting<>("AutoWalk", true);
    public Setting<Boolean> autoJump = new Setting<>("AutoJump", true);

    @EventHandler
    public void onSync(EventSync e) {
        if (changePitch.getValue()) mc.player.setXRot(pitchValue.getValue());
    }

    @Override
    public void onDisable() {
        if (!InputConstants.isKeyDown(mc.getWindow(), mc.options.keyUp.getDefaultKey().getValue()))
            mc.options.keyUp.setDown(false);
        if (!InputConstants.isKeyDown(mc.getWindow(), mc.options.keyJump.getDefaultKey().getValue()))
            mc.options.keyJump.setDown(false);
    }

    @Override
    public void onUpdate() {
        if (autoJump.getValue()) mc.options.keyJump.setDown(true);
        if (autoWalk.getValue()) mc.options.keyUp.setDown(true);

        if (!mc.player.isFallFlying() && mc.player.fallDistance > 0 && checkElytra())
            castElytra();

    }

    public boolean castElytra() {
        if (checkElytra() && mc.player.tryToStartFallFlying()) {
            sendPacket(new ServerboundPlayerCommandPacket(mc.player, ServerboundPlayerCommandPacket.Action.START_FALL_FLYING));
            return true;
        }
        return false;
    }

    private boolean checkElytra() {
        if (mc.player.input.keyPresses.jump() && !mc.player.getAbilities().flying && !mc.player.isPassenger() && !mc.player.onClimbable()) {
            ItemStack is = mc.player.getItemBySlot(EquipmentSlot.CHEST);
            return is.is(Items.ELYTRA) && (LivingEntity.canGlideUsing(is, EquipmentSlot.CHEST));
        }
        return false;
    }

}
