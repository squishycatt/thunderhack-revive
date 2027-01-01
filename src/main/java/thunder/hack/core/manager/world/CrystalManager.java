package thunder.hack.core.manager.world;

import thunder.hack.core.Managers;
import thunder.hack.core.manager.IManager;
import thunder.hack.core.manager.client.ModuleManager;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.phys.Vec3;

public class CrystalManager implements IManager {
    private final Map<Integer, Long> deadCrystals = new ConcurrentHashMap<>();
    private final Map<Integer, Attempt> attackedCrystals = new ConcurrentHashMap<>();
    private final Map<BlockPos, Attempt> awaitingPositions = new ConcurrentHashMap<>();

    public void onAttack(EndCrystal crystal) {
        setDead(crystal.getId(), System.currentTimeMillis());
        addAttack(crystal);
    }

    public void reset() {
        deadCrystals.clear();
        attackedCrystals.clear();
        awaitingPositions.clear();
    }

    public void update() {
        long time = System.currentTimeMillis();
        deadCrystals.entrySet().removeIf(entry -> time - entry.getValue() > Math.max(100L, Managers.SERVER.getPing() * 2L));
        attackedCrystals.entrySet().removeIf(entry -> entry.getValue().shouldRemove());
        awaitingPositions.entrySet().removeIf(entry -> entry.getValue().shouldRemove());
    }

    public boolean isDead(Integer id) {
        return deadCrystals.containsKey(id);
    }

    public void setDead(Integer id, long deathTime) {
        deadCrystals.putIfAbsent(id, deathTime);
    }

    public boolean isBlocked(Integer id) {
        Attempt attempt = attackedCrystals.get(id);
        return ModuleManager.autoCrystal.breakFailsafe.getValue() && attempt != null && attempt.canSetPosBlocked();
    }

    public void addAttack(EndCrystal entity) {
        attackedCrystals.compute(entity.getId(), (pos, attempt) -> {
            if (attempt == null) {
                return new Attempt(System.currentTimeMillis(), 1, entity.position());
            } else {
                if (ModuleManager.autoCrystal.breakFailsafe.getValue())
                    attempt.addAttempt();
                return attempt;
            }
        });
    }

    public Map<BlockPos, Attempt> getAwaitingPositions() {
        return awaitingPositions;
    }

    public Attempt confirmSpawn(BlockPos bp) {
        return awaitingPositions.remove(bp);
    }

    public void addAwaitingPos(BlockPos blockPos) {
        boolean blocked = ModuleManager.autoCrystal.isPositionBlockedByCrystal(blockPos);

        awaitingPositions.compute(blockPos, (pos, attempt) -> {
            if (attempt == null) {
                return new Attempt(System.currentTimeMillis(), 1, net.minecraft.world.phys.Vec3.atCenterOf(blockPos));
            } else {
                if (!blocked && ModuleManager.autoCrystal.placeFailsafe.getValue())
                    attempt.addAttempt();
                return attempt;
            }
        });
    }

    public boolean isPositionBlocked(BlockPos bp) {
        Attempt attempt = awaitingPositions.get(bp);
        return ModuleManager.autoCrystal.placeFailsafe.getValue() && attempt != null && attempt.canSetPosBlocked();
    }

    public class Attempt {
        long time;
        int attempts;
        float distance;
        public Vec3 pos;

        Attempt(long time, int attempts, Vec3 pos) {
            this.time = time;
            this.pos = pos;
            this.attempts = attempts;
            distance = (float) mc.player.distanceToSqr(pos);
        }

        public Vec3 getPos() {
            return pos;
        }

        public long getTime() {
            return time;
        }

        public float getDistance() {
            return distance;
        }

        public boolean shouldRemove() {
            // Failed placements must become eligible again even when standing still.
            return mc.player == null || Math.abs(distance - mc.player.distanceToSqr(pos)) >= 1f
                    || System.currentTimeMillis() - time >= Math.max(1500L, Managers.SERVER.getPing() * 4L);
        }

        public void addAttempt() {
            attempts++;
        }

        public boolean canSetPosBlocked() {
            return attempts >= Math.max(ModuleManager.autoCrystal.attempts.getValue(), Managers.SERVER.getPing() / 25f);
        }
    }
}
