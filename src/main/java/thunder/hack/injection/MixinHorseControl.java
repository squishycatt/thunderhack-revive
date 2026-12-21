package thunder.hack.injection;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.world.entity.animal.equine.AbstractHorse;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import thunder.hack.core.manager.client.ModuleManager;

@Mixin(AbstractHorse.class)
abstract class MixinHorseControl {
    @ModifyExpressionValue(method="getControllingPassenger", at=@At(value="INVOKE", target="Lnet/minecraft/world/entity/animal/equine/AbstractHorse;isSaddled()Z"))
    private boolean thunderhack$control(boolean saddled) {
        return saddled || (((AbstractHorse)(Object)this).level().isClientSide() && ModuleManager.entityControl.isEnabled());
    }
}
