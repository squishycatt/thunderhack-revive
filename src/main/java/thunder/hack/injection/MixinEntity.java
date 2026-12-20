package thunder.hack.injection;

import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import thunder.hack.features.modules.render.Trails;
import thunder.hack.utility.interfaces.IEntity;

import java.util.ArrayList;
import java.util.List;

@Mixin(Entity.class)
public abstract class MixinEntity implements IEntity {
    @Unique
    private final List<Trails.Trail> thunderhack$trails = new ArrayList<>();

    @Override
    public List<Trails.Trail> getTrails() {
        return thunderhack$trails;
    }

    @Override
    public BlockPos thunderHack_Recode$getVelocityBP() {
        return ((Entity) (Object) this).getOnPos();
    }
}
