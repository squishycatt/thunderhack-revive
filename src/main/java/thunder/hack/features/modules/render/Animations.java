package thunder.hack.features.modules.render;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.network.protocol.game.ServerboundSwingPacket;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.HumanoidArm;
import thunder.hack.core.manager.client.ModuleManager;
import thunder.hack.events.impl.PacketEvent;
import thunder.hack.features.modules.combat.Aura;
import thunder.hack.features.modules.Module;
import thunder.hack.setting.Setting;

public class Animations extends Module {
    public Animations() { super("Animations", Category.RENDER); }
    public final Setting<Boolean> slowAnimation = new Setting<>("SlowAnimation", true);
    public final Setting<Integer> duration = new Setting<>("SlowValue", 12, 1, 50);
    public final Setting<Boolean> main = new Setting<>("DisableSwapMain", true);
    public final Setting<Boolean> off = new Setting<>("DisableSwapOff", true);
    private final Setting<Boolean> onlyaura = new Setting<>("OnlyAura", false);
    public final Setting<Mode> mode = new Setting<Mode>("Mode", Mode.Default);
    public boolean flip;

    public enum Mode {
        Normal, Default, One, Two, Three, Four, Five, Six, Seven, Eight, Nine, Ten, Eleven, Twelve, Thirteen, Fourteen
    }

    public boolean shouldAnimate() {
        return isEnabled()
                && (!onlyaura.getValue() || ModuleManager.aura.isEnabled() && Aura.target != null)
                && mode.getValue() != Mode.Normal;
    }

