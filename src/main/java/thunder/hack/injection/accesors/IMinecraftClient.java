package thunder.hack.injection.accesors;

import com.mojang.authlib.minecraft.UserApiService;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(Minecraft.class)
public interface IMinecraftClient {
    @Accessor("rightClickDelay")
    int getUseCooldown();

    @Accessor("rightClickDelay")
    void setUseCooldown(int val);

    @Invoker("startUseItem")
    void idoItemUse();

    @Invoker("startAttack")
    boolean idoAttack();

}
