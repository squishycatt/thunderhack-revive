package thunder.hack.features.modules.combat;

import meteordevelopment.orbit.EventHandler;
import net.minecraft.ChatFormatting;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.core.BlockPos;
import net.minecraft.network.protocol.game.ServerboundSwingPacket;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;
import thunder.hack.core.Managers;
import thunder.hack.core.manager.client.ModuleManager;
import thunder.hack.events.impl.EventPostSync;
import thunder.hack.events.impl.EventSync;
import thunder.hack.events.impl.EventTick;
import thunder.hack.gui.notification.Notification;
import thunder.hack.features.modules.Module;
import thunder.hack.features.modules.client.HudEditor;
import thunder.hack.setting.Setting;
import thunder.hack.setting.impl.BooleanSettingGroup;
import thunder.hack.setting.impl.ColorSetting;
import thunder.hack.utility.Timer;
import thunder.hack.utility.world.ExplosionUtility;
import thunder.hack.utility.math.MathUtility;
import thunder.hack.utility.player.InteractionUtility;
import thunder.hack.utility.player.InventoryUtility;
import thunder.hack.utility.player.SearchInvResult;
import thunder.hack.utility.render.BlockAnimationUtility;

import java.util.ArrayList;
import java.util.List;

import static thunder.hack.features.modules.client.ClientSettings.isRu;

public class AutoCrystalBase extends Module {
    private final Setting<TargetLogic> targetLogic = new Setting<>("TargetLogic", TargetLogic.Distance);
    private final Setting<Integer> range = new Setting<>("Range", 5, 1, 7);
    private final Setting<Float> minDamageDelta = new Setting<>("MinDamageDelta", 5f, 1f, 20f);
    private final Setting<Integer> placeDelay = new Setting<>("PlaceDelay", 300, 0, 3000);
    private final Setting<Integer> calcDelay = new Setting<>("CalcDelay", 150, 0, 3000);
    private final Setting<InteractionUtility.Interact> interact = new Setting<>("Interact", InteractionUtility.Interact.Strict);
    private final Setting<Boolean> rotate = new Setting<>("Rotate", true);
    private final Setting<Boolean> notification = new Setting<>("Notification", true);
    private final Setting<Boolean> disableNoObby = new Setting<>("DisableNoObby", false);

    private final Setting<BooleanSettingGroup> render = new Setting<>("Render", new BooleanSettingGroup(true));
    private final Setting<BlockAnimationUtility.BlockRenderMode> renderMode = new Setting<>("RenderMode", BlockAnimationUtility.BlockRenderMode.All).addToGroup(render);
    private final Setting<BlockAnimationUtility.BlockAnimationMode> animationMode = new Setting<>("AnimationMode", BlockAnimationUtility.BlockAnimationMode.Fade).addToGroup(render);
    private final Setting<ColorSetting> renderFillColor = new Setting<>("RenderFillColor", new ColorSetting(HudEditor.getColor(0))).addToGroup(render);
    private final Setting<ColorSetting> renderLineColor = new Setting<>("RenderLineColor", new ColorSetting(HudEditor.getColor(0))).addToGroup(render);
    private final Setting<Integer> renderLineWidth = new Setting<>("RenderLineWidth", 2, 1, 5).addToGroup(render);

    private Player target;
    private LocalPlayer planPlayer;
    private ClientLevel planLevel;
    private ObbyData bestData;
    private final Timer placeTimer = new Timer();
    private final Timer calcTimer = new Timer();

    public AutoCrystalBase() {
        super("AutoCrystalBase", Category.COMBAT);
    }

    private void clearPlan() {
        target = null;
        bestData = null;
        planPlayer = null;
        planLevel = null;
    }

    @Override public void onDisable() { clearPlan(); }
    @Override public void onLogout() { clearPlan(); }

    private boolean eligible(Player player) {
        return mc.player != null && mc.level != null && player != null && player != mc.player
                && player.level() == mc.level && player.isAlive() && !player.isRemoved()
                && !player.isSpectator() && !player.isCreative() && !player.isInvulnerable()
                && !Managers.FRIEND.isFriend(player) && mc.player.distanceToSqr(player) < 225;
    }

