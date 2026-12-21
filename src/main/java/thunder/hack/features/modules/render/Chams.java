package thunder.hack.features.modules.render;

import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.player.Player;
import thunder.hack.core.Managers;
import thunder.hack.features.modules.Module;
import thunder.hack.setting.Setting;
import thunder.hack.setting.impl.ColorSetting;

public final class Chams extends Module {
    public final Setting<Boolean> handItems = new Setting<>("HandItems", false);
    public final Setting<ColorSetting> handItemsColor = new Setting<>("HandItemsColor", new ColorSetting(0x9317DE5D), enabled -> handItems.getValue());
    public final Setting<Boolean> alternativeBlending = new Setting<>("AlternativeBlending", true);
    public final Setting<Boolean> players = new Setting<>("Players", false);
    public final Setting<Boolean> crystals = new Setting<>("Crystals", false);
    public final Setting<Boolean> playerTexture = new Setting<>("PlayerTexture", true, enabled -> players.getValue());
    private final Setting<ColorSetting> playerColor = new Setting<>("PlayerColor", new ColorSetting(0x932DD8E8), enabled -> players.getValue());
    private final Setting<ColorSetting> friendColor = new Setting<>("FriendColor", new ColorSetting(0x932DE830), enabled -> players.getValue());
    private final Setting<ColorSetting> crystalColor = new Setting<>("CrystalColor", new ColorSetting(0x932DD8E8), enabled -> crystals.getValue());

    public enum CMode { One, Two, Three }
    public final Setting<CMode> crystalMode = new Setting<>("CrystalMode", CMode.One, enabled -> crystals.getValue());
    public final Setting<Boolean> staticCrystal = new Setting<>("StaticCrystal", true, enabled -> crystals.getValue());
    public final Setting<Boolean> simple = new Setting<>("Simple", false, enabled -> players.getValue());

    public Chams() {
        super("Chams", Category.RENDER);
    }

    public int playerTint(AvatarRenderState state) {
        if (mc.level != null && mc.level.getEntity(state.id) instanceof Player player && Managers.FRIEND.isFriend(player)) {
            return friendColor.getValue().getColor();
        }
        return playerColor.getValue().getColor();
    }

    public int crystalTint() {
        return crystalColor.getValue().getColor();
    }
}
