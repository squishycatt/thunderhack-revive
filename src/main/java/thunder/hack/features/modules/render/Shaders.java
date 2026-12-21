package thunder.hack.features.modules.render;

import net.fabricmc.fabric.api.client.rendering.v1.level.LevelExtractionEvents;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.player.Player;
import thunder.hack.core.Managers;
import thunder.hack.features.modules.Module;
import thunder.hack.setting.Setting;
import thunder.hack.setting.impl.SettingGroup;
import thunder.hack.setting.impl.ColorSetting;

public final class Shaders extends Module {
    public static final Identifier FLAT_TEXTURE = Identifier.fromNamespaceAndPath("thunderhack", "textures/gui/elements/chams_white.png");

    public enum Mode { Default, Smoke, Gradient, Snow, Fade }

    public final Setting<Boolean> showOutline = new Setting<>("ShowOutline", true);
    public final Setting<FillMode> fill = new Setting<>("FillMode", FillMode.Solid);
    public boolean hasMask;

    private final Setting<SettingGroup> select = new Setting<>("Select", new SettingGroup(false, 0));
    public final Setting<Boolean> hands = new Setting<>("Hands", true).addToGroup(select);
    public final Setting<Boolean> players = new Setting<>("Players", true).addToGroup(select);
    public final Setting<Boolean> self = new Setting<>("Self", true, v -> players.getValue()).addToGroup(select);
    public final Setting<Boolean> friends = new Setting<>("Friends", true).addToGroup(select);
    public final Setting<Boolean> crystals = new Setting<>("Crystals", true).addToGroup(select);
    public final Setting<Boolean> creatures = new Setting<>("Creatures", false).addToGroup(select);
    public final Setting<Boolean> monsters = new Setting<>("Monsters", false).addToGroup(select);
    public final Setting<Boolean> ambients = new Setting<>("Ambients", false).addToGroup(select);
    public final Setting<Boolean> others = new Setting<>("Others", false).addToGroup(select);

    public final Setting<Mode> mode = new Setting<>("Mode", Mode.Default);
    public final Setting<Mode> handsMode = new Setting<>("HandsMode", Mode.Default);

    public final Setting<Integer> maxRange = new Setting<>("MaxRange", 64, 16, 256, v -> players.getValue() || crystals.getValue() || friends.getValue() || creatures.getValue() || monsters.getValue() || ambients.getValue() || others.getValue());
    public final Setting<Float> factor = new Setting<>("GradientFactor", 2f, 0f, 20f, v -> mode.is(Mode.Gradient) || handsMode.is(Mode.Gradient));
    public final Setting<Float> gradient = new Setting<>("Gradient", 2f, 0f, 20f, v -> mode.is(Mode.Gradient) || handsMode.is(Mode.Gradient));
    public final Setting<Integer> alpha2 = new Setting<>("GradientAlpha", 170, 0, 255, v -> mode.is(Mode.Gradient) || handsMode.is(Mode.Gradient));
    public final Setting<Integer> lineWidth = new Setting<>("LineWidth", 2, 0, 500);
    public final Setting<Integer> quality = new Setting<>("Quality", 3, 0, 6);
    public final Setting<Integer> octaves = new Setting<>("SmokeOctaves", 10, 5, 30);
    public final Setting<Integer> fillAlpha = new Setting<>("FillAlpha", 170, 0, 255);
    public final Setting<Boolean> glow = new Setting<>("SmokeGlow", true);

    private final Setting<SettingGroup> colors = new Setting<>("Colors", new SettingGroup(false, 0));
    public final Setting<ColorSetting> outlineColor = new Setting<>("Outline", new ColorSetting(0x8800FF00)).addToGroup(colors);
    public final Setting<ColorSetting> outlineColor1 = new Setting<>("SmokeOutline", new ColorSetting(0x8800FF00), v -> mode.is(Mode.Smoke) || handsMode.is(Mode.Smoke)).addToGroup(colors);
    public final Setting<ColorSetting> outlineColor2 = new Setting<>("SmokeOutline2", new ColorSetting(0x8800FF00), v -> mode.is(Mode.Smoke) || handsMode.is(Mode.Smoke)).addToGroup(colors);
    public final Setting<ColorSetting> fillColor = new Setting<>("Fill", new ColorSetting(0x8800FF00)).addToGroup(colors);
    public final Setting<ColorSetting> fillColor2 = new Setting<>("SmokeFill", new ColorSetting(0x8800AAFF)).addToGroup(colors);
    public final Setting<ColorSetting> fillColor3 = new Setting<>("SmokeFil2", new ColorSetting(0x88DA55FF)).addToGroup(colors);

    public Shaders() {
        super("Shaders", Category.RENDER);
        LevelExtractionEvents.END_EXTRACTION.register(context -> applyEffect(context.levelState()));
    }

    private void applyEffect(LevelRenderState state) {
        hasMask = false;
        if (!isEnabled() || fullNullCheck()) return;
        for (var entity : state.entityRenderStates) {
            if (!matches(entity)) continue;
            entity.outlineColor = 0xFFFD01FC;
            state.shouldShowEntityOutlines = true;
            hasMask = true;
        }
    }

    private boolean matches(EntityRenderState entity) {
        if (entity.entityType == null || entity.distanceToCameraSq > maxRange.getPow2Value()) return false;
        if (entity instanceof AvatarRenderState avatar) {
            if (!(mc.level.getEntity(avatar.id) instanceof Player player)) return false;
            if (player == mc.player && !self.getValue()) return false;
            return Managers.FRIEND.isFriend(player) ? friends.getValue() : players.getValue();
        }
        if (entity.entityType == EntityTypes.END_CRYSTAL) return crystals.getValue();
        return switch (entity.entityType.getCategory()) {
            case CREATURE, WATER_CREATURE -> creatures.getValue();
            case MONSTER -> monsters.getValue();
            case AMBIENT, WATER_AMBIENT -> ambients.getValue();
            default -> others.getValue();
        };
    }

    @Override
    public void onDisable() {
        hasMask = false;
    }

    public enum FillMode { Off, Solid, Pulse }
}
