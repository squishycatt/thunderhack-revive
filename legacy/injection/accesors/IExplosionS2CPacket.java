package thunder.hack.injection.accesors;

import net.minecraft.network.protocol.game.ClientboundExplodePacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Mutable;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ClientboundExplodePacket.class)
public interface IExplosionS2CPacket {
    @Mutable
    @Accessor("knockbackX")
    void setMotionX(float velocityX);

    @Mutable
    @Accessor("knockbackY")
    void setMotionY(float velocityY);

    @Mutable
    @Accessor("knockbackZ")
    void setMotionZ(float velocityZ);

    @Accessor("knockbackX")
    float getMotionX();

    @Accessor("knockbackY")
    float getMotionY();

    @Accessor("knockbackZ")
    float getMotionZ();
}
