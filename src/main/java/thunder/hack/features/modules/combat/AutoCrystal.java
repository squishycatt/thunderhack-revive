package thunder.hack.features.modules.combat;

import net.minecraft.tags.ItemTags;

import com.mojang.blaze3d.vertex.PoseStack;
import meteordevelopment.orbit.EventHandler;
import meteordevelopment.orbit.EventPriority;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.protocol.game.ClientboundAddEntityPacket;
import net.minecraft.network.protocol.game.ClientboundExplodePacket;
import net.minecraft.network.protocol.game.ServerboundAttackPacket;
import net.minecraft.network.protocol.game.ServerboundMovePlayerPacket;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.network.protocol.game.ServerboundSwingPacket;
import net.minecraft.network.protocol.game.ServerboundUseItemOnPacket;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.boss.enderdragon.EndCrystal;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.EndCrystalItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.ShovelItem;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import org.lwjgl.glfw.GLFW;
import thunder.hack.core.Managers;
import thunder.hack.core.manager.client.ModuleManager;
import thunder.hack.core.manager.player.CombatManager;
import thunder.hack.core.manager.world.CrystalManager;
import thunder.hack.events.impl.*;
import thunder.hack.features.modules.Module;
import thunder.hack.features.modules.client.HudEditor;
import thunder.hack.setting.Setting;
import thunder.hack.setting.impl.Bind;
import thunder.hack.setting.impl.BooleanSettingGroup;
import thunder.hack.setting.impl.ColorSetting;
import thunder.hack.setting.impl.SettingGroup;
import thunder.hack.utility.TickTimer;
import thunder.hack.utility.Timer;
import thunder.hack.utility.world.ExplosionUtility;
import thunder.hack.utility.math.MathUtility;
import thunder.hack.utility.math.PredictUtility;
import thunder.hack.utility.player.InteractionUtility;
import thunder.hack.utility.player.InventoryUtility;
import thunder.hack.utility.player.PlayerUtility;
import thunder.hack.utility.player.SearchInvResult;
import thunder.hack.utility.render.Render2DEngine;
import thunder.hack.utility.render.Render3DEngine;
import thunder.hack.utility.render.animation.CaptureMark;

import java.awt.*;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

import static net.minecraft.util.Mth.wrapDegrees;

public class AutoCrystal extends Module {

    public enum HvH { Auto, On, Off }

    /*   MAIN   */
    private static final Setting<Pages> page = new Setting<>("Page", Pages.Main);
    public final Setting<HvH> hvh = new Setting<>("6b6tHvH", HvH.Auto, v -> page.is(Pages.Main));
    public final Setting<Integer> leadLimit = new Setting<>("MaxLeadTicks", 3, 0, 6, v -> page.is(Pages.Main) && !hvh.is(HvH.Off));
    private final Setting<Boolean> await = new Setting<>("Await", true, v -> page.is(Pages.Main));
    private final Setting<Timing> timing = new Setting<>("Timing", Timing.NORMAL, v -> page.is(Pages.Main));
    private final Setting<Sequential> sequential = new Setting<>("Sequential", Sequential.Strong, v -> page.is(Pages.Main));
    private final Setting<Rotation> rotate = new Setting<>("Rotate", Rotation.CC, v -> page.is(Pages.Main));
    private final Setting<BooleanSettingGroup> yawStep = new Setting<>("YawStep", new BooleanSettingGroup(false), v -> !rotate.is(Rotation.OFF) && page.is(Pages.Main));
    private final Setting<Float> yawAngle = new Setting<>("YawAngle", 180.0f, 1.0f, 180.0f, v -> !rotate.is(Rotation.OFF) && page.is(Pages.Main)).addToGroup(yawStep);
    private final Setting<CombatManager.TargetBy> targetLogic = new Setting<>("TargetLogic", CombatManager.TargetBy.Distance, v -> page.is(Pages.Main));
    private final Setting<Float> targetRange = new Setting<>("TargetRange", 10.0f, 1.0f, 15f, v -> page.is(Pages.Main));
    private final Setting<Integer> extrapolation = new Setting<>("Extrapolation", 0, 0, 20, v -> page.is(Pages.Main));

    /*   PLACE   */
    private final Setting<Interact> interact = new Setting<>("Interact", Interact.Default, v -> page.is(Pages.Place));
    private final Setting<Boolean> strictCenter = new Setting<>("ССStrict", true, v -> page.is(Pages.Place) && interact.getValue() == Interact.Strict);
    private final Setting<Boolean> rayTraceBypass = new Setting<>("RayTraceBypass", false, v -> page.is(Pages.Place));
    private final Setting<Boolean> oldVer = new Setting<>("1.12", false, v -> page.is(Pages.Place));
    private final Setting<Integer> placeDelay = new Setting<>("PlaceDelay", 0, 0, 20, v -> page.is(Pages.Place));
    private final Setting<Integer> lowPlaceDelay = new Setting<>("LowPlaceDelay", 11, 0, 20, v -> page.is(Pages.Place));
    private final Setting<Float> placeRange = new Setting<>("PlaceRange", 5f, 1.0f, 6f, v -> page.is(Pages.Place));
    private final Setting<Float> placeWallRange = new Setting<>("PlaceWallRange", 3.5f, 0f, 6f, v -> page.is(Pages.Place));

    /*   BREAK   */
    private final Setting<Boolean> inhibit = new Setting<>("Inhibit", true, v -> page.is(Pages.Break));
    private final Setting<Integer> breakDelay = new Setting<>("BreakDelay", 0, 0, 20, v -> page.is(Pages.Break));
    private final Setting<Integer> lowBreakDelay = new Setting<>("LowBreakDelay", 11, 0, 20, v -> page.is(Pages.Break));
    private final Setting<Float> explodeRange = new Setting<>("BreakRange", 5.0f, 1.0f, 6f, v -> page.is(Pages.Break));
    private final Setting<Float> explodeWallRange = new Setting<>("BreakWallRange", 3.5f, 0f, 6f, v -> page.is(Pages.Break));
    private final Setting<Integer> crystalAge = new Setting<>("CrystalAge", 0, 0, 20, v -> page.is(Pages.Break));

    /*   PAUSE   */
    private final Setting<Boolean> mining = new Setting<>("Mining", true, v -> page.is(Pages.Pause));
    private final Setting<Boolean> eating = new Setting<>("Eating", true, v -> page.is(Pages.Pause));
    private final Setting<Boolean> aura = new Setting<>("Aura", false, v -> page.is(Pages.Pause));
    private final Setting<Boolean> pistonAura = new Setting<>("PistonAura", true, v -> page.is(Pages.Pause));
    private final Setting<Boolean> surround = new Setting<>("Surround", true, v -> page.is(Pages.Pause));
    private final Setting<Boolean> middleClick = new Setting<>("MiddleClick", true, v -> page.is(Pages.Pause));
    private final Setting<Boolean> inventory = new Setting<>("Inventory", false, v -> page.is(Pages.Pause));
    private final Setting<Float> pauseHP = new Setting<>("HP", 8.0f, 2.0f, 10f, v -> page.is(Pages.Pause));
    private final Setting<BooleanSettingGroup> switchPause = new Setting<>("SwitchPause", new BooleanSettingGroup(true), v -> page.is(Pages.Pause));
    private final Setting<Integer> switchDelay = new Setting<>("SwitchDelay", 100, 0, 1000, v -> page.is(Pages.Pause)).addToGroup(switchPause);

    /*   DAMAGES   */
    public final Setting<Boolean> assumeBestArmor = new Setting<>("AssumeBestArmor", false, v -> page.is(Pages.Damages));
    public final Setting<Float> minDamage = new Setting<>("MinDamage", 6.0f, 2.0f, 20f, v -> page.is(Pages.Damages));
    public final Setting<Float> maxSelfDamage = new Setting<>("MaxSelfDamage", 10.0f, 2.0f, 20f, v -> page.is(Pages.Damages));
    private final Setting<BooleanSettingGroup> efficiency = new Setting<>("Efficiency", new BooleanSettingGroup(false), v -> page.is(Pages.Damages));
    private final Setting<Float> efficiencyFactor = new Setting<>("EfficiencyFactor", 1.0f, 0.1f, 5f, v -> page.is(Pages.Damages)).addToGroup(efficiency);
    public final Setting<Boolean> protectFriends = new Setting<>("ProtectFriends", true, v -> page.is(Pages.Damages));
    private final Setting<BooleanSettingGroup> overrideSelfDamage = new Setting<>("OverrideSelfDamage", new BooleanSettingGroup(true), v -> page.is(Pages.Damages));
    public final Setting<Boolean> sacrificeTotem = new Setting<>("SacrificeTotem", true, v -> page.is(Pages.Damages)).addToGroup(overrideSelfDamage);
    private final Setting<BooleanSettingGroup> armorBreaker = new Setting<>("ArmorBreaker", new BooleanSettingGroup(true), v -> page.is(Pages.Damages));
    private final Setting<Float> armorScale = new Setting<>("Armor %", 5.0f, 0.0f, 40f, v -> page.is(Pages.Damages)).addToGroup(armorBreaker);
    private final Setting<Float> facePlaceHp = new Setting<>("FacePlaceHp", 5.0f, 0.0f, 20f, v -> page.is(Pages.Damages));
    private final Setting<Bind> facePlaceButton = new Setting<>("FacePlaceBtn", new Bind(GLFW.GLFW_KEY_LEFT_SHIFT, false, false), v -> page.is(Pages.Damages));
    public final Setting<Boolean> ignoreTerrain = new Setting<>("IgnoreTerrain", true, v -> page.is(Pages.Damages));

    /*   SWITCH   */
    private final Setting<Boolean> autoGapple = new Setting<>("AutoGapple", true, v -> page.is(Pages.Switch));
    private final Setting<Switch> autoSwitch = new Setting<>("Switch", Switch.NORMAL, v -> page.is(Pages.Switch));
    private final Setting<Switch> antiWeakness = new Setting<>("AntiWeakness", Switch.SILENT, v -> page.is(Pages.Switch));

    /*   FAILSAFE   */ // Temp
    public final Setting<Boolean> placeFailsafe = new Setting<>("PlaceFailsafe", true, v -> page.is(Pages.FailSafe));
    public final Setting<Boolean> breakFailsafe = new Setting<>("BreakFailsafe", true, v -> page.is(Pages.FailSafe));
    public final Setting<Integer> attempts = new Setting<>("MaxAttempts", 5, 1, 30, v -> page.is(Pages.FailSafe));

    /*    ID Predict    */
    public final Setting<Boolean> idPredict = new Setting<>("IDPredict", false, v -> page.is(Pages.IDPredict));
    public final Setting<Integer> idAttacks = new Setting<>("IDAttacks", 3, 1, 10, v -> page.is(Pages.IDPredict));
    public final Setting<Boolean> idPredictOnlyDuels = new Setting<>("IDPredictOnlyDuels", false, v -> page.is(Pages.IDPredict));

    /*   RENDER   */
    public final Setting<Aura.ESP> targetEsp = new Setting<>("TargetESP", Aura.ESP.ThunderHack, v -> page.is(Pages.Render));
    public final Setting<SettingGroup> espGroup = new Setting<>("ESPSettings", new SettingGroup(false, 0), v -> targetEsp.is(Aura.ESP.ThunderHackV2) && page.is(Pages.Render));
    public final Setting<Integer> espLength = new Setting<>("ESPLength", 14, 1, 40, v -> targetEsp.is(Aura.ESP.ThunderHackV2) && page.is(Pages.Render)).addToGroup(espGroup);
    public final Setting<Integer> espFactor = new Setting<>("ESPFactor", 8, 1, 20, v -> targetEsp.is(Aura.ESP.ThunderHackV2) && page.is(Pages.Render)).addToGroup(espGroup);
    public final Setting<Float> espShaking = new Setting<>("ESPShaking", 1.8f, 1.5f, 10f, v -> targetEsp.is(Aura.ESP.ThunderHackV2) && page.is(Pages.Render)).addToGroup(espGroup);
    public final Setting<Float> espAmplitude = new Setting<>("ESPAmplitude", 3f, 0.1f, 8f, v -> targetEsp.is(Aura.ESP.ThunderHackV2) && page.is(Pages.Render)).addToGroup(espGroup);
    private final Setting<Swing> swingMode = new Setting<>("Swing", Swing.Place, v -> page.is(Pages.Render));
    private final Setting<Boolean> render = new Setting<>("Render", true, v -> page.is(Pages.Render));
    private final Setting<BooleanSettingGroup> renderExtrapolation = new Setting<>("RExtrapolation", new BooleanSettingGroup(false), v -> page.is(Pages.Render));
    private final Setting<ColorSetting> extrapolationColor = new Setting<>("ExtrapolationColor", new ColorSetting(Color.white), v -> page.is(Pages.Render)).addToGroup(renderExtrapolation);
    private final Setting<BooleanSettingGroup> renderInteractVector = new Setting<>("RInteractVector", new BooleanSettingGroup(true), v -> page.is(Pages.Render));
    private final Setting<ColorSetting> interactColor = new Setting<>("InteractColor", new ColorSetting(Color.red), v -> page.is(Pages.Render)).addToGroup(renderInteractVector);
    private final Setting<Render> renderMode = new Setting<>("RenderMode", Render.Fade, v -> page.is(Pages.Render));
    private final Setting<Boolean> rselfDamage = new Setting<>("SelfDamage", true, v -> page.is(Pages.Render));
    private final Setting<Boolean> drawDamage = new Setting<>("RenderDamage", true, v -> page.is(Pages.Render));
    private final Setting<ColorSetting> fillColor = new Setting<>("Block Fill Color", new ColorSetting(HudEditor.getColor(0)), v -> page.is(Pages.Render));
    private final Setting<ColorSetting> lineColor = new Setting<>("Block Line Color", new ColorSetting(HudEditor.getColor(0)), v -> page.is(Pages.Render));
    private final Setting<Integer> lineWidth = new Setting<>("Block Line Width", 2, 1, 10, v -> page.is(Pages.Render));
    private final Setting<Integer> slideDelay = new Setting<>("Slide Delay", 200, 1, 1000, v -> page.is(Pages.Render));
    private final Setting<ColorSetting> textColor = new Setting<>("Text Color", new ColorSetting(Color.WHITE), v -> page.is(Pages.Render));

    /*   INFO   */
    private final Setting<Boolean> targetName = new Setting<>("TargetName", false, v -> page.is(Pages.Info));
    private final Setting<Boolean> currentSide = new Setting<>("CurrentSide", true, v -> page.is(Pages.Info));
    private final Setting<Boolean> speed = new Setting<>("Speed", true, v -> page.is(Pages.Info));
    private final Setting<Boolean> confirmInfo = new Setting<>("ConfirmTime", true, v -> page.is(Pages.Info));
    private final Setting<Boolean> calcInfo = new Setting<>("CalcInfo", false, v -> page.is(Pages.Info));

    public static Player target;
    private PlaceData currentData;
    private BlockHitResult bestPosition;
    private EndCrystal bestCrystal;
    private EndCrystal secondaryCrystal;

    private final TickTimer placeTimer = new TickTimer();
    private final TickTimer breakTimer = new TickTimer();
    private final TickTimer calcTimer = new TickTimer();
    private final TickTimer placeSyncTimer = new TickTimer();
    private final Timer pauseTimer = new Timer();

    private final CrystalManager crystalManager = new CrystalManager();

    public float renderDamage, renderSelfDamage, rotationYaw, rotationPitch;

    private int prevCrystalsAmount, crystalSpeed, invTimer, rotationTicks;

    private boolean rotated, rotating, facePlacing, placedOnSpawn;

    private long confirmTime;
    // Updated by the network packet handler and read by the client thread during ID prediction.
    private volatile long currentId;

    private long calcTime;

    private BlockPos renderPos, prevRenderPos;
    private long renderMultiplier;
    private final Map<BlockPos, Long> renderPositions = new ConcurrentHashMap<>();

    private RotationVec rotationVec;

    public State currentState = State.NoTarget;

    private boolean adaptive;
    private int leadTicks;
    private Vec3 scannedTarget, scannedPlayer;

    public static boolean matches6b6t(String address) {
        if (address == null) return false;
        int port = address.indexOf(':');
        String host = (port < 0 ? address : address.substring(0, port)).toLowerCase(java.util.Locale.ROOT);
        if (host.endsWith(".")) host = host.substring(0, host.length() - 1);
        return host.equals("6b6t.org") || host.endsWith(".6b6t.org");
    }

    private void updateProfile() {
        var server = mc.getConnection() == null ? null : mc.getConnection().getServerData();
        adaptive = hvh.is(HvH.On) || hvh.is(HvH.Auto) && server != null && matches6b6t(server.ip);
        leadTicks = 0;
        if (!adaptive || target == null) return;
        // Don't extrapolate teleports, rubber-banding or stationary opponents.
        double speed = Math.hypot(target.getX() - target.xo, target.getZ() - target.zo);
        if (speed > 0.02 && speed < 1.3)
            leadTicks = Mth.clamp((Managers.SERVER.getPing() + 49) / 100, 0, leadLimit.getValue());
    }

    private boolean pendingPlacement(BlockPos base) {
        if (!adaptive) return false;
        var attempt = crystalManager.getAwaitingPositions().get(base);
        if (attempt == null) return false;
        long wait = Mth.clamp(Managers.SERVER.getPing() + 50, 100, 750);
        return System.currentTimeMillis() - attempt.getTime() < wait;
    }

    public AutoCrystal() {
        super("AutoCrystal", Category.COMBAT);
    }

    @Override
    public void onEnable() {
        resetVars();
    }

    @Override
    public void onDisable() {
        resetVars();
    }

    @Override public void onLogout() {
        resetVars();
    }

    private void clearSelection() {
        scannedTarget = scannedPlayer = null;
        bestCrystal = secondaryCrystal = null;
        currentData = null;
        bestPosition = null;
        rotationVec = null;
        facePlacing = rotating = rotated = placedOnSpawn = false;
        renderDamage = renderSelfDamage = 0;
    }

    private void resetVars() {
        clearSelection();
        adaptive = false;
        leadTicks = 0;
        calcTime = 0;
        crystalSpeed = prevCrystalsAmount = invTimer = 0;
        renderMultiplier = 0;
        confirmTime = 0;
        currentId = 0;
        if (isEnabled() && mc.level != null) {
            for (Entity entity : mc.level.entitiesForRendering())
                currentId = Math.max(currentId, entity.getId());
        }
        renderPositions.clear();
        crystalManager.reset();
        breakTimer.reset();
        placeTimer.reset();
        calcTimer.reset();
        renderPos = null;
        prevRenderPos = null;
        currentState = State.NoTarget;
        target = null;
    }

    @EventHandler
    public void onPlayerUpdate(PlayerUpdateEvent event) {
        if (!rotate.is(Rotation.OFF)) calcRotations();
    }

    @EventHandler
    public void onSync(EventSync e) {
        if (mc.player == null || mc.level == null) return;

        if (ModuleManager.elytraAuraFlying()) {
            clearSelection();
            target = null;
            currentState = State.ExternalPause;
            return;
        }
        Player next = Managers.COMBAT.getTarget(targetRange.getValue(), targetLogic.getValue(),
                player -> !player.isSpectator() && !player.isCreative() && !player.isRemoved() && !player.isInvulnerable());
        if (next != target) clearSelection();
        target = next;
        if (target == null) {
            currentState = State.NoTarget;
            return;
        }

        if (placeTimer.passedTicks(20)) renderDamage = 0f;

        if (mc.player.getOffhandItem().getItem() != Items.END_CRYSTAL && autoGapple.getValue() && mc.options.keyUse.isDown() && mc.player.getMainHandItem().getItem() == Items.END_CRYSTAL)
            InventoryUtility.findItemInHotBar(Items.ENCHANTED_GOLDEN_APPLE).switchTo();

        if (invTimer++ >= 20) {
            crystalSpeed = MathUtility.clamp(prevCrystalsAmount - InventoryUtility.getItemCount(Items.END_CRYSTAL), 0, 255);
            prevCrystalsAmount = InventoryUtility.getItemCount(Items.END_CRYSTAL);
            invTimer = 0;
        }

        if (!rotate.is(Rotation.OFF) && mc.player != null && rotating) {

            boolean hitVisible = bestCrystal == null || PlayerUtility.canSee(bestCrystal.position());
            boolean placeVisible = bestPosition == null || PlayerUtility.canSee(bestPosition.getLocation());

            if (mc.player.tickCount % 5 == 0 && rayTraceBypass.getValue() && (!hitVisible || !placeVisible))
                mc.player.setXRot(-90);
            else mc.player.setXRot(rotationPitch);
            mc.player.setYRot(rotationYaw);
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onTick(EventTick e) {
        if (mc.player == null || mc.level == null) return;

        expireRenderHistory(System.currentTimeMillis());
        crystalManager.update();
        updateProfile();
        if (ModuleManager.elytraAuraFlying() || target == null || !target.isAlive() || target.level() != mc.level
                || Managers.FRIEND.isFriend(target) || mc.player.distanceToSqr(target) > targetRange.getPow2Value()) {
            clearSelection();
            target = null;
            return;
        }
        boolean moved = scannedTarget == null || scannedPlayer == null || target.distanceToSqr(scannedTarget) >= 0.16
                || mc.player.distanceToSqr(scannedPlayer) >= 0.16;
        long interval = adaptive ? Mth.clamp(Managers.SERVER.getPing() / 50, 1, 3) : Managers.SERVER.getPing() / 25L;
        if (!await.getValue() || calcTimer.passedTicks(interval) || (adaptive ? moved : placeTimer.passedTicks(20))) {
            scannedTarget = target.position();
            scannedPlayer = mc.player.position();
            calcPosition(placeRange.getValue(), scannedPlayer);
        }

        getCrystalToExplode();

        if (timing.is(Timing.NORMAL)) doAction();
    }

    @EventHandler
    public void onPostSync(EventPostSync e) {
        if (timing.is(Timing.SEQUENTIAL)) doAction();
    }

    private void doAction() {
        if (target == null || !target.isAlive() || Managers.FRIEND.isFriend(target) || ModuleManager.elytraAuraFlying()) return;
        if (sequential.is(Sequential.Off) || rotate.is(Rotation.MATRIX)) {
            if (bestCrystal != null && breakTimer.passedTicks(facePlacing ? lowBreakDelay.getValue() : breakDelay.getValue()))
                attackCrystal(bestCrystal);
            else if (bestPosition != null && placeTimer.passedTicks(facePlacing ? lowPlaceDelay.getValue() : placeDelay.getValue()) && !placedOnSpawn /*&& placeSyncTimer.passedTicks(3)*/)
                placeCrystal(bestPosition, false, false);
        } else {
            if (bestCrystal != null && breakTimer.passedTicks(facePlacing ? lowBreakDelay.getValue() : breakDelay.getValue()))
                attackCrystal(bestCrystal);
            if (bestPosition != null && placeTimer.passedTicks(facePlacing ? lowPlaceDelay.getValue() : placeDelay.getValue()) && !placedOnSpawn /*&& placeSyncTimer.passedTicks(3)*/)
                placeCrystal(bestPosition, false, false);
        }
        placedOnSpawn = false;
    }

    @Override
    public String getDisplayInfo() {
        StringBuilder info = new StringBuilder();
        if (adaptive) info.append("6b6t | ");

        Direction side = bestPosition == null ? null : bestPosition.getDirection();
        if (side != null) {
            if (targetName.getValue() && target != null) info.append(target.getName().getString()).append(" | ");
            if (speed.getValue()) info.append(crystalSpeed).append(" c/s").append(" | ");
            if (currentSide.getValue()) info.append(side.toString().toUpperCase()).append(" | ");
            if (confirmInfo.getValue()) info.append("c: ").append(confirmTime).append(" | ");
            if (calcInfo.getValue()) info.append("calc: ").append(calcTime).append(" | ");
        }
        return info.length() < 4 ? info.toString() : info.substring(0, info.length() - 3);
    }

    @EventHandler
    public void onCrystalSpawn(@NotNull EventEntitySpawnPost e) {
        if (!(e.getEntity() instanceof EndCrystal cr) || mc.level == null || mc.player == null) return;
        // The entity's feet are one block above the clicked base. Age gates breaking,
        // never the acknowledgement of a successful placement.
        var attempt = crystalManager.confirmSpawn(cr.blockPosition().below());
        if (attempt == null) return;
        confirmTime = System.currentTimeMillis() - attempt.getTime();
        ModuleManager.autoCrystalInfo.onSpawn();
        if (crystalAge.is(0) && target != null && !ModuleManager.elytraAuraFlying()
                && breakTimer.passedTicks(facePlacing ? lowBreakDelay.getValue() : breakDelay.getValue()))
            handleSpawn(cr);
    }

    @EventHandler
    public void onPacketReceive(PacketEvent.Receive e) {
        if (mc.player == null || mc.level == null) return;

        if (e.getPacket() instanceof ClientboundAddEntityPacket spawn && spawn.getId() > currentId)
            currentId = spawn.getId();

        if (e.getPacket() instanceof ClientboundExplodePacket explosion) {
            var world = mc.level;
            mc.execute(() -> {
                if (isEnabled() && mc.level == world) markNearbyCrystals(explosion.center());
            });
        }
    }

    private void markNearbyCrystals(Vec3 center) {
        long now = System.currentTimeMillis();
        for (EndCrystal crystal : mc.level.getEntitiesOfClass(EndCrystal.class, new AABB(center, center).inflate(12))) {
            if (crystal.distanceToSqr(center) <= 144) crystalManager.setDead(crystal.getId(), now);
        }
    }

    @EventHandler
    public void onBlockBreakClient(EventBreakBlock e) {
        if (!ModuleManager.elytraAuraFlying() && target != null && target.distanceToSqr(Vec3.atCenterOf(e.getPos())) <= 4)
            calcPosition(2f, Vec3.atCenterOf(e.getPos()));
    }

    private void handleSpawn(EndCrystal crystal) {
        if (mc.player == null || mc.level == null) return;
        if (tryAttackCrystal(crystal) && sequential.is(Sequential.Strong)
                && placeTimer.passedTicks(facePlacing ? lowPlaceDelay.getValue() : placeDelay.getValue())) {
            calcPosition(placeRange.getValue(), mc.player.position());
            if (bestPosition != null) placeCrystal(bestPosition, false, true);
        }
    }

    public void calcRotations() {
        if (mc.player == null || mc.level == null) {
            rotating = rotated = false;
            return;
        }
        if (!rotate.is(Rotation.OFF) && !shouldPause(bestCrystal == null) && (!rotate.getValue().needSeparate() ? (bestPosition != null || bestCrystal != null) : rotationVec != null) && mc.player != null) {
            if (rotationTicks-- < 0 && rotate.getValue().needSeparate()) {
                rotationVec = null;
                return;
            }

            // Shitty NCP (cc) OK
            // Updated NCP (mio test server, constantiam prob) OK
            // Shitty Matrix (forcemine) OK
            // Grim (mio test server) OK

            Vec3 vec = !rotate.getValue().needSeparate() ? (bestPosition == null ? bestCrystal.position() : rotate.getValue().getVector(bestPosition)) : (rotationVec.hitVec() == null ? rotationVec.vec() : rotate.getValue().getVector(rotationVec.hitVec()));

            float yawDelta = wrapDegrees((float) wrapDegrees(Math.toDegrees(Math.atan2(vec.z - mc.player.getZ(), (vec.x - mc.player.getX()))) - 90) - rotationYaw);
            float pitchDelta = ((float) (-Math.toDegrees(Math.atan2(vec.y - (mc.player.position().y + mc.player.getEyeHeight(mc.player.getPose())), Math.sqrt(Math.pow((vec.x - mc.player.getX()), 2) + Math.pow(vec.z - mc.player.getZ(), 2))))) - rotationPitch);


            float angleToRad = (float) Math.toRadians(27 * (mc.player.tickCount % 30));
            yawDelta = (float) (yawDelta + Math.sin(angleToRad) * 3) + MathUtility.random(-1f, 1f);
            pitchDelta = pitchDelta + MathUtility.random(-0.6f, 0.6f);

            if (yawDelta > 180) yawDelta = yawDelta - 180;

            float yawStepVal = 180f;

            if (yawStep.getValue().isEnabled()) yawStepVal = yawAngle.getValue();

            float clampedYawDelta = Mth.clamp(Mth.abs(yawDelta), -yawStepVal, yawStepVal);
            float clampedPitchDelta = Mth.clamp(pitchDelta, -45, 45);

            rotated = (Mth.abs(yawDelta) <= yawStepVal || !yawStep.getValue().isEnabled())
                    && Mth.abs(pitchDelta) <= 45f;

            float newYaw = rotationYaw + (yawDelta > 0 ? clampedYawDelta : -clampedYawDelta);
            float newPitch = Mth.clamp(rotationPitch + clampedPitchDelta, -90.0F, 90.0F);

            double gcdFix = (Math.pow(mc.options.sensitivity().get() * 0.6 + 0.2, 3.0)) * 1.2;

            rotationYaw = (float) (newYaw - (newYaw - rotationYaw) % gcdFix);
            rotationPitch = (float) (newPitch - (newPitch - rotationPitch) % gcdFix);

            ModuleManager.rotations.fixRotation = rotationYaw;
            rotating = true;
        } else {
            rotationYaw = mc.player.getYRot();
            rotationPitch = mc.player.getXRot();
            rotating = false;
        }
    }

    @Override
    public void onRender3D(PoseStack stack) {
        if (target != null) switch (targetEsp.getValue()) {
            case CelkaPasta -> Render3DEngine.drawOldTargetEsp(stack, target);
            case NurikZapen -> CaptureMark.render(target);
            case ThunderHackV2 ->
                    Render3DEngine.renderGhosts(espLength.getValue(), espFactor.getValue(), espShaking.getValue(), espAmplitude.getValue(), target);
            case ThunderHack -> Render3DEngine.drawTargetEsp(stack, target, ModuleManager.aura.targetEspOptions());
        }

        if (render.getValue()) {
            String dmg = MathUtility.round2(renderDamage) + (rselfDamage.getValue() ? " / " + MathUtility.round2(renderSelfDamage) : "");

            if (renderMode.is(Render.Fade)) {
                renderPositions.forEach((pos, time) -> {
                    if (System.currentTimeMillis() - time < 500) {
                        int alpha = (int) (100f * (1f - ((System.currentTimeMillis() - time) / 500f)));

                        Render3DEngine.FILLED_QUEUE.add(new Render3DEngine.FillAction(new AABB(pos), Render2DEngine.injectAlpha(fillColor.getValue().getColorObject(), alpha)));
                        Render3DEngine.OUTLINE_QUEUE.add(new Render3DEngine.OutlineAction(new AABB(pos), Render2DEngine.injectAlpha(lineColor.getValue().getColorObject(), alpha), lineWidth.getValue()));

                        if (drawDamage.getValue())
                            Render3DEngine.drawTextIn3D(dmg, Vec3.atCenterOf(pos), 0, 0.1, 0, Render2DEngine.applyOpacity(textColor.getValue().getColorObject(), alpha / 100f));
                    }
                });
            } else if (renderMode.getValue() == Render.Slide && renderPos != null) {
                if (prevRenderPos == null) prevRenderPos = renderPos;
                if (renderPositions.isEmpty()) return;
                float mult = MathUtility.clamp((System.currentTimeMillis() - renderMultiplier) / (float) slideDelay.getValue(), 0f, 1f);
                AABB interpolatedBox = Render3DEngine.interpolateBox(new AABB(prevRenderPos), new AABB(renderPos), mult);

                renderBox(dmg, interpolatedBox);
            } else if (renderPos != null) {
                if (renderPositions.isEmpty()) return;

                renderBox(dmg, new AABB(renderPos));
            }
        }

        if (target != null && renderExtrapolation.getValue().isEnabled())
            Render3DEngine.OUTLINE_QUEUE.add(new Render3DEngine.OutlineAction(PredictUtility.predictBox(target, extrapolation.getValue()), extrapolationColor.getValue().getColorObject(), 1f));

        if (target != null && bestPosition != null && renderInteractVector.getValue().isEnabled()) {
            Vec3 vec = bestPosition.getLocation();
            AABB b = new AABB(vec.x() - .05, vec.y() - .05, vec.z() - .05, vec.x() + .05, vec.y() + .05, vec.z() + .05);
            Render3DEngine.OUTLINE_QUEUE.add(new Render3DEngine.OutlineAction(b, interactColor.getValue().getColorObject(), 1f));
            Render3DEngine.FILLED_QUEUE.add(new Render3DEngine.FillAction(b, Render2DEngine.applyOpacity(interactColor.getValue().getColorObject(), 0.6f)));
        }
    }

    private void renderBox(String dmg, AABB box) {
        Render3DEngine.FILLED_QUEUE.add(new Render3DEngine.FillAction(box, fillColor.getValue().getColorObject()));
        Render3DEngine.OUTLINE_QUEUE.add(new Render3DEngine.OutlineAction(box, lineColor.getValue().getColorObject(), lineWidth.getValue()));

        if (drawDamage.getValue())
            Render3DEngine.drawTextIn3D(dmg, box.getCenter(), 0, 0.1, 0, textColor.getValue().getColorObject());
    }

    public boolean shouldPause() {
        return shouldPause(true);
    }

    private boolean shouldPause(boolean placing) {
        if (mc.player == null || mc.level == null || mc.gameMode == null) return true;

        boolean offhand = mc.player.getOffhandItem().getItem() instanceof EndCrystalItem;
        boolean mainHand = mc.player.getMainHandItem().getItem() instanceof EndCrystalItem;

        if (ModuleManager.elytraAuraFlying() || !pauseTimer.passedMs(1000)) {
            currentState = State.ExternalPause;
            return true;
        }

        if (mc.gameMode.isDestroying() && !offhand && mining.getValue()) {
            currentState = State.Mining;
            return true;
        }

        // A successful placement can consume the last crystal before its spawn arrives.
        if (placing && !offhand && !mainHand) {
            boolean available = switch (autoSwitch.getValue()) {
                case NONE -> false;
                case INVENTORY -> mc.player.containerMenu == mc.player.inventoryMenu
                        && mc.player.inventoryMenu.getCarried().isEmpty()
                        && InventoryUtility.findItemInInventory(Items.END_CRYSTAL).found();
                case SILENT, NORMAL -> InventoryUtility.findItemInHotBar(Items.END_CRYSTAL).found();
            };
            if (!available) {
                currentState = State.NoCrystalls;
                return true;
            }
        }

        if (mc.player.isUsingItem() && eating.getValue()) {
            currentState = State.Eating;
            return true;
        }

        if (rotationMarkedDirty()) {
            currentState = State.ExternalPause;
            return true;
        }

        if (mc.player.getHealth() + mc.player.getAbsorptionAmount() < pauseHP.getValue()) {
            currentState = State.LowHP;
            return true;
        }

        if (!offhand && autoGapple.getValue() && mc.options.keyUse.isDown() && mc.player.getMainHandItem().getItem() == Items.ENCHANTED_GOLDEN_APPLE) {
            currentState = State.Eating;
            return true;
        }

        boolean silentWeakness = antiWeakness.getValue() == Switch.SILENT || antiWeakness.getValue() == Switch.INVENTORY;

        boolean silent = autoSwitch.getValue() == Switch.SILENT || autoSwitch.getValue() == Switch.INVENTORY;

        boolean switchPause1 = switchPause.getValue().isEnabled() && !Managers.PLAYER.switchTimer.passedMs(switchDelay.getValue()) && !silent && !silentWeakness;

        if (!switchPause1) currentState = State.Active;

        return switchPause1;
    }

    public boolean rotationMarkedDirty() {
        if (ModuleManager.surround.isEnabled() && !ModuleManager.surround.inactivityTimer.passedMs(500) && surround.getValue())
            return true;

        if (ModuleManager.middleClick.isEnabled() && mc.options.keyPickItem.isDown() && middleClick.getValue())
            return true;
        if (inventory.getValue() && Managers.PLAYER.inInventory) return true;

        if (ModuleManager.autoTrap.isEnabled() && !ModuleManager.surround.inactivityTimer.passedMs(500)) return true;

        if (ModuleManager.blocker.isEnabled() && !ModuleManager.surround.inactivityTimer.passedMs(500)) return true;

        if (ModuleManager.holeFill.isEnabled() && !HoleFill.inactivityTimer.passedMs(500)) return true;

        if (ModuleManager.aura.isEnabled() && Aura.target != null && aura.getValue()) return true;

        return ModuleManager.pistonAura.isEnabled() && pistonAura.getValue();
    }

    public void attackCrystal(EndCrystal crystal) {
        tryAttackCrystal(crystal);
    }

    private boolean tryAttackCrystal(EndCrystal crystal) {
        if (crystal == null || shouldPause(false) || !canAttackCrystal(crystal)) return false;

        MobEffectInstance weaknessEffect = mc.player.getEffect(MobEffects.WEAKNESS);
        MobEffectInstance strengthEffect = mc.player.getEffect(MobEffects.STRENGTH);
        int prevSlot = -1;
        if (!antiWeakness.is(Switch.NONE) && weaknessEffect != null
                && (strengthEffect == null || strengthEffect.getAmplifier() < weaknessEffect.getAmplifier())) {
            var tool = InventoryUtility.findInInventory(stack -> stack.is(ItemTags.SWORDS) || stack.is(ItemTags.PICKAXES)
                    || stack.getItem() instanceof AxeItem || stack.getItem() instanceof ShovelItem);
            prevSlot = switchTo(InventoryUtility.getAntiWeaknessItem(), tool, antiWeakness);
            if (prevSlot == -1) return false;
        }
        try {
            sendPacket(new ServerboundAttackPacket(crystal.getId()));
            swingHand(false, true);
        } finally {
            restoreSlot(prevSlot, antiWeakness.getValue());
        }

        if (rotate.getValue().needSeparate() && !Managers.PLAYER.checkRtx(rotationYaw, rotationPitch, explodeRange.getValue(), explodeWallRange.getValue(), crystal))
            rotationVec = new RotationVec(crystal.getBoundingBox().getCenter(), null, false);

        breakTimer.reset();

        crystalManager.onAttack(crystal);

        rotationTicks = 10;

        markNearbyCrystals(crystal.position());

        return true;
    }

    private boolean canAttackCrystal(EndCrystal crystal) {
        CrystalData data = evaluateCrystal(crystal);
        return data != null && (data.damage >= minDamage.getValue() || shouldOverrideMinDmg(data.damage));
    }

    private @Nullable CrystalData evaluateCrystal(EndCrystal crystal) {
        if (target == null || target.level() != mc.level || !target.isAlive() || Managers.FRIEND.isFriend(target)
                || crystal.level() != mc.level || !crystal.isAlive() || crystal.tickCount < crystalAge.getValue()
                || crystalManager.isBlocked(crystal.getId()) || inhibit.getValue() && crystalManager.isDead(crystal.getId())) return null;
        double distance = PlayerUtility.squaredDistanceFromEyes(crystal.getBoundingBox().getCenter());
        if (distance > Math.max(explodeRange.getPow2Value(), explodeWallRange.getPow2Value())
                || distance > (InteractionUtility.canSee(crystal) ? explodeRange.getPow2Value() : explodeWallRange.getPow2Value())) return null;
        float damage = ExplosionUtility.getAutoCrystalDamage(crystal.position(), target, getPredictTicks(), false);
        if (damage < 1.5f) return null;
        float self = ExplosionUtility.getSelfExplosionDamage(crystal.position(), getSelfPredictTicks(), false);
        boolean override = shouldOverrideMaxSelfDmg(damage, self);
        if ((!override && self > maxSelfDamage.getValue()) || !isSafe(damage, self, override)
                || unsafeForFriends(crystal.position())) return null;
        return new CrystalData(crystal, damage, self, override);
    }

    // A personal totem sacrifice never grants permission to sacrifice a friend.
    private boolean unsafeForFriends(Vec3 center) {
        if (!protectFriends.getValue()) return false;
        for (Player friend : mc.level.players()) {
            if (!friend.isAlive() || friend.isSpectator() || !Managers.FRIEND.isFriend(friend)) continue;
            float damage = ExplosionUtility.getAutoCrystalDamage(center, friend, getPredictTicks(), false);
            if (damage > maxSelfDamage.getValue() || damage + 0.5f >= friend.getHealth() + friend.getAbsorptionAmount()) return true;
        }
        return false;
    }

    private int switchTo(SearchInvResult result, SearchInvResult resultInv, @NotNull Setting<Switch> switchMode) {
        if (mc.player == null || mc.level == null || mc.gameMode == null) return -1;

        int prevSlot = mc.player.getInventory().getSelectedSlot();

        if (switchMode.is(Switch.INVENTORY)) {
            if (!resultInv.found() || mc.player.containerMenu != mc.player.inventoryMenu
                    || !mc.player.inventoryMenu.getCarried().isEmpty()) return -1;
            clickSlot(resultInv.slot(), prevSlot, ContainerInput.SWAP);
            return resultInv.slot();
        }
        if (!result.found() || !result.isInHotBar()) return -1;
        if (switchMode.is(Switch.NORMAL)) result.switchTo();
        else if (switchMode.is(Switch.SILENT)) result.switchToSilent();
        return prevSlot;
    }

    public void placeCrystal(BlockHitResult bhr, boolean packetRotate, boolean onSpawn) {
        if (shouldPause() || mc.player == null || bhr == null) return;
        BlockPos base = bhr.getBlockPos();
        if (pendingPlacement(base) || !validBase(base) || unsafeForFriends(Vec3.atBottomCenterOf(base.above()))) return;
        int prevSlot = -1;

        boolean offhand = mc.player.getOffhandItem().getItem() instanceof EndCrystalItem;
        boolean holdingCrystal = mc.player.getMainHandItem().getItem() instanceof EndCrystalItem || offhand;

        if (!rotate.is(Rotation.OFF)) {
            rotationVec = new RotationVec(bhr.getLocation(), bhr, true);
            if (packetRotate) {
                float[] angle = InteractionUtility.calculateAngle(bhr.getLocation());
                sendPacket(new ServerboundMovePlayerPacket.PosRot(mc.player.getX(), mc.player.getY(), mc.player.getZ(), angle[0], angle[1], mc.player.onGround(), mc.player.horizontalCollision));
            } else if (!rotate.getValue().needSeparate()
                    && (!rotated || !Managers.PLAYER.isLookingAtBox(rotationYaw, rotationPitch, bhr.getBlockPos()))) {
                return;
            }
        }


        if (isPositionBlockedByEntity(bhr.getBlockPos(), false)) return;

        if (!holdingCrystal) {
            if (autoSwitch.is(Switch.NONE)) return;
            prevSlot = switchTo(InventoryUtility.findItemInHotBar(Items.END_CRYSTAL),
                    InventoryUtility.findItemInInventory(Items.END_CRYSTAL), autoSwitch);
            if (prevSlot < 0) return;
        }
        try {
            if (!offhand && !autoSwitch.is(Switch.SILENT) && !mc.player.getMainHandItem().is(Items.END_CRYSTAL)) return;
            sendSequencedPacket(id -> new ServerboundUseItemOnPacket(offhand ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND, bhr, id));
            swingHand(offhand, false);
        } finally {
            restoreSlot(prevSlot, autoSwitch.getValue());
        }

        if (breakTimer.passedTicks(breakDelay.getValue()) && idPredict.getValue()
                && (!idPredictOnlyDuels.getValue() || mc.level.getWorldBorder().getSize() == 100))
            predictAttack();


        placeTimer.reset();
        rotationTicks = 10;

        crystalManager.addAwaitingPos(bhr.getBlockPos());
        recordRenderPosition(bhr.getBlockPos(), System.currentTimeMillis());

        if (onSpawn) {
            placedOnSpawn = true;
            placeSyncTimer.reset();
        }
    }

    private void recordRenderPosition(BlockPos pos, long now) {
        if (!render.getValue()) return;
        if (!pos.equals(renderPos)) {
            renderMultiplier = now;
            prevRenderPos = renderPos;
            renderPos = pos;
        }
        renderPositions.put(pos, now);
    }

    private void expireRenderHistory(long now) {
        if (!render.getValue()) renderPositions.clear();
        else renderPositions.values().removeIf(time -> now - time > 500);
        if (renderPositions.isEmpty()) renderPos = prevRenderPos = null;
    }

    private void restoreSlot(int slot, Switch mode) {
        if (slot < 0 || mc.player == null || mc.gameMode == null) return;
        if (mode == Switch.SILENT) sendPacket(new ServerboundSetCarriedItemPacket(slot));
        if (mode == Switch.INVENTORY && mc.player.containerMenu == mc.player.inventoryMenu)
            clickSlot(slot, mc.player.getInventory().getSelectedSlot(), ContainerInput.SWAP);
    }

    public void calcPosition(float range, Vec3 center) {
        if (mc.player == null || mc.level == null) return;
        long currentTime = System.currentTimeMillis();
        calcTimer.reset();

        if (target == null) {
            renderPos = null;
            prevRenderPos = null;
            bestPosition = null;
            currentData = null;
            return;
        }

        List<PlaceData> list = getPossibleBlocks(target, center, range).stream().filter(data -> isSafe(data.damage, data.selfDamage, data.overrideDamage)).toList();
        bestPosition = list.isEmpty() ? null : filterPositions(list);
        if (bestPosition == null) {
            renderDamage = renderSelfDamage = 0;
            currentData = null;
            facePlacing = false;
        }
        calcTime = System.currentTimeMillis() - currentTime;
    }

    private @NotNull List<PlaceData> getPossibleBlocks(Player target, Vec3 center, float range) {
        List<PlaceData> blocks = new ArrayList<>();
        BlockPos playerPos = BlockPos.containing(center);
        Vec3 predictedPlayerPos = PredictUtility.predictPosition(mc.player, getSelfPredictTicks());
        int r = (int) Math.ceil(range);
        BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();

        for (int x = playerPos.getX() - r; x <= playerPos.getX() + r; x++) {
            for (int y = playerPos.getY() - r; y <= playerPos.getY() + r; y++) {
                for (int z = playerPos.getZ() - r; z <= playerPos.getZ() + r; z++) {
                    cursor.set(x, y, z);
                    Block block = mc.level.getBlockState(cursor).getBlock();
                    if (block != Blocks.OBSIDIAN && block != Blocks.BEDROCK) continue;
                    PlaceData data = getPlaceData(cursor.immutable(), target, predictedPlayerPos);
                    if (data != null) blocks.add(data);
                }
            }
        }

        return blocks;
    }

    private @NotNull List<CrystalData> getPossibleCrystals() {
        List<CrystalData> crystals = new ArrayList<>();
        double radius = Math.max(explodeRange.getValue(), explodeWallRange.getValue());
        for (EndCrystal crystal : mc.level.getEntitiesOfClass(EndCrystal.class, mc.player.getBoundingBox().inflate(radius))) {
            CrystalData data = evaluateCrystal(crystal);
            if (data != null) crystals.add(data);
        }
        return crystals;
    }

    public void getCrystalToExplode() {
        if (target == null) {
            bestCrystal = null;
            return;
        }

        if (secondaryCrystal != null) {
            EndCrystal candidate = secondaryCrystal;
            secondaryCrystal = null;
            if (canAttackCrystal(candidate)) {
                bestCrystal = candidate;
                return;
            }
        }

        List<CrystalData> list = getPossibleCrystals();
        bestCrystal = list.isEmpty() ? null : filterCrystals(list);
    }

    public boolean isSafe(float damage, float selfDamage, boolean overrideDamage) {
        if (mc.player == null || mc.level == null) return false;

        if (overrideDamage) return true;

        if (selfDamage + 0.5 > mc.player.getHealth() + mc.player.getAbsorptionAmount())
            return false;

        if (efficiency.getValue().isEnabled())
            return damage / selfDamage >= efficiencyFactor.getValue();

        return true;
    }

    private @Nullable BlockHitResult filterPositions(@NotNull List<PlaceData> clearedList) {
        PlaceData bestData = null;
        float bestVal = 0f;

        for (PlaceData data : clearedList) {
            if ((shouldOverrideMinDmg(data.damage) || data.damage >= minDamage.getValue())) {

                if (bestData != null && data.overrideDamage && target.getAbsorptionAmount() + target.getHealth() < bestData.damage && bestData.selfDamage < data.selfDamage)
                    continue;

                boolean shouldStopOverride = bestData != null && bestData.overrideDamage && data.damage > target.getHealth() + target.getAbsorptionAmount() && data.selfDamage < bestData.selfDamage;

                float safetyComparatorDelta = shouldStopOverride ? 10f : 1f;

                if (bestData != null && Math.abs(bestData.damage - data.damage) < safetyComparatorDelta && Math.abs(bestData.selfDamage - data.selfDamage) > 1f) {
                    if (bestData.selfDamage >= data.selfDamage) {
                        bestData = data;
                        bestVal = data.damage;
                    }
                } else {
                    if (bestVal < data.damage) {
                        bestData = data;
                        bestVal = data.damage;
                    }
                }
            }
        }

        if (bestData == null) return null;
        facePlacing = bestData.damage < minDamage.getValue();
        renderDamage = bestData.damage;
        renderSelfDamage = bestData.selfDamage;
        currentData = bestData;
        return bestData.bhr;
    }

    private @Nullable EndCrystal filterCrystals(@NotNull List<CrystalData> clearedList) {
        CrystalData bestData = null;
        float bestVal = 0f;
        for (CrystalData data : clearedList) {
            if ((shouldOverrideMinDmg(data.damage) || data.damage >= minDamage.getValue())) {
                if (bestData != null && data.overrideDamage && target.getAbsorptionAmount() + target.getHealth() < bestData.damage && bestData.selfDamage < data.selfDamage)
                    continue;

                boolean shouldStopOverride = bestData != null && bestData.overrideDamage && data.damage > target.getHealth() + target.getAbsorptionAmount() && data.selfDamage < bestData.selfDamage;

                float safetyComparatorDelta = shouldStopOverride ? 10f : 1f;

                if (bestData != null && Math.abs(bestData.damage - data.damage) < safetyComparatorDelta && Math.abs(bestData.selfDamage - data.selfDamage) > 1f) {
                    if (bestData.selfDamage >= data.selfDamage) {
                        bestData = data;
                        bestVal = data.damage;
                    }
                } else {
                    if (bestVal < data.damage) {
                        bestData = data;
                        bestVal = data.damage;
                    }
                }
            }
        }

        if (bestData == null) return null;
        renderDamage = bestData.damage();
        renderSelfDamage = bestData.selfDamage();
        return bestData.crystal;
    }

    private boolean validBase(BlockPos bp) {
        Block base = mc.level.getBlockState(bp).getBlock();
        return (base == Blocks.OBSIDIAN || base == Blocks.BEDROCK) && mc.level.isEmptyBlock(bp.above())
                && (!oldVer.getValue() || mc.level.isEmptyBlock(bp.above(2)));
    }

    public @Nullable PlaceData getPlaceData(BlockPos bp, Player target, Vec3 predictedPlayerPos) {
        if (mc.player == null || mc.level == null || !validBase(bp) || crystalManager.isPositionBlocked(bp)) return null;
        if (pendingPlacement(bp)) return null;
        if (target != null && target.distanceToSqr(Vec3.atBottomCenterOf(bp.above())) > 144) return null;
        if (!predictCrystalSpawn(bp, predictedPlayerPos)) return null;
        if (isPositionBlockedByEntity(bp, true)) return null;

        Vec3 crystalVec = new Vec3(0.5f + bp.getX(), 1f + bp.getY(), 0.5f + bp.getZ());

        float damage = target == null ? 10f : ExplosionUtility.getAutoCrystalDamage(crystalVec, target, getPredictTicks(), false);
        if (damage < 1.5f) return null;
        float selfDamage = ExplosionUtility.getSelfExplosionDamage(crystalVec, getSelfPredictTicks(), false);
        boolean overrideDamage = shouldOverrideMaxSelfDmg(damage, selfDamage);

        if (selfDamage > maxSelfDamage.getValue() && !overrideDamage || unsafeForFriends(crystalVec)) return null;

        BlockHitResult interactResult = getInteractResult(bp, crystalVec);
        if (interactResult == null) return null;

        return new PlaceData(interactResult, damage, selfDamage, overrideDamage);
    }

    public boolean predictCrystalSpawn(BlockPos bp, Vec3 predictedPlayerPos) {
        Vec3 predictedPos = Vec3.atCenterOf(bp).add(0, 1.5f, 0);

        float distance = (float) predictedPlayerPos.add(0, mc.player.getEyeHeight(mc.player.getPose()), 0).distanceToSqr(predictedPos);

        if (distance > Math.max(explodeRange.getPow2Value(), explodeWallRange.getPow2Value())) return false;
        if (InteractionUtility.canSee(predictedPos)) return distance <= explodeRange.getPow2Value();
        else return distance <= explodeWallRange.getPow2Value();
    }

    public BlockHitResult getInteractResult(BlockPos bp, Vec3 crystalVec) {
        BlockHitResult interactResult = null;
        switch (interact.getValue()) {
            case Default -> interactResult = getDefaultInteract(crystalVec, bp);
            case Strict -> interactResult = getStrictInteract(bp);
        }
        return interactResult;
    }

    public boolean isPositionBlockedByEntity(@NotNull BlockPos base, boolean calcPhase) {
        if (mc.player == null || mc.level == null) return false;

        AABB box = new AABB(base.above());

        if (!(mc.getConnection() != null && mc.getConnection().getServerData() != null
                && mc.getConnection().getServerData().ip != null
                && mc.getConnection().getServerData().ip.contains("crystalpvp.cc")))
            box = box.inflate(0, 1f, 0);

        for (Entity ent : mc.level.getEntities((Entity) null, box)) {
            if (ent == null) continue;

            if (ent.getBoundingBox().intersects(box)) {

                if (ent instanceof ExperienceOrb) continue;

                if (ModuleManager.speedMine.isBlockDrop(ent)) continue;

                if (ent instanceof EndCrystal cr) {
                    if (crystalManager.isDead(cr.getId())) continue;

                    if (crystalManager.isBlocked(cr.getId())) return true;

                    if (calcPhase) {
                        if (canAttackCrystal(cr)) continue;

                    } else {
                        if (cr.position().distanceToSqr(box.getCenter()) > 0.3) {
                            secondaryCrystal = cr;
                            debug("secondary crystal created");
                        }
                    }
                }

                return true;
            }
        }
        return false;
    }

    public boolean isPositionBlockedByCrystal(@NotNull BlockPos base) {
        AABB box = new AABB(base.above());
        return !mc.level.getEntitiesOfClass(EndCrystal.class, box).isEmpty();
    }

    public boolean shouldOverrideMaxSelfDmg(float damage, float selfDamage) {
        return shouldOverrideMaxSelfDmg(target, damage, selfDamage);
    }

    boolean shouldOverrideMaxSelfDmg(Player target, float damage, float selfDamage) {
        if (overrideSelfDamage.getValue().isEnabled() && target != null) {
            if (mc.player == null || mc.level == null) return false;

            boolean targetSafe = (target.getOffhandItem().getItem() == Items.TOTEM_OF_UNDYING || target.getMainHandItem().getItem() == Items.TOTEM_OF_UNDYING);

            boolean playerSafe = (mc.player.getOffhandItem().getItem() == Items.TOTEM_OF_UNDYING || mc.player.getMainHandItem().getItem() == Items.TOTEM_OF_UNDYING);

            float targetHp = target.getHealth() + target.getAbsorptionAmount();

            float playerHp = mc.player.getHealth() + mc.player.getAbsorptionAmount();

            boolean canPop = damage > targetHp && targetSafe;

            boolean canKill = damage > targetHp && !targetSafe;

            boolean canPopSelf = selfDamage >= playerHp && playerSafe;

            boolean canKillSelf = selfDamage >= playerHp && !playerSafe;

            if (canPopSelf && canKill && sacrificeTotem.getValue()) return true;

            return selfDamage > maxSelfDamage.getValue() && (canPop || canKill) && !canKillSelf && !canPopSelf;
        }
        return false;
    }

    public boolean shouldOverrideMinDmg(float damage) {
        return shouldOverrideMinDmg(target, damage);
    }

    boolean shouldOverrideMinDmg(Player target, float damage) {
        if (target == null)
            return false;

        if (isKeyPressed(facePlaceButton))
            return true;

        if ((target.getHealth() + target.getAbsorptionAmount()) - damage < 0)
            return true;

        if (armorBreaker.getValue().isEnabled())
            for (ItemStack armor : InventoryUtility.armor(target))
                if (armor != null && !armor.getItem().equals(Items.AIR) && ((armor.getMaxDamage() - armor.getDamageValue()) / (float) armor.getMaxDamage()) * 100 < armorScale.getValue())
                    return true;

        return target.getHealth() + target.getAbsorptionAmount() <= facePlaceHp.getValue();
    }

    private @Nullable BlockHitResult getDefaultInteract(Vec3 crystalVector, BlockPos bp) {
        if (mc.player == null || mc.level == null) return null;

        if (PlayerUtility.squaredDistanceFromEyes(crystalVector) > placeRange.getPow2Value()) return null;

        BlockHitResult wallCheck = mc.level.clip(new ClipContext(InteractionUtility.getEyesPos(mc.player), crystalVector, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, mc.player));

        if (wallCheck != null && wallCheck.getType() == HitResult.Type.BLOCK && !wallCheck.getBlockPos().equals(bp))
            if (PlayerUtility.squaredDistanceFromEyes(crystalVector) > placeWallRange.getPow2Value()) return null;

        return new BlockHitResult(crystalVector, mc.level.isInWorldBounds(bp.above()) ? Direction.UP : Direction.DOWN, bp, false);
    }

    public @Nullable BlockHitResult getStrictInteract(@NotNull BlockPos bp) {
        if (mc.player == null || mc.level == null) return null;

        float bestDistance = Float.MAX_VALUE;
        Direction bestDirection = null;

        float upPoint = strictCenter.getValue() ? (float) Vec3.atCenterOf(bp).y() : bp.above().getY();

        if (mc.player.getEyePosition().y() > upPoint) {
            bestDirection = Direction.UP;
        } else if (mc.player.getEyePosition().y() < bp.getY() && mc.level.isEmptyBlock(bp.below())) {
            bestDirection = Direction.DOWN;
        } else {
            for (Direction dir : InteractionUtility.getStrictBlockDirections(bp)) {
                if (dir == Direction.UP || dir == Direction.DOWN) continue;

                Vec3 directionVec = new Vec3(bp.getX() + 0.5 + dir.getUnitVec3i().getX() * 0.5, bp.getY() + 0.99, bp.getZ() + 0.5 + dir.getUnitVec3i().getZ() * 0.5);

                if (!mc.level.getBlockState(bp.relative(dir)).canBeReplaced()) continue;

                float distance = PlayerUtility.squaredDistanceFromEyes(directionVec);
                if (bestDistance > distance) {
                    bestDirection = dir;
                    bestDistance = distance;
                }
            }
        }

        if (bestDirection == null) return null;

        Vec3 vec = InteractionUtility.getVisibleDirectionPoint(bestDirection, bp, placeWallRange.getValue(), placeRange.getValue());

        if (vec == null) return null;

        return new BlockHitResult(vec, bestDirection, bp, false);
    }

    private void swingHand(boolean offHand, boolean attack) {
        switch (swingMode.getValue()) {
            case Both -> mc.player.swing(offHand ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
            case Break -> {
                if (attack) mc.player.swing(InteractionHand.MAIN_HAND);
                else sendPacket(new ServerboundSwingPacket(InteractionHand.MAIN_HAND));

            }
            case Place -> {
                if (!attack) mc.player.swing(offHand ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND);
                else sendPacket(new ServerboundSwingPacket(offHand ? InteractionHand.OFF_HAND : InteractionHand.MAIN_HAND));
            }
        }
    }

    private void predictAttack() {
        for (int i = 1; i <= idAttacks.getValue(); i++) {
            int predictedId = (int) (currentId + i);
            Entity entity = mc.level.getEntity(predictedId);
            if (entity == null || entity instanceof EndCrystal) {
                sendPacket(new ServerboundAttackPacket(predictedId));
                sendPacket(new ServerboundSwingPacket(InteractionHand.MAIN_HAND));
            }
        }
    }

    public PlaceData getCurrentData() {
        return currentData;
    }

    public long getCalcTime() {
        return calcTime;
    }

    public void pause() {
        pauseTimer.reset();
    }

    private int getPredictTicks() {
        return Math.max(extrapolation.getValue(), leadTicks);
    }

    private int getSelfPredictTicks() {
        // * 1.5 because after the calculation we will receive a response from the server in the form of a crystal appearing via ping,
        // and then our attack will reach the server via ping / 2

        return Mth.clamp((int) Math.ceil(Managers.SERVER.getPing() * 1.5 / 50), 0, 20);
    }

    public String getPauseState() {
        return currentState.name();
    }

    public record PlaceData(BlockHitResult bhr, float damage, float selfDamage, boolean overrideDamage) {
    }

    private record CrystalData(EndCrystal crystal, float damage, float selfDamage, boolean overrideDamage) {
    }

    private record RotationVec(Vec3 vec, BlockHitResult hitVec, boolean place) {
    }

    private enum Pages {
        Main, Place, Break, Damages, Pause, Render, Switch, FailSafe, Info, IDPredict
    }

    private enum Switch {
        NONE, NORMAL, SILENT, INVENTORY
    }

    private enum Timing {
        NORMAL, SEQUENTIAL
    }

    private enum Interact {
        Default, Strict
    }

    public enum Sequential {
        Off, Strict, Strong
    }

    public enum Render {
        Fade, Slide, Default
    }

    public enum State {
        Active, Eating, LowHP, NoTarget, NoCrystalls, ExternalPause, Mining
    }

    public enum Rotation {
        OFF(false, false), CC(false, true), NCP(false, false), GRIM(false, true), MATRIX(true, true);

        final boolean needSeparate;
        final boolean vecMod;

        Rotation(boolean needSeparate, boolean vecMod) {
            this.needSeparate = needSeparate;
            this.vecMod = vecMod;
        }

        public Vec3 getVector(BlockHitResult vec) {
            return vecMod ? Vec3.atCenterOf(vec.getBlockPos()).add(0, 0.475, 0) : vec.getLocation();
        }

        public boolean needSeparate() {
            return needSeparate;
        }
    }

    public enum Swing {
        Both, Place, Break, ServerSide
    }
}
