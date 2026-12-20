package thunder.hack.injection.accesors;

import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(ClientboundPlayerPositionPacket.class)
public interface ISPacketPlayerPosLook {
    @Accessor("yRot")
    void setYaw(float val);

    @Accessor("xRot")
    void setPitch(float val);
}