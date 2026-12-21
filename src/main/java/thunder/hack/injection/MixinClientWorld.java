package thunder.hack.injection;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import thunder.hack.ThunderHack;
import thunder.hack.core.manager.client.ModuleManager;
import thunder.hack.events.impl.EventEntityRemoved;
import thunder.hack.events.impl.EventEntitySpawn;
import thunder.hack.events.impl.EventEntitySpawnPost;
import thunder.hack.features.modules.Module;

import thunder.hack.setting.impl.ColorSetting;

import static thunder.hack.features.modules.Module.mc;

import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

@Mixin(ClientLevel.class)
public class MixinClientWorld {
    @Inject(method = "setServerVerifiedBlockState", at = @At("RETURN"))
    private void thunderhack$verifiedBlock(BlockPos pos, BlockState state, int flags, CallbackInfo ci) {
        ModuleManager.blockESP.invalidateBlock((ClientLevel) (Object) this, pos);
    }

    @Inject(method = "setBlock", at = @At("RETURN"))
    private void thunderhack$onBlockChanged(BlockPos pos, BlockState state, int flags, int recursionDepth,
                                           CallbackInfoReturnable<Boolean> cir) {
        if (cir.getReturnValueZ()) ModuleManager.blockESP.invalidateBlock((ClientLevel) (Object) this, pos);
    }

    @Inject(method = "addEntity", at = @At("HEAD"), cancellable = true)
    public void addEntityHook(Entity entity, CallbackInfo ci) {
        if(Module.fullNullCheck()) return;
        EventEntitySpawn ees = new EventEntitySpawn(entity);
        ThunderHack.EVENT_BUS.post(ees);
        if (ees.isCancelled()) {
            ci.cancel();
        }
    }

    @Inject(method = "addEntity", at = @At("RETURN"), cancellable = true)
    public void addEntityHookPost(Entity entity, CallbackInfo ci) {
        if(Module.fullNullCheck()) return;
        EventEntitySpawnPost ees = new EventEntitySpawnPost(entity);
        ThunderHack.EVENT_BUS.post(ees);
        if (ees.isCancelled()) {
            ci.cancel();
        }
    }

    @Inject(method = "removeEntity", at = @At("HEAD"))
    public void removeEntityHook(int entityId, Entity.RemovalReason removalReason, CallbackInfo ci) {
        if(Module.fullNullCheck()) return;
        EventEntityRemoved eer = new EventEntityRemoved(mc.level.getEntity(entityId));
        ThunderHack.EVENT_BUS.post(eer);
    }

}
