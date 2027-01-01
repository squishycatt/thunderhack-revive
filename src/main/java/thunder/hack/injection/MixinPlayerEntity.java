package thunder.hack.injection;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import thunder.hack.ThunderHack;
import thunder.hack.core.manager.client.ModuleManager;
import thunder.hack.events.impl.EventAttack;
import thunder.hack.features.modules.Module;

@Mixin(Player.class)
abstract class MixinPlayerEntity {
    @Inject(method = "attack", at = @At("HEAD"), cancellable = true)
    private void thunderhack$attack(Entity target, CallbackInfo ci) {
        if ((Object) this != Module.mc.player)
            return;
        EventAttack event = new EventAttack(target, false);
        ThunderHack.EVENT_BUS.post(event);
        if (event.isCancelled())
            ci.cancel();
    }

    @Inject(method="isStayingOnGroundSurface", at=@At("HEAD"), cancellable=true)
    private void stayOnBlock(CallbackInfoReturnable<Boolean> cir) {
        if ((Object)this == Module.mc.player && ModuleManager.safeWalk.isEnabled()) cir.setReturnValue(true);
    }
    @Inject(method="blockInteractionRange", at=@At("HEAD"), cancellable=true)
    private void thunderhack$blockRange(CallbackInfoReturnable<Double> result) {
        var reach = ModuleManager.reach;
        if ((Object)this == Module.mc.player && reach.isEnabled())
            result.setReturnValue((double)(reach.Creative.getValue() && Module.mc.player.isCreative() ? reach.creativeBlocksRange : reach.blocksRange).getValue());
    }

    @Inject(method="entityInteractionRange", at=@At("HEAD"), cancellable=true)
    private void thunderhack$entityRange(CallbackInfoReturnable<Double> result) {
        var reach = ModuleManager.reach;
        if ((Object)this == Module.mc.player && reach.isEnabled())
            result.setReturnValue((double)(reach.Creative.getValue() && Module.mc.player.isCreative() ? reach.creativeEntityRange : reach.entityRange).getValue());
    }

    @Inject(method="getDisplayName", at=@At("HEAD"), cancellable=true)
    private void thunderhack$hideName(CallbackInfoReturnable<net.minecraft.network.chat.Component> result) {
        if (ModuleManager.media.isEnabled() && thunder.hack.features.modules.client.Media.nickProtect.getValue())
            result.setReturnValue(net.minecraft.network.chat.Component.literal("Protected"));
    }

    // Adapted from Meteor Client, copyright (c) Meteor Development, GPL-3.0.
    @com.llamalad7.mixinextras.injector.ModifyReturnValue(method = "getSpeed", at = @At("RETURN"))
    private float thunderhack$slowness(float original) {
        if ((Object) this != Module.mc.player || !ModuleManager.noSlow.isEnabled() || !ModuleManager.noSlow.slowness.getValue()) return original;
        float speed = Module.mc.player.getAbilities().getWalkingSpeed();
        return original < speed ? speed * (Module.mc.player.isSprinting() ? 1.3f : 1f) : original;
    }
}
