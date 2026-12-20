package thunder.hack.features.modules.render;

import net.fabricmc.fabric.api.client.rendering.v1.level.LevelExtractionEvents;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import thunder.hack.features.modules.Module;
import thunder.hack.setting.Setting;
import thunder.hack.setting.impl.BooleanSettingGroup;
import thunder.hack.setting.impl.ColorSetting;

import java.awt.Color;

/** Local visual world adjustments for the 26.2 render-state pipeline. */
public final class WorldTweaks extends Module {
    public static final Setting<BooleanSettingGroup> fogModify = new Setting<>("FogModify", new BooleanSettingGroup(true));
    public static final Setting<Integer> fogStart = new Setting<>("FogStart", 0, 0, 256).addToGroup(fogModify);
    public static final Setting<Integer> fogEnd = new Setting<>("FogEnd", 64, 10, 256).addToGroup(fogModify);
    public static final Setting<ColorSetting> fogColor = new Setting<>("FogColor", new ColorSetting(new Color(0xA900FF))).addToGroup(fogModify);
    public final Setting<Boolean> ctime = new Setting<>("ChangeTime", false);
    public final Setting<Integer> ctimeVal = new Setting<>("Time", 21, 0, 23);
    public final Setting<Boolean> customSky = new Setting<>("CustomSky", false);
    public final Setting<ColorSetting> skyColor = new Setting<>("SkyColor", new ColorSetting(new Color(0x6688FF)), v -> customSky.getValue());
    private long originalClientTime;
    private boolean capturedTime;

    public WorldTweaks() {
        super("WorldTweaks", Category.RENDER);
        LevelExtractionEvents.END_EXTRACTION.register(context -> {
            if (!isEnabled() || fullNullCheck()) return;
            LevelRenderState state = context.levelState();
            if (customSky.getValue()) state.skyRenderState.skyColor = skyColor.getValue().getColor();
        });
    }

    @Override
    public void onUpdate() {
        if (ctime.getValue() && mc.level != null) {
            if (!capturedTime) {
                originalClientTime = mc.level.getOverworldClockTime();
                capturedTime = true;
            }
            long dayTime = (long) ctimeVal.getValue() * 1000L;
            mc.level.setTimeFromServer(dayTime);
        } else if (capturedTime && mc.level != null) {
            mc.level.setTimeFromServer(originalClientTime);
            capturedTime = false;
        }
    }

    @Override
    public void onDisable() {
        if (capturedTime && mc.level != null) mc.level.setTimeFromServer(originalClientTime);
        capturedTime = false;
    }
}