    @EventHandler
    public void onTick(EventTick e) {
        if (fullNullCheck() || !mc.player.isAlive()) { clearPlan(); return; }
        if (planPlayer != mc.player || planLevel != mc.level) {
            clearPlan();
            planPlayer = mc.player;
            planLevel = mc.level;
        }
        if (!InventoryUtility.findBlockInHotBar(Blocks.OBSIDIAN).found()) {
            clearPlan();
            if (disableNoObby.getValue()) disable(isRu() ? "Нет обсидиана!" : "No obsidian!");
            return;
        }
        if (!ModuleManager.autoCrystal.isEnabled() || ModuleManager.elytraAuraFlying()) {
            clearPlan();
            return;
        }
        Player next = switch (targetLogic.getValue()) {
            case HP -> Managers.COMBAT.getTargetByHealth(15, this::eligible);
            case Distance -> Managers.COMBAT.getNearestTarget(15, this::eligible);
            case FOV -> Managers.COMBAT.getTargetByFOV(15, this::eligible);
        };
        if (next != target) bestData = null;
        target = next;
        // EventTick is dispatched synchronously by Minecraft.tick on the client thread.
        if (target != null && calcTimer.every(calcDelay.getValue()))
            calcPosition(range.getValue(), mc.player.position());
    }

    @EventHandler
    public void onSync(EventSync e) {
        if (!e.isCancelled() && rotate.getValue() && isWorth()) {
            float[] angle = InteractionUtility.calculateAngle(bestData.bhr().getLocation());
            mc.player.setYRot(angle[0]);
            mc.player.setXRot(angle[1]);
        }
    }

    @EventHandler
    public void onPostSync(EventPostSync e) {
        if (e.isCancelled() || !isWorth() || mc.gameMode == null || mc.player.containerMenu != mc.player.inventoryMenu
                || !mc.player.inventoryMenu.getCarried().isEmpty() || !placeTimer.every(placeDelay.getValue())) return;
        ObbyData plan = bestData;
        bestData = null; // consume the snapshot even if a block, friend or target moved
        SearchInvResult obbyResult = InventoryUtility.findBlockInHotBar(Blocks.OBSIDIAN);
        if (!obbyResult.found() || !mc.level.isEmptyBlock(plan.position())) return;
        BlockHitResult hit = InteractionUtility.getPlaceResult(plan.position(), interact.getValue(), false);
        if (hit == null || !hit.getBlockPos().equals(plan.bhr().getBlockPos())
                || hit.getDirection() != plan.bhr().getDirection()) return;
        AutoCrystal.PlaceData live = getPlaceData(plan.position(), target);
        if (live == null || !ModuleManager.autoCrystal.isSafe(live.damage(), live.selfDamage(), live.overrideDamage())
                || !meetsMinimum(live.damage()) || !improves(live.damage())
                || !mc.player.isWithinBlockInteractionRange(hit.getBlockPos(), 0)) return;

        var player = mc.player;
        int previous = player.getInventory().getSelectedSlot();
        try {
            obbyResult.switchTo();
            if (!player.getMainHandItem().is(Blocks.OBSIDIAN.asItem())
                    || !mc.gameMode.useItemOn(player, InteractionHand.MAIN_HAND, hit).consumesAction()) return;
            sendPacket(new ServerboundSwingPacket(InteractionHand.MAIN_HAND));
            if (render.getValue().isEnabled())
                BlockAnimationUtility.renderBlock(plan.position(),
                        renderLineColor.getValue().getColorObject(),
                        renderLineWidth.getValue(),
                        renderFillColor.getValue().getColorObject(),
                        animationMode.getValue(),
                        renderMode.getValue()
                );

            if (notification.getValue()) {
                String content;
                if (isRu())
                    content = "Ставлю на" + ChatFormatting.GRAY + " X:" + plan.position().getX() + " Y:" + plan.position().getY() + " Z:" + plan.position().getZ() + ChatFormatting.WHITE + " урон возрастет на " + ChatFormatting.RED + MathUtility.round2(live.damage() - ModuleManager.autoCrystal.renderDamage);
                else
                    content = "Placing obby on" + ChatFormatting.GRAY + " X:" + plan.position().getX() + " Y:" + plan.position().getY() + " Z:" + plan.position().getZ() + ChatFormatting.WHITE + " damage will increase by " + ChatFormatting.RED + MathUtility.round2(live.damage() - ModuleManager.autoCrystal.renderDamage);
                Managers.NOTIFICATION.publicity("AutoCrystalBase", content, 2, Notification.Type.INFO);
            }

        } finally {
            if (mc.player == player && mc.gameMode != null && player.getInventory().getSelectedSlot() == obbyResult.slot()
                    && previous != obbyResult.slot()) InventoryUtility.switchTo(previous);
        }
    }

    private boolean improves(float damage) {
        return ModuleManager.autoCrystal.renderDamage + minDamageDelta.getValue() < damage;
    }

