package thunder.hack.features.modules.render;

import thunder.hack.features.modules.Module;
import thunder.hack.setting.Setting;

public class NoBob extends Module {
    public NoBob() {
        super("NoBob", Category.RENDER);
    }

    public enum Mode { Sexy, Off }
    public final Setting<Mode> mode = new Setting<>("Mode", Mode.Sexy);
}
