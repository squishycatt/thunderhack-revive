package thunder.hack.injection;

import net.minecraft.client.player.RemotePlayer;
import net.minecraft.world.phys.Vec3;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import thunder.hack.core.manager.client.ModuleManager;
import thunder.hack.features.modules.Module;
import thunder.hack.features.modules.combat.Aura;
import thunder.hack.features.modules.misc.FakePlayer;
import thunder.hack.utility.interfaces.IOtherClientPlayerEntity;
import java.util.ArrayDeque;

@Mixin(RemotePlayer.class)
abstract class MixinRemoteResolver implements IOtherClientPlayerEntity {
    @Unique private record PositionSample(Vec3 position, long when) {}
    @Unique private final ArrayDeque<PositionSample> thunderhack$history = new ArrayDeque<>();
    @Unique private Vec3 thunderhack$previous, thunderhack$latest, thunderhack$backup;

    @Override public synchronized void thunderhack$recordPosition(Vec3 previous, Vec3 next) {
        var self = (RemotePlayer)(Object)this;
        if (self == FakePlayer.fakePlayer || previous == null || next == null || next.equals(previous)) return;
        thunderhack$previous = previous;
        thunderhack$latest = next;
        long now = System.nanoTime();
        thunderhack$history.addLast(new PositionSample(previous, now));
        while (thunderhack$history.size() > 64 || now - thunderhack$history.getFirst().when() > 1_500_000_000L)
            thunderhack$history.removeFirst();
    }

    @Override public synchronized void resolve(Aura.Resolver mode) {
        var self = (RemotePlayer)(Object)this;
        if (self == FakePlayer.fakePlayer || Module.mc.player == null || thunderhack$backup != null || thunderhack$latest == null) return;
        Vec3 chosen = thunderhack$latest;
        if (mode == Aura.Resolver.Advantage && thunderhack$previous != null
                && Module.mc.player.position().distanceToSqr(thunderhack$previous) < Module.mc.player.position().distanceToSqr(chosen))
            chosen = thunderhack$previous;
        if (mode == Aura.Resolver.BackTrack) {
            long cutoff = System.nanoTime() - (long)ModuleManager.aura.backTicks.getValue() * 50_000_000L;
            double closest = Double.POSITIVE_INFINITY;
            for (var sample : thunderhack$history) {
                if (sample.when() < cutoff) continue;
                double distance = Module.mc.player.position().distanceToSqr(sample.position());
                if (distance < closest) { closest = distance; chosen = sample.position(); }
            }
        }
        thunderhack$backup = self.position();
        self.setPos(chosen);
        if (Aura.target == self) ModuleManager.aura.resolvedBox = self.getBoundingBox();
    }

    @Override public synchronized void releaseResolver() {
        if (thunderhack$backup == null) return;
        var self = (RemotePlayer)(Object)this;
        self.setPos(thunderhack$backup);
        thunderhack$backup = null;
    }
}