    public boolean shouldChangeAnimationDuration() {
        return isEnabled()
                && (!onlyaura.getValue() || ModuleManager.aura.isEnabled() && Aura.target != null);
    }
    @EventHandler
    public void onPacketSend(PacketEvent.Send e) {
        if (e.getPacket() instanceof ServerboundSwingPacket)
            flip = !flip;
    }
    public void renderSwordAnimation(PoseStack matrices, float f, float swingProgress, float equipProgress, HumanoidArm arm) {
        if (arm == HumanoidArm.LEFT && (mode.getValue() == Mode.Eleven || mode.getValue() == Mode.Ten || mode.getValue() == Mode.Nine || mode.getValue() == Mode.Three || mode.getValue() == Mode.Thirteen || mode.getValue() == Mode.Fourteen)) {
            applyEquipOffset(matrices, arm, equipProgress);
            matrices.translate(-ModuleManager.viewModel.positionMainX.getValue(), ModuleManager.viewModel.positionMainY.getValue(), ModuleManager.viewModel.positionMainZ.getValue());
            applySwingOffset(matrices, arm, swingProgress);
            matrices.translate(ModuleManager.viewModel.positionMainX.getValue(), -ModuleManager.viewModel.positionMainY.getValue(), -ModuleManager.viewModel.positionMainZ.getValue());
            return;
        }


        switch (mode.getValue()) {
            case Default -> {
                applyEquipOffset(matrices, arm, equipProgress);
                translateToViewModelOff(matrices);
                applySwingOffset(matrices, arm, swingProgress);
                translateBacklOff(matrices);
            }
            case One -> {
                float n = -0.4F * Mth.sin(Mth.sqrt(swingProgress) * 3.1415927F);
                applyEquipOffset(matrices, arm, n);
                int i = arm == HumanoidArm.RIGHT ? 1 : -1;
                translateToViewModel(matrices);
                float f1 = Mth.sin(swingProgress * swingProgress * 3.1415927F);
                matrices.mulPose(Axis.YP.rotationDegrees((float) i * (45.0F + f1 * -20.0F)));
                float g = Mth.sin(Mth.sqrt(swingProgress) * 3.1415927F);
                matrices.mulPose(Axis.ZP.rotationDegrees((float) i * g * -20.0F));
                matrices.mulPose(Axis.XP.rotationDegrees(g * 0.0F));
                matrices.mulPose(Axis.YP.rotationDegrees((float) i * -45.0F));
                translateBack(matrices);
            }
            case Two ->
                    applyEquipOffset(matrices, arm, 0.2F * Mth.sin(Mth.sqrt(swingProgress) * 6.2831855F));
            case Three -> {
                float n = -0.4F * Mth.sin(Mth.sqrt(swingProgress) * 3.1415927F);
                float g = Mth.sin(Mth.sqrt(swingProgress) * 3.1415927F);
                applyEquipOffset(matrices, arm, n);
                int i = arm == HumanoidArm.RIGHT ? 1 : -1;
                translateToViewModel(matrices);
                matrices.mulPose(Axis.YP.rotationDegrees((float) i * (45.0F + f * -20.0F)));
                matrices.mulPose(Axis.ZP.rotationDegrees((float) i * g * -70.0F));
                matrices.mulPose(Axis.XP.rotationDegrees(-70f));
                matrices.mulPose(Axis.YP.rotationDegrees((float) i * -45.0F));
                translateBack(matrices);
            }
            case Four -> {
                applyEquipOffset(matrices, arm, 0);
                translateToViewModel(matrices);
                matrices.mulPose(Axis.XP.rotationDegrees(swingProgress > 0 ? -Mth.sin(swingProgress * 13f) * 37f : 0));
                translateBack(matrices);
            }
            case Five -> {
                applyEquipOffset(matrices, arm, 0);
                int i = arm == HumanoidArm.RIGHT ? 1 : -1;
                float g = Mth.sin(Mth.sqrt(swingProgress) * 3.1415927F);
                translateToViewModel(matrices);
                matrices.mulPose(Axis.ZP.rotationDegrees((float) i * g * -20.0F));
                translateBack(matrices);
            }
            case Six -> {
                applyEquipOffset(matrices, arm, equipProgress);
                translateToViewModel(matrices);
                matrices.mulPose(Axis.XP.rotationDegrees(swingProgress * (flip ? 360.0F : -360)));
                translateBack(matrices);
            }
            case Eight -> {
                applyEquipOffset(matrices, arm, equipProgress);
                translateToViewModel(matrices);
                matrices.mulPose(Axis.XP.rotationDegrees(swingProgress * -360));
                translateBack(matrices);
            }
            case Seven -> {
                applyEquipOffset(matrices, arm, equipProgress);
                float a = -Mth.sin(swingProgress * 3f) / 2f + 1f;
                matrices.scale(a, a, a);
            }
            case Nine -> {
                float g = Mth.sin(Mth.sqrt(swingProgress) * 3.1415927F);
                applyEquipOffset(matrices, arm, 0);
                translateToViewModel(matrices);
                matrices.mulPose(Axis.XP.rotationDegrees(50f));
                matrices.mulPose(Axis.YP.rotationDegrees(-30f * (1f - g) - 30f));
                matrices.mulPose(Axis.ZP.rotationDegrees(110f));
                translateBack(matrices);
            }
            case Ten -> {
                float g = Mth.sin(Mth.sqrt(swingProgress) * 3.1415927F);
                matrices.translate(0, 0, 0);
                applyEquipOffset(matrices, arm, 0);
                translateToViewModel(matrices);
                matrices.mulPose(Axis.XP.rotationDegrees(50f));
                matrices.mulPose(Axis.YP.rotationDegrees(-60f * g - 50));
                matrices.mulPose(Axis.ZP.rotationDegrees(110f));
                translateBack(matrices);
            }
            case Eleven -> {
                float g = Mth.sin(Mth.sqrt(swingProgress) * 3.1415927F);
                applyEquipOffset(matrices, arm, 0);
                translateToViewModel(matrices);
                matrices.mulPose(Axis.XP.rotationDegrees(50f));
                matrices.mulPose(Axis.YP.rotationDegrees(-60f));
                matrices.mulPose(Axis.ZP.rotationDegrees(110f + 20f * g));
                translateBack(matrices);
            }
            case Twelve -> {
                float g = Mth.sin(Mth.sqrt(swingProgress) * 3.1415927F);
                applyEquipOffset(matrices, arm, 0);
                matrices.translate(0, 0, -g / 4f);
                translateToViewModel(matrices);
                matrices.mulPose(Axis.XP.rotationDegrees(-120f));
                translateBack(matrices);
            }
            case Thirteen -> {
                float g = Mth.sin(Mth.sqrt(swingProgress) * 3.1415927F);
                applyEquipOffset(matrices, arm, 0);
                translateToViewModel(matrices);
                matrices.mulPose(Axis.XP.rotationDegrees(-Mth.sin(swingProgress * 3f) * 60f));
                matrices.mulPose(Axis.ZP.rotationDegrees(-60f * g));
                translateBack(matrices);
            }
            case Fourteen -> {
                if (swingProgress > 0) {
                    float g = Mth.sin(Mth.sqrt(swingProgress) * (float) Math.PI);
                    matrices.translate(0f, equipProgress * -0.2f + 0.02F, 0.02F);

                    translateToViewModel(matrices);
                    matrices.mulPose(Axis.YP.rotationDegrees(45));
                    matrices.mulPose(Axis.XP.rotationDegrees(g * -85.0F));

                    if (ModuleManager.viewModel.isEnabled())
                        matrices.translate(-0.1F * ModuleManager.viewModel.scaleMain.getValue(), 0.28F * ModuleManager.viewModel.scaleMain.getValue(), 0.2F * ModuleManager.viewModel.scaleMain.getValue());
                    else
                        matrices.translate(-0.1F, 0.28F, 0.2F);

                    matrices.mulPose(Axis.XP.rotationDegrees(-85.0F));
                    translateBack(matrices);
                } else {
                    float n = -0.4f * Mth.sin(Mth.sqrt(swingProgress) * (float) Math.PI);
                    float m = 0.2f * Mth.sin(Mth.sqrt(swingProgress) * ((float) Math.PI * 2));
                    float f1 = -0.2f * Mth.sin(swingProgress * (float) Math.PI);
                    matrices.translate(n, m, f1);
                    applyEquipOffset(matrices, arm, equipProgress);
                    applySwingOffset(matrices, arm, swingProgress);
                }
            }
        }
    }
    private void applySwingOffset(PoseStack matrices, HumanoidArm arm, float swingProgress) {
        int i = arm == HumanoidArm.RIGHT ? 1 : -1;
        float f = Mth.sin(swingProgress * swingProgress * 3.1415927F);
        matrices.mulPose(Axis.YP.rotationDegrees((float) i * (45.0F + f * -20.0F)));
        float g = Mth.sin(Mth.sqrt(swingProgress) * 3.1415927F);
        matrices.mulPose(Axis.ZP.rotationDegrees((float) i * g * -20.0F));
        matrices.mulPose(Axis.XP.rotationDegrees(g * -80.0F));
        matrices.mulPose(Axis.YP.rotationDegrees((float) i * -45.0F));
    }
    private void translateToViewModel(PoseStack matrices) {
        if (ModuleManager.viewModel.isEnabled())
            matrices.translate(ModuleManager.viewModel.positionMainX.getValue(), ModuleManager.viewModel.positionMainY.getValue(), ModuleManager.viewModel.positionMainZ.getValue());
    }

    private void translateToViewModelOff(PoseStack matrices) {
        if (ModuleManager.viewModel.isEnabled())
            matrices.translate(-ModuleManager.viewModel.positionMainX.getValue(), ModuleManager.viewModel.positionMainY.getValue(), ModuleManager.viewModel.positionMainZ.getValue());
    }

    private void translateBack(PoseStack matrices) {
        if (ModuleManager.viewModel.isEnabled())
            matrices.translate(-ModuleManager.viewModel.positionMainX.getValue(), -ModuleManager.viewModel.positionMainY.getValue(), -ModuleManager.viewModel.positionMainZ.getValue());
    }

    private void translateBacklOff(PoseStack matrices) {
        if (ModuleManager.viewModel.isEnabled())
            matrices.translate(ModuleManager.viewModel.positionMainX.getValue(), -ModuleManager.viewModel.positionMainY.getValue(), -ModuleManager.viewModel.positionMainZ.getValue());
    }

    // 26.2 applies the base hand position before swingArm.
    private void applyEquipOffset(PoseStack matrices, HumanoidArm arm, float progress) {
        matrices.translate(0f, -0.6f * progress, 0f);
    }
}
