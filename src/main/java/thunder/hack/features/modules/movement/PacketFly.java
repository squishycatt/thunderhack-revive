package thunder.hack.features.modules.movement;

import meteordevelopment.orbit.EventHandler;
import net.minecraft.client.gui.screens.LevelLoadingScreen;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.network.protocol.game.ServerboundAcceptTeleportationPacket;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import thunder.hack.ThunderHack;
import thunder.hack.events.impl.EventMove;
import thunder.hack.events.impl.EventSync;
import thunder.hack.events.impl.PacketEvent;
import thunder.hack.injection.accesors.IPlayerPositionLookS2CPacket;
import thunder.hack.features.modules.Module;
import thunder.hack.setting.Setting;
import thunder.hack.setting.impl.BooleanSettingGroup;
import thunder.hack.utility.player.MovementUtility;

import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ThreadLocalRandom;

public class PacketFly extends Module {
    public PacketFly() {
        super("PacketFly", Category.MOVEMENT);
    }

    private final Setting<Mode> mode = new Setting<>("Mode", Mode.Fast);
    private final Setting<Type> type = new Setting<>("Type", Type.Preserve);
    private final Setting<Phase> phase = new Setting<>("Phase", Phase.Full);
    private final Setting<Boolean> limit = new Setting<>("Limit", true);
    private final Setting<BooleanSettingGroup> antiKick = new Setting<>("AntiKick", new BooleanSettingGroup(true));
    private final Setting<Integer> interval = new Setting<>("Interval", 4, 1, 50).addToGroup(antiKick);
    private final Setting<Integer> upInterval = new Setting<>("UpInterval", 20, 1, 50).addToGroup(antiKick);
    private final Setting<Float> anticKickOffset = new Setting<>("anticKickOffset", 0.04f, 0.008f, 1f).addToGroup(antiKick);
    private final Setting<Float> speed = new Setting<>("Speed", 1.0f, 0.0f, 10.0f);
    private final Setting<Float> upSpeed = new Setting<>("UpSpeed", 0.062f, 0.001f, 0.1f);
    private final Setting<Float> timer = new Setting<>("Timer", 1f, 0.1f, 5f);
    private final Setting<Integer> increaseTicks = new Setting<>("IncreaseTicks", 1, 1, 20);
    private final Setting<Float> factor = new Setting<>("Factor", 1f, 1f, 10f);
    private final Setting<Float> offset = new Setting<>("Offset", 1337f, 1f, 1337f, v -> type.is(Type.Up) || type.is(Type.Down));

    private final ConcurrentHashMap<Integer, Teleport> teleports = new ConcurrentHashMap<>();
    private int ticks, factorTicks, teleportId = -1;
    private boolean flip;
    private boolean sendingOwn;

    @Override
    public void onEnable() {
        ticks = 0;
        factorTicks = 0;
        teleports.clear();
        teleportId = -1;
        if (!fullNullCheck()) {
            teleportId = 0;
        }
    }

    @Override
    public void onDisable() {
        ThunderHack.TICK_TIMER = 1.0f;
        if (mc.player != null)
            mc.player.noPhysics = false;
    }

    public boolean getTickCounter(int n) {
        ++ticks;
        if (ticks >= n) {
            ticks = 0;
            return true;
        }
        return false;
    }

    private int getWorldBorder() {
        if (mc.isLocalServer())
            return 1;
        int n = ThreadLocalRandom.current().nextInt(29000000);
        return ThreadLocalRandom.current().nextBoolean() ? n : -n;
    }

    public Vec3 getVectorByMode(@NotNull Vec3 vec3d, Vec3 vec3d2) {
        Vec3 result = vec3d.add(vec3d2);
        switch (type.getValue()) {
            case Preserve -> result = result.add(getWorldBorder(), 0.0, getWorldBorder());
            case Up -> result = result.add(0.0, offset.getValue(), 0.0);
            case Down -> result = result.add(0.0, -offset.getValue(), 0.0);
            case Bounds -> result = new Vec3(result.x, mc.player.getY() <= 10.0 ? 255.0 : 1.0, result.z);
        }
        return result;
    }

    public void sendPackets(Vec3 vec3d, boolean confirm) {
        Vec3 motion = mc.player.position().add(vec3d);
        Vec3 rubberBand = getVectorByMode(vec3d, motion);

        sendingOwn = true;
        try {
            sendPacket(new ServerboundMovePlayerPacket.Pos(motion.x, motion.y, motion.z, mc.player.onGround(), mc.player.horizontalCollision));
            sendPacket(new ServerboundMovePlayerPacket.Pos(rubberBand.x, rubberBand.y, rubberBand.z, mc.player.onGround(), mc.player.horizontalCollision));

            if (confirm) {
                sendPacket(new ServerboundAcceptTeleportationPacket(++teleportId));
                teleports.put(teleportId, new Teleport(motion.x, motion.y, motion.z, System.currentTimeMillis()));
            }
        } finally {
            sendingOwn = false;
        }
    }