    private boolean meetsMinimum(float damage) {
        return ModuleManager.autoCrystal.shouldOverrideMinDmg(target, damage) || damage >= ModuleManager.autoCrystal.minDamage.getValue();
    }

    public boolean isWorth() {
        return isEnabled() && !fullNullCheck() && mc.player.isAlive()
                && planPlayer == mc.player && planLevel == mc.level
                && ModuleManager.autoCrystal.isEnabled() && !ModuleManager.elytraAuraFlying()
                && bestData != null && eligible(target) && improves(bestData.damage);
    }

    public void calcPosition(float range, Vec3 center) {
        if (!eligible(target)) {
            bestData = null;
            return;
        }

        List<ObbyData> list = getPossibleBlocks(target, center, range).stream().filter(data -> ModuleManager.autoCrystal.isSafe(data.damage, data.selfDamage, data.overrideDamage)).toList();

        if (list.isEmpty()) {
            bestData = null;
        } else {
            bestData = filterPositions(list);
        }
    }

    private @NotNull List<ObbyData> getPossibleBlocks(Player target, Vec3 center, float range) {
        List<ObbyData> blocks = new ArrayList<>();
        BlockPos playerPos = BlockPos.containing(center);
        for (int x = (int) Math.floor(playerPos.getX() - range); x <= Math.ceil(playerPos.getX() + range); x++) {
            for (int y = (int) Math.floor(playerPos.getY() - range); y <= Math.ceil(playerPos.getY() + range); y++) {
                for (int z = (int) Math.floor(playerPos.getZ() - range); z <= Math.ceil(playerPos.getZ() + range); z++) {
                    BlockPos bp = new BlockPos(x, y, z);
                    if (!mc.level.isEmptyBlock(bp)) continue;
                    BlockHitResult placeResult = InteractionUtility.getPlaceResult(bp, interact.getValue(), false);
                    if (placeResult != null) {
                        AutoCrystal.PlaceData data = getPlaceData(bp, target);
                        if (data != null)
                            blocks.add(new ObbyData(bp, placeResult, data.damage(), data.selfDamage(), data.overrideDamage()));
                    }
                }
            }
        }
        return blocks;
    }

    private ObbyData filterPositions(@NotNull List<ObbyData> clearedList) {
        ObbyData bestData = null;
        float bestVal = 0f;

        for (ObbyData data : clearedList) {
            if (meetsMinimum(data.damage)) {
                if (bestData != null && Math.abs(bestData.damage - data.damage) < 1f) {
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

        return bestData;
    }

    public @Nullable AutoCrystal.PlaceData getPlaceData(BlockPos bp, Player target) {
        if (mc.player == null || mc.level == null) return null;

        if (!mc.level.isEmptyBlock(bp.above()))
            return null;

        if (ModuleManager.autoCrystal.isPositionBlockedByEntity(bp, true)) return null;

        Vec3 crystalVec = new Vec3(0.5f + bp.getX(), 1f + bp.getY(), 0.5f + bp.getZ());

        float damage = target == null ? 10f : ExplosionUtility.getDamageOfGhostBlock(crystalVec, target, bp);
        float selfDamage = ExplosionUtility.getDamageOfGhostBlock(crystalVec, mc.player, bp);
        boolean overrideDamage = ModuleManager.autoCrystal.shouldOverrideMaxSelfDmg(target, damage, selfDamage);

        if (damage < 1.5f || selfDamage > ModuleManager.autoCrystal.maxSelfDamage.getValue() && !overrideDamage) return null;
        if (ModuleManager.autoCrystal.protectFriends.getValue()) {
            for (Player friend : mc.level.players()) {
                if (!friend.isAlive() || friend.isSpectator() || !Managers.FRIEND.isFriend(friend)) continue;
                float friendDamage = ExplosionUtility.getDamageOfGhostBlock(crystalVec, friend, bp);
                // A personal override never authorizes sacrificing a friend.
                if (friendDamage > ModuleManager.autoCrystal.maxSelfDamage.getValue()
                        || friendDamage + 0.5f >= friend.getHealth() + friend.getAbsorptionAmount()) return null;
            }
        }

        BlockHitResult interactResult = ModuleManager.autoCrystal.getInteractResult(bp, crystalVec);
        if (interactResult == null) return null;

        return new AutoCrystal.PlaceData(interactResult, damage, selfDamage, overrideDamage);
    }

    private record ObbyData(BlockPos position, BlockHitResult bhr, float damage, float selfDamage,
                            boolean overrideDamage) {
    }

    private enum TargetLogic {
        Distance, HP, FOV
    }
}
