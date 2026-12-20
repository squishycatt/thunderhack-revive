package thunder.hack.features.modules.render;

import com.mojang.blaze3d.vertex.PoseStack;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import thunder.hack.features.modules.Module;
import thunder.hack.setting.Setting;

public class NoBob extends Module {
    public NoBob() {
        super("NoBob", Category.RENDER);
    }

    private boolean previous;
    public void onEnable() { previous = mc.options.bobView().get(); mc.options.bobView().set(false); }
    public void onDisable() { mc.options.bobView().set(previous); }
}
