package thunder.hack.injection;

import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;
import org.lwjgl.glfw.GLFWImage;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import thunder.hack.ThunderHack;
import thunder.hack.core.manager.client.ModuleManager;
import thunder.hack.events.impl.*;
import thunder.hack.gui.clickui.ClickGUI;
import thunder.hack.gui.font.FontRenderers;
import thunder.hack.features.modules.Module;
import thunder.hack.utility.render.WindowResizeCallback;

import java.io.IOException;
import java.io.InputStream;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Overlay;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.multiplayer.JoinMultiplayerScreen;
import net.minecraft.client.main.GameConfig;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.server.packs.PackResources;

import static thunder.hack.features.modules.Module.mc;

import com.mojang.blaze3d.platform.IconSet;
import com.mojang.blaze3d.platform.MacosUtil;
import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.platform.Window;

@Mixin(Minecraft.class)
public abstract class MixinMinecraftClient {

    @Inject(method = "<init>", at = @At("TAIL"))
    void postWindowInit(GameConfig args, CallbackInfo ci) {
        try {
            FontRenderers.settings = FontRenderers.create(12f, "comfortaa");
            FontRenderers.modules = FontRenderers.create(15f, "comfortaa");
            FontRenderers.categories = FontRenderers.create(18f, "comfortaa");
            FontRenderers.thglitch = FontRenderers.create(36f, "glitched");
            FontRenderers.thglitchBig = FontRenderers.create(72f, "glitched");
            FontRenderers.monsterrat = FontRenderers.create(18f, "monsterrat");
            FontRenderers.sf_bold = FontRenderers.create(16f, "sf_bold");
            FontRenderers.sf_medium = FontRenderers.create(16f, "sf_medium");
            FontRenderers.sf_medium_mini = FontRenderers.create(12f, "sf_medium");
            FontRenderers.sf_medium_modules = FontRenderers.create(14f, "sf_medium");
            FontRenderers.sf_bold_mini = FontRenderers.create(14f, "sf_bold");
            FontRenderers.sf_bold_micro = FontRenderers.create(12f, "sf_bold");
            FontRenderers.profont = FontRenderers.create(16f, "profont");
            FontRenderers.icons = FontRenderers.create(20, "icons");
            FontRenderers.mid_icons = FontRenderers.create(46, "icons");
            FontRenderers.big_icons = FontRenderers.create(72, "icons");
        } catch (Exception e) {
            e.printStackTrace();
        }
    }

    @Inject(method = "tick", at = @At("HEAD"))
    void preTickHook(CallbackInfo ci) {
        if (!Module.fullNullCheck()) ThunderHack.EVENT_BUS.post(new EventTick());
    }

    @Inject(method = "tick", at = @At("RETURN"))
    void postTickHook(CallbackInfo ci) {
        if (!Module.fullNullCheck()) ThunderHack.EVENT_BUS.post(new EventPostTick());
    }

    @Inject(method = "startAttack", at = @At("HEAD"), cancellable = true)
    private void doAttackHook(CallbackInfoReturnable<Boolean> cir) {
        final EventAttack event = new EventAttack(null, true);
        ThunderHack.EVENT_BUS.post(event);
        if (event.isCancelled()) {
            cir.setReturnValue(false);
        }
    }

    @Inject(method = "continueAttack", at = @At("HEAD"), cancellable = true)
    private void handleBlockBreakingHook(boolean breaking, CallbackInfo ci) {
        EventHandleBlockBreaking event = new EventHandleBlockBreaking();
        ThunderHack.EVENT_BUS.post(event);
        if (event.isCancelled()) {
            ci.cancel();
        }
    }

    @com.llamalad7.mixinextras.injector.ModifyExpressionValue(method="pick", at=@org.spongepowered.asm.mixin.injection.At(value="INVOKE", target="Lnet/minecraft/client/player/LocalPlayer;raycastHitResult(FLnet/minecraft/world/entity/Entity;)Lnet/minecraft/world/phys/HitResult;"))
    private net.minecraft.world.phys.HitResult thunderhack$ignoreEntities(net.minecraft.world.phys.HitResult original, float tickDelta) {
        var mc = net.minecraft.client.Minecraft.getInstance();
        var module = thunder.hack.core.manager.client.ModuleManager.noEntityTrace;
        if (mc.player == null || !module.isEnabled()) return original;
        var item = mc.player.getMainHandItem();
        if (thunder.hack.features.modules.player.NoEntityTrace.ponly.getValue() && !item.is(net.minecraft.tags.ItemTags.PICKAXES)) return original;
        if (thunder.hack.features.modules.player.NoEntityTrace.noSword.getValue() && item.is(net.minecraft.tags.ItemTags.SWORDS)) return original;
        var camera = mc.getCameraEntity();
        return camera == null ? original : camera.pick(mc.player.blockInteractionRange(), tickDelta, false);
    }

    // Adapted from Meteor Client, copyright (c) Meteor Development, GPL-3.0.
    @com.llamalad7.mixinextras.injector.ModifyExpressionValue(method = "startUseItem", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/multiplayer/MultiPlayerGameMode;isDestroying()Z"))
    private boolean startUseItemModifyIsBreakingBlock(boolean original) {
        return !ModuleManager.multitask.mining() && original;
    }

    @com.llamalad7.mixinextras.injector.ModifyExpressionValue(method = "continueAttack", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;isUsingItem()Z"))
    private boolean continueAttackModifyIsUsingItem(boolean original) {
        return !ModuleManager.multitask.mining() && original;
    }

    @com.llamalad7.mixinextras.injector.ModifyExpressionValue(method = "handleKeybinds", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;isUsingItem()Z", ordinal = 0))
    private boolean handleKeybindsModifyIsUsingItem(boolean original) {
        return !ModuleManager.multitask.attackingEntities() && original;
    }

    @Inject(method = "handleKeybinds", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/player/LocalPlayer;isUsingItem()Z", ordinal = 0, shift = At.Shift.BEFORE))
    private void handleKeybindsInjectStopUsingItem(CallbackInfo ci) {
        if (ModuleManager.multitask.attackingEntities() && mc.player.isUsingItem()) {
            if (!mc.options.keyUse.isDown()) mc.gameMode.releaseUsingItem(mc.player);
            //noinspection StatementWithEmptyBody
            while (mc.options.keyUse.consumeClick()) { /* drain repeated use clicks */ }
        }
    }
}
