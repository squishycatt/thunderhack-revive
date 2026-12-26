package thunder.hack.features.modules.movement;

import meteordevelopment.orbit.EventHandler;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.common.ClientboundPingPacket;
import net.minecraft.network.protocol.game.ClientboundDamageEventPacket;
import net.minecraft.network.protocol.game.ClientboundExplodePacket;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.world.phys.Vec3;
import thunder.hack.core.manager.client.ModuleManager;
import thunder.hack.events.impl.PacketEvent;
import thunder.hack.features.modules.Module;
import thunder.hack.injection.accesors.IClientPlayerEntity;
import thunder.hack.injection.accesors.IExplosionS2CPacket;
import thunder.hack.injection.accesors.ISPacketEntityVelocity;
import thunder.hack.setting.Setting;
import thunder.hack.utility.player.MovementUtility;

import java.util.Optional;

public class Velocity extends Module {
    public Velocity() {
        super("Velocity", Category.MOVEMENT);
    }

    public Setting<Boolean> onlyAura = new Setting<>("OnlyDuringAura", false);
    public Setting<Boolean> pauseInWater = new Setting<>("PauseInLiquids", false);
    public Setting<Boolean> explosions = new Setting<>("Explosions", true);
    public Setting<Boolean> cc = new Setting<>("PauseOnFlag", false);
    public Setting<Boolean> fire = new Setting<>("PauseOnFire", false);
    private final Setting<modeEn> mode = new Setting<>("Mode", modeEn.Matrix);
    public Setting<Float> vertical = new Setting<>("Vertical", 0.0f, 0.0f, 100.0f, v -> mode.getValue() == modeEn.Custom);
    private final Setting<jumpModeEn> jumpMode = new Setting<>("JumpMode", jumpModeEn.Jump, v -> mode.getValue() == modeEn.Jump);
    public Setting<Float> horizontal = new Setting<>("Horizontal", 0.0f, 0.0f, 100.0f, v -> mode.getValue() == modeEn.Custom || mode.getValue() == modeEn.Jump);
    public Setting<Float> motion = new Setting<>("Motion", .42f, 0.4f, 0.5f, v -> mode.getValue() == modeEn.Jump);
    public Setting<Boolean> fail = new Setting<>("SmartFail", true, v -> mode.getValue() == modeEn.Jump);
    public Setting<Float> failRate = new Setting<>("FailRate", 0.3f, 0.0f, 1.0f, v -> mode.getValue() == modeEn.Jump && fail.getValue());
    public Setting<Float> jumpRate = new Setting<>("FailJumpRate", 0.25f, 0.0f, 1.0f, v -> mode.getValue() == modeEn.Jump && fail.getValue());
    public Setting<Integer> reversalDelay = new Setting<>("ReversalDelay", 2, 1, 5, v -> mode.getValue() == modeEn.Reversal);
    public Setting<Float> reversalX = new Setting<>("ReversalX", 0.5f, 0.0f, 1.0f, v -> mode.getValue() == modeEn.Reversal);
    public Setting<Float> reversalZ = new Setting<>("ReversalZ", 0.5f, 0.0f, 1.0f, v -> mode.getValue() == modeEn.Reversal);
    public Setting<Boolean> reversalOnlyMoving = new Setting<>("ReversalOnlyMoving", false, v -> mode.getValue() == modeEn.Reversal);
    public Setting<Boolean> grimAlternateBypass = new Setting<>("GrimAlternateBypass", true, v -> mode.getValue() == modeEn.Grim2344);

    private boolean doJump, failJump, skip, flag;
    private boolean reversalHandling, grimCanCancel, grimBypassPending;
    private boolean funTimeCanCancel, funTimePending;
    private int reversalTicks;
    private int grimTicks, ccCooldown, funTimeTicks;

