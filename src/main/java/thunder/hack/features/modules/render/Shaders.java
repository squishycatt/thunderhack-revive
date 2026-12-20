package thunder.hack.features.modules.render;

import net.fabricmc.fabric.api.client.rendering.v1.level.LevelExtractionEvents;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.client.renderer.state.level.LevelRenderState;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.player.Player;
import thunder.hack.core.Managers;
import thunder.hack.features.modules.Module;
import thunder.hack.setting.Setting;
import thunder.hack.setting.impl.ColorSetting;

import java.awt.Color;

/** Uses the native entity outline pass available in Minecraft 26.2. */
public final class Shaders extends Module {
    public final Setting<Boolean> players = new Setting<>("Players", true);
    public final Setting<Boolean> self = new Setting<>("Self", true);
    public final Setting<Boolean> friends = new Setting<>("Friends", true);
    public final Setting<Boolean> crystals = new Setting<>("Crystals", true);
    public final Setting<ColorSetting> outlineColor = new Setting<>("Outline", new ColorSetting(new Color(0x8800FF00, true)));

    public Shaders() {
        super("Shaders", Category.RENDER);
        LevelExtractionEvents.END_EXTRACTION.register(context -> applyOutlines(context.levelState()));
    }

    private void applyOutlines(LevelRenderState state) {
        if (!isEnabled() || fullNullCheck()) return;
        int color = outlineColor.getValue().getColor();
        for (var entity : state.entityRenderStates) {
            if (entity instanceof AvatarRenderState avatar) {
                var target = mc.level.getEntity(avatar.id);
                Player player = target instanceof Player p ? p : null;
                if (!players.getValue() || player == null || (player == mc.player && !self.getValue())) continue;
                if (Managers.FRIEND.isFriend(player) && !friends.getValue()) continue;
                entity.outlineColor = color;
            } else if (crystals.getValue() && entity.entityType == EntityTypes.END_CRYSTAL) {
                entity.outlineColor = color;
            }
        }
        state.shouldShowEntityOutlines = true;
    }
}
