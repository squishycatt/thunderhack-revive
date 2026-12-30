package thunder.hack.utility.mapart;

import baritone.api.BaritoneAPI;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.phys.Vec2;
import net.minecraft.world.phys.Vec3;
import thunder.hack.ThunderHack;
import thunder.hack.features.modules.player.MapArt;
import thunder.hack.utility.player.MovementUtility;

import static thunder.hack.features.modules.Module.mc;

interface ArtTravel {
    void move(BlockPos destination);
    void stop();

    static ArtTravel create(MapArt options) {
        if (options.travel.is(MapArt.Travel.Baritone) && ThunderHack.baritone) return new Pathing();
        return new Walk(options);
    }

    final class Walk implements ArtTravel {
        private final MapArt options;
        private Vec2 previous, applied;

        Walk(MapArt options) { this.options = options; }

        @Override
        public void move(BlockPos destination) {
            if (options.travel.is(MapArt.Travel.Stationary) || mc.player.isPassenger() || mc.player.isInLiquid()) return;
            boolean air = options.flight.getValue() && options.creative.getValue()
                    && mc.player.isCreative() && mc.player.getAbilities().flying;
            if (!air && !mc.player.onGround()) return;
            Vec3 delta = Vec3.atCenterOf(destination).subtract(mc.player.position()).multiply(1, 0, 1);
            if (delta.lengthSqr() < 1.1) return;
            Vec3 dir = delta.normalize();
            // Stay beside the working row when it is already filled. Prefer the straight path on open ground.
            if (!safe(dir, air)) {
                Vec3 along = options.travel.is(MapArt.Travel.Columns) ? delta.multiply(0, 0, 1) : delta.multiply(1, 0, 0);
                if (along.lengthSqr() < 0.25) return;
                dir = along.normalize();
                if (!safe(dir, air)) return;
            }
            double yaw = Math.toRadians(mc.player.getYRot());
            previous = mc.player.input.getMoveVector();
            MovementUtility.setForward((float)((dir.z * Math.cos(yaw) - dir.x * Math.sin(yaw)) * 0.75));
            MovementUtility.setLeft((float)((dir.x * Math.cos(yaw) + dir.z * Math.sin(yaw)) * 0.75));
            applied = mc.player.input.getMoveVector();
        }

        private boolean safe(Vec3 dir, boolean air) {
            // Never drive off a ledge or over a missing chunk. Stop short of the target column.
            var ahead = mc.player.getBoundingBox().move(dir.scale(0.75));
            if (!mc.level.noCollision(mc.player, ahead)) return false;
            for (double x : new double[]{ahead.minX, ahead.maxX})
                for (double z : new double[]{ahead.minZ, ahead.maxZ}) {
                    BlockPos below = BlockPos.containing(x, ahead.minY - 0.1, z);
                    if (ArtPlacement.check(below) != null) return false;
                    if (!air && !mc.level.getBlockState(below).isFaceSturdy(mc.level, below, Direction.UP)) return false;
                    var state = mc.level.getBlockState(below.above());
                    if (!state.getFluidState().isEmpty() || state.ignitedByLava() && !state.isAir()
                            && !state.isSolid() && !(state.getBlock() instanceof net.minecraft.world.level.block.CarpetBlock)) return false;
                }
            return true;
        }

        @Override
        public void stop() {
            // Do not clear the user's input if the keyboard or another module has already updated it.
            if (applied != null && mc.player != null && mc.player.input != null && mc.player.input.getMoveVector() == applied) {
                MovementUtility.setForward(previous.y);
                MovementUtility.setLeft(previous.x);
            }
            previous = applied = null;
        }
    }

    final class Pathing implements ArtTravel {
        private BlockPos goal;
        @Override
        public void move(BlockPos destination) {
            var settings = BaritoneAPI.getSettings();
            if (settings.allowBreak.value || settings.allowPlace.value) {
                stop();
                return;
            }
            if (destination.equals(goal)) return;
            var manager = BaritoneAPI.getProvider().getPrimaryBaritone().getCommandManager();
            if (manager.execute("goto " + destination.getX() + " " + destination.getZ())) goal = destination;
        }

        @Override
        public void stop() {
            if (goal != null) BaritoneAPI.getProvider().getPrimaryBaritone().getCommandManager().execute("stop");
            goal = null;
        }
    }
}
