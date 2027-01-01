package thunder.hack.features.modules.player;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import thunder.hack.features.modules.MeteorModule;
import thunder.hack.setting.Setting;

public class MultiTask extends MeteorModule {
    private final Setting<Boolean> mine = new Setting<>("Mine", true);
    private final Setting<Boolean> attack = new Setting<>("Attack", true);

    private BlockPos breakingBlock;
    private Direction breakingDirection;

    public MultiTask() {
        super("MultiTask", Category.PLAYER, "multitask");
    }

    @Override
    protected void tickNative() {
        if (fullNullCheck() || mc.gameMode == null || !mc.player.isUsingItem() || !mc.options.keyAttack.isDown()) {
            stopBreakingBlock();
            return;
        }

        if (mine.getValue() && mc.hitResult instanceof BlockHitResult crossHair && crossHair.getBlockPos() != null
                && crossHair.getDirection() != null && !mc.level.getBlockState(crossHair.getBlockPos()).isAir()) {
            BlockPos target = crossHair.getBlockPos();
            if (!target.equals(breakingBlock)) {
                stopBreakingBlock();
                if (mc.gameMode.startDestroyBlock(target, crossHair.getDirection())) {
                    breakingBlock = target;
                    breakingDirection = crossHair.getDirection();
                }
            } else {
                breakingDirection = crossHair.getDirection();
            }

            if (breakingBlock != null && !mc.gameMode.continueDestroyBlock(breakingBlock, breakingDirection)) {
                breakingBlock = null;
                breakingDirection = null;
            }
            mc.player.swing(InteractionHand.MAIN_HAND);
            return;
        }

        stopBreakingBlock();
        if (attack.getValue() && mc.hitResult instanceof EntityHitResult ehr && ehr.getEntity() != null
                && mc.player.getAttackStrengthScale(0.5f) > 0.9f) {
            mc.gameMode.attack(mc.player, ehr.getEntity());
            mc.player.swing(InteractionHand.MAIN_HAND);
        }
    }

    private void stopBreakingBlock() {
        if (breakingBlock != null && mc.gameMode != null) mc.gameMode.stopDestroyBlock();
        breakingBlock = null;
        breakingDirection = null;
    }

    @Override
    protected void stopNative() {
        stopBreakingBlock();
    }
}
