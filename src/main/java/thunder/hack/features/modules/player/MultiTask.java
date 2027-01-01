// Adapted from Meteor Client, copyright (c) Meteor Development, GPL-3.0.
package thunder.hack.features.modules.player;

import thunder.hack.features.modules.Module;
import thunder.hack.setting.Setting;

public class MultiTask extends Module {
    public final Setting<Boolean> mine = new Setting<>("Mine", true);
    public final Setting<Boolean> attack = new Setting<>("Attack", true);

    public MultiTask() {
        super("MultiTask", Category.PLAYER);
    }

    public boolean attackingEntities() { return isEnabled() && attack.getValue(); }
    public boolean mining() { return isEnabled() && mine.getValue(); }
}
