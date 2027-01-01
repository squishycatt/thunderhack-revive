/*
 * This file is part of the Meteor Client distribution (https://github.com/MeteorDevelopment/meteor-client).
 * Copyright (c) Meteor Development.
 */

package thunder.hack.injection;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import net.minecraft.world.food.FoodData;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(FoodData.class)
public abstract class FoodDataMixin {
    @ModifyExpressionValue(method = "hasEnoughFood()Z", at = @At(value = "CONSTANT", args = "floatValue=6.0f"))
    private float onHunger(float constant) {
        if (thunder.hack.features.modules.Module.mc.player != null && (Object) this == thunder.hack.features.modules.Module.mc.player.getFoodData() && thunder.hack.core.manager.client.ModuleManager.noSlow.isEnabled() && thunder.hack.core.manager.client.ModuleManager.noSlow.hunger.getValue()) return -1;
        return constant;
    }
}
