package thunder.hack.injection;

import net.minecraft.client.gui.screens.TitleScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import thunder.hack.gui.mainmenu.MainMenuScreen;

import static thunder.hack.features.modules.Module.mc;

@Mixin(TitleScreen.class)
public abstract class MixinTitleScreen {
    @Inject(method = "init", at = @At("TAIL"))
    private void thunderhack$openReviveMenu(CallbackInfo ci) {
        MainMenuScreen menu = MainMenuScreen.getInstance();
        if (!menu.confirm && thunder.hack.features.modules.client.ClientSettings.customMainMenu.getValue()) {
            mc.gui.setScreen(menu);
        }
    }
}
