package thunder.hack.utility.interfaces;

import thunder.hack.features.modules.combat.Aura;

public interface IOtherClientPlayerEntity {
    void thunderhack$recordPosition(net.minecraft.world.phys.Vec3 previous, net.minecraft.world.phys.Vec3 next);

    void resolve(Aura.Resolver mode);

    void releaseResolver();
}
