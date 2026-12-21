package thunder.hack.injection.accesors;

import net.minecraft.world.level.BaseSpawner;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(BaseSpawner.class)
public interface SpawnerDelayAccessor {
    @Accessor("spawnDelay")
    int thunderhack$getSpawnDelay();
}