    @EventHandler
    public void onPacketReceive(PacketEvent.Receive event) {
        if (fullNullCheck())
            return;
        if (event.getPacket() instanceof ClientboundPlayerPositionPacket packet) {
            Teleport teleport = teleports.remove(packet.id());
            Vec3 position = packet.change().position();
            if (mc.player.isAlive()
                    && mc.level.hasChunk((int) mc.player.getX() >> 4, (int) mc.player.getZ() >> 4)
                    && !(mc.gui.screen() instanceof LevelLoadingScreen)
                    && mode.getValue() != Mode.Rubber
                    && teleport != null
                    && teleport.x() == position.x
                    && teleport.y() == position.y
                    && teleport.z() == position.z) {
                event.cancel();
                return;
            }

            ((IPlayerPositionLookS2CPacket) (Object) packet).setChange(
                    packet.change().withRotation(mc.player.getYRot(), mc.player.getXRot()));
            teleportId = packet.id();
        }
    }

    @EventHandler
    public void onPacketSend(PacketEvent.Send event) {
        if (event.getPacket() instanceof ServerboundMovePlayerPacket && !sendingOwn)
            event.cancel();
    }

    @Override
    public void onUpdate() {
        teleports.entrySet().removeIf(entry -> System.currentTimeMillis() - entry.getValue().time() > 30000);
    }

    @EventHandler
    public void onMove(@NotNull EventMove event) {
        if (event.isCancelled())
            return;
        if (mode.getValue() != Mode.Rubber && teleportId == 0)
            return;

        event.cancel();
        Vec3 velocity = mc.player.getDeltaMovement();
        event.setX(velocity.x);
        event.setY(velocity.y);
        event.setZ(velocity.z);
        if (phase.getValue() != Phase.Off
                && (phase.getValue() == Phase.Semi
                || mc.level.getBlockCollisions(mc.player, mc.player.getBoundingBox().inflate(-0.0625, -0.0625, -0.0625)).iterator().hasNext())) {
            mc.player.noPhysics = true;
        }
    }

    @EventHandler
    public void onSync(EventSync eventPlayerUpdateWalking) {
        if (timer.getValue() != 1.0)
            ThunderHack.TICK_TIMER = timer.getValue();

        mc.player.setDeltaMovement(0.0, 0.0, 0.0);

        if (mode.getValue() != Mode.Rubber && teleportId == 0) {
            if (getTickCounter(4))
                sendPackets(Vec3.ZERO, false);
            return;
        }

        boolean insideBlock = mc.level.getBlockCollisions(mc.player, mc.player.getBoundingBox().inflate(-0.0625, -0.0625, -0.0625)).iterator().hasNext();
        double upMotion = 0;

        if (mc.options.keyJump.isDown() && (insideBlock || !MovementUtility.isMoving())) {
            if (antiKick.getValue().isEnabled() && !insideBlock)
                upMotion = getTickCounter(mode.is(Mode.Rubber) ? upInterval.getValue() / 2 : upInterval.getValue())
                        ? -upSpeed.getValue() / 2f : upSpeed.getValue();
            else
                upMotion = upSpeed.getValue();
        } else if (mc.options.keyShift.isDown())
            upMotion = -upSpeed.getValue();
        else if (antiKick.getValue().isEnabled() && !insideBlock)
            upMotion = getTickCounter(interval.getValue()) ? -anticKickOffset.getValue() : 0.0;

        if (phase.is(Phase.Full) && insideBlock && MovementUtility.isMoving() && upMotion != 0.0)
            upMotion = mc.options.keyJump.isDown() ? upMotion / 2.5 : upMotion / 1.5;

        double[] motion = MovementUtility.forward(phase.is(Phase.Full) && insideBlock
                ? 0.034444444444444444
                : (double) speed.getValue() * 0.26);

        int factorInt = 1;
        if (mode.getValue() == Mode.Factor && mc.player.tickCount % increaseTicks.getValue() == 0) {
            factorInt = (int) Math.floor(factor.getValue());
            factorTicks++;
            double fraction = factor.getValue() - factorInt;
            if (fraction > 0 && factorTicks > (int) (20D / (fraction * 20D))) {
                factorInt += 1;
                factorTicks = 0;
            }
        }

        for (int i = 1; i <= factorInt; ++i) {
            if (mode.getValue() == Mode.Limit) {
                if (mc.player.tickCount % 2 == 0) {
                    if (flip && upMotion >= 0.0) {
                        flip = false;
                        upMotion = -upSpeed.getValue() / 2f;
                    }
                    mc.player.setDeltaMovement(motion[0] * i, upMotion * i, motion[1] * i);
                    sendPackets(mc.player.getDeltaMovement(), !limit.getValue());
                    continue;
                }
                if (!(upMotion < 0.0))
                    continue;
                flip = true;
                continue;
            }
            mc.player.setDeltaMovement(motion[0] * i, upMotion * i, motion[1] * i);
            sendPackets(mc.player.getDeltaMovement(), !mode.is(Mode.Rubber));
        }
    }

    public enum Mode {
        Fast, Factor, Rubber, Limit
    }

    public enum Phase {
        Full, Off, Semi
    }

    public enum Type {
        Preserve, Up, Down, Bounds
    }

    public record Teleport(double x, double y, double z, long time) {
    }
}
