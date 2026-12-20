package thunder.hack.features.modules.render;

import thunder.hack.features.modules.Module;
import thunder.hack.setting.Setting;

public class Animations extends Module {
    public Animations() { super("Animations", Category.RENDER); }
    public final Setting<Boolean> slowAnimation = new Setting<>("SlowAnimation", true);
    public final Setting<Integer> duration = new Setting<>("SlowValue", 12, 1, 50);
    public final Setting<Boolean> main = new Setting<>("DisableSwapMain", true);
    public final Setting<Boolean> off = new Setting<>("DisableSwapOff", true);
}