    @EventHandler
    public void onPacketReceive(PacketEvent.Receive e) {
        if (fullNullCheck())
            return;

        if ((mc.player.isInWater() || mc.player.isUnderWater() || mc.player.isInLava()) && pauseInWater.getValue())
            return;

        if (mc.player.isOnFire() && fire.getValue() && mc.player.hurtTime > 0)
            return;

        if (e.getPacket() instanceof ClientboundDamageEventPacket damage && damage.entityId() == mc.player.getId()) {
            grimCanCancel = true;
            funTimeCanCancel = true;
        }

        if (ccCooldown > 0) {
            ccCooldown--;
            return;
        }

        if (e.getPacket() instanceof ClientboundSetEntityMotionPacket packet) {
            if (packet.id() == mc.player.getId() && (!onlyAura.getValue() || ModuleManager.aura.isEnabled())) {
                Vec3 movement = packet.movement();
                ISPacketEntityVelocity velocity = (ISPacketEntityVelocity) (Object) packet;
                switch (mode.getValue()) {
                    case Matrix -> {
                        if (!flag) {
                            e.cancel();
                            flag = true;
                        } else {
                            flag = false;
                            velocity.setMovement(new Vec3(movement.x * -0.1, movement.y, movement.z * -0.1));
                        }
                    }
                    case Redirect -> {
                        double vX = Math.abs(movement.x);
                        double vZ = Math.abs(movement.z);
                        double[] m = MovementUtility.forward(vX + vZ);
                        velocity.setMovement(new Vec3(m[0], 0, m[1]));
                    }
                    case Custom -> velocity.setMovement(new Vec3(
                            movement.x * horizontal.getValue() / 100f,
                            movement.y * vertical.getValue() / 100f,
                            movement.z * horizontal.getValue() / 100f));
                    case Sunrise -> {
                        e.cancel();
                        sendPacket(new ServerboundMovePlayerPacket.Pos(mc.player.getX(), -999.0, mc.player.getZ(), true, mc.player.horizontalCollision));
                    }
                    case Cancel -> e.cancel();
                    case Jump -> velocity.setMovement(new Vec3(
                            movement.x * horizontal.getValue() / 100f,
                            movement.y,
                            movement.z * horizontal.getValue() / 100f));
                    case OldGrim -> {
                        e.cancel();
                        grimTicks = 6;
                    }
                    case GrimNew -> {
                        e.cancel();
                        flag = true;
                    }
                    case Reversal -> {
                        if (!reversalOnlyMoving.getValue() || MovementUtility.isMoving()) {
                            reversalHandling = true;
                            reversalTicks = 0;
                        }
                    }
                    case Grim2344 -> {
                        if (grimCanCancel) {
                            e.cancel();
                            grimCanCancel = false;
                            grimBypassPending = true;
                        }
                    }
                    case PolarBlock -> {
                        if (mc.player.onGround()) {
                            var box = mc.player.getBoundingBox().move(0.0, (2.0 - mc.player.getBbHeight()) + 0.05, 0.0);
                            if (mc.level.getBlockCollisions(mc.player, box).iterator().hasNext())
                                velocity.setMovement(new Vec3(0.0, movement.y, 0.0));
                        }
                    }
                    case FunTime -> {
                        if (funTimeCanCancel) {
                            e.cancel();
                            funTimeCanCancel = false;
                            funTimePending = true;
                            funTimeTicks = 36 + new java.util.Random().nextInt(5);
                        }
                    }
                }
            }
        }

        if (e.getPacket() instanceof ClientboundExplodePacket explosion && explosions.getValue()) {
            IExplosionS2CPacket accessor = (IExplosionS2CPacket) (Object) explosion;
            Optional<Vec3> knockback = explosion.playerKnockback();
            switch (mode.getValue()) {
                case Cancel -> accessor.setPlayerKnockback(Optional.empty());
                case Custom -> knockback.ifPresent(v -> accessor.setPlayerKnockback(Optional.of(new Vec3(
                        v.x * horizontal.getValue() / 100f,
                        v.y * vertical.getValue() / 100f,
                        v.z * horizontal.getValue() / 100f))));
                case GrimNew -> {
                    accessor.setPlayerKnockback(Optional.empty());
                    flag = true;
                }
            }
        }

        if (mode.getValue() == modeEn.OldGrim) {
            if (e.getPacket() instanceof ClientboundPingPacket && grimTicks > 0) {
                e.cancel();
                grimTicks--;
            }
        }

        if (e.getPacket() instanceof ClientboundPlayerPositionPacket) {
            if (cc.getValue() || mode.getValue() == modeEn.GrimNew)
                ccCooldown = 5;
        }
    }

