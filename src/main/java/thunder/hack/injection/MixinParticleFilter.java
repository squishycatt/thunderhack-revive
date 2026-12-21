package thunder.hack.injection;

import net.minecraft.core.particles.ParticleTypes;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.*;
import org.spongepowered.asm.mixin.injection.callback.*;
import thunder.hack.core.manager.client.ModuleManager;

@Mixin(net.minecraft.client.particle.ParticleEngine.class)
abstract class MixinParticleFilter {

    @Inject(method="createParticle", at=@At("HEAD"), cancellable=true)
    private void filterParticle(net.minecraft.core.particles.ParticleOptions options,
                                double x, double y, double z, double dx, double dy, double dz,
                                CallbackInfoReturnable<net.minecraft.client.particle.Particle> result) {
        var filter = ModuleManager.noRender;
        if (filter == null || !filter.isEnabled()) return;
        var type = options.getType();
        if ((type == ParticleTypes.FIREWORK && filter.fireworks.getValue())
                || (type == ParticleTypes.ELDER_GUARDIAN && filter.elderGuardian.getValue())
                || ((type == ParticleTypes.EXPLOSION || type == ParticleTypes.EXPLOSION_EMITTER) && filter.explosions.getValue())
                || ((type == ParticleTypes.CAMPFIRE_COSY_SMOKE || type == ParticleTypes.CAMPFIRE_SIGNAL_SMOKE) && filter.campFire.getValue()))
            result.setReturnValue(null);
    }

    @Inject(method="add", at=@At("HEAD"), cancellable=true)
    private void filterDebris(net.minecraft.client.particle.Particle particle, CallbackInfo ci) {
        var filter = ModuleManager.noRender;
        if (filter != null && filter.isEnabled() && filter.breakParticles.getValue()
                && particle instanceof net.minecraft.client.particle.TerrainParticle) ci.cancel();
    }
}