    @Override
    public void onUpdate() {
        if ((mc.player.isInWater() || mc.player.isUnderWater()) && pauseInWater.getValue())
            return;

        if (mode.getValue() == modeEn.Reversal && reversalHandling) {
            if (mc.player.getDeltaMovement().lengthSqr() == 0.0) {
                reversalHandling = false;
                reversalTicks = 0;
            } else if (++reversalTicks >= reversalDelay.getValue()) {
                Vec3 velocity = mc.player.getDeltaMovement();
                mc.player.setDeltaMovement(velocity.x * -reversalX.getValue(), velocity.y, velocity.z * -reversalZ.getValue());
                reversalHandling = false;
                reversalTicks = 0;
            }
        }
        if (mode.getValue() == modeEn.FunTime && funTimePending && --funTimeTicks <= 0) {
            funTimePending = false;
            for (int i = 0; i < 4; i++)
                sendPacket(new ServerboundMovePlayerPacket.PosRot(mc.player.getX(), mc.player.getY(), mc.player.getZ(),
                        mc.player.getYRot(), mc.player.getXRot(), mc.player.onGround(), mc.player.horizontalCollision));
            sendPacket(new ServerboundPlayerActionPacket(ServerboundPlayerActionPacket.Action.STOP_DESTROY_BLOCK,
                    mc.player.blockPosition(), mc.player.getDirection().getOpposite()));
        }
        if (mode.getValue() == modeEn.Grim2344 && grimBypassPending && mc.player != null) {
            grimBypassPending = false;
            int count = grimAlternateBypass.getValue() ? 4 : 1;
            for (int i = 0; i < count; i++)
                sendPacket(new ServerboundMovePlayerPacket.PosRot(mc.player.getX(), mc.player.getY(), mc.player.getZ(),
                        mc.player.getYRot(), mc.player.getXRot(), mc.player.onGround(), mc.player.horizontalCollision));
            sendPacket(new ServerboundPlayerActionPacket(ServerboundPlayerActionPacket.Action.STOP_DESTROY_BLOCK,
                    mc.player.blockPosition(), mc.player.getDirection().getOpposite()));
        }

        switch (mode.getValue()) {
            case Matrix -> {
                if (mc.player.hurtTime > 0 && !mc.player.onGround()) {
                    double yaw = mc.player.getYRot() * 0.017453292F;
                    double speed = Math.sqrt(mc.player.getDeltaMovement().x * mc.player.getDeltaMovement().x
                            + mc.player.getDeltaMovement().z * mc.player.getDeltaMovement().z);
                    mc.player.setDeltaMovement(-Math.sin(yaw) * speed, mc.player.getDeltaMovement().y, Math.cos(yaw) * speed);
                    mc.player.setSprinting(mc.player.tickCount % 2 != 0);
                }
            }
            case Jump -> {
                if ((failJump || mc.player.hurtTime > 6) && mc.player.onGround()) {
                    if (failJump)
                        failJump = false;
                    if (!doJump)
                        skip = true;
                    if (Math.random() <= failRate.getValue() && fail.getValue()) {
                        if (Math.random() <= jumpRate.getValue()) {
                            doJump = true;
                            failJump = true;
                        } else {
                            doJump = false;
                            failJump = false;
                        }
                    } else {
                        doJump = true;
                        failJump = false;
                    }
                    if (skip) {
                        skip = false;
                        return;
                    }
                    switch (jumpMode.getValue()) {
                        case Jump -> mc.player.jumpFromGround();
                        case Motion -> mc.player.setDeltaMovement(mc.player.getDeltaMovement().x, motion.getValue(), mc.player.getDeltaMovement().z);
                        case Both -> {
                            mc.player.jumpFromGround();
                            mc.player.setDeltaMovement(mc.player.getDeltaMovement().x, motion.getValue(), mc.player.getDeltaMovement().z);
                        }
                    }
                }
            }
            case GrimNew -> {
                if (flag) {
                    if (ccCooldown <= 0) {
                        sendPacket(new ServerboundMovePlayerPacket.PosRot(mc.player.getX(), mc.player.getY(), mc.player.getZ(),
                                ((IClientPlayerEntity) mc.player).getLastYaw(), ((IClientPlayerEntity) mc.player).getLastPitch(),
                                mc.player.onGround(), mc.player.horizontalCollision));
                        sendPacket(new ServerboundPlayerActionPacket(ServerboundPlayerActionPacket.Action.STOP_DESTROY_BLOCK,
                                BlockPos.containing(mc.player.position()), Direction.DOWN));
                    }
                    flag = false;
                }
            }
        }
        if (grimTicks > 0)
            grimTicks--;
    }

    @Override
    public void onEnable() {
        grimTicks = 0;
        reversalHandling = false;
        reversalTicks = 0;
        grimCanCancel = false;
        grimBypassPending = false;
        funTimeCanCancel = false;
        funTimePending = false;
        funTimeTicks = 0;
    }

    public enum modeEn {
        Matrix, Cancel, Sunrise, Custom, Redirect, OldGrim, Jump, GrimNew, Reversal, Grim2344, PolarBlock, FunTime
    }

    public enum jumpModeEn {
        Motion, Jump, Both
    }
}
