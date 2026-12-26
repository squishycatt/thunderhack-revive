package thunder.hack.features.modules.client;

import com.mojang.blaze3d.platform.IconSet;
import net.minecraft.ChatFormatting;
import net.minecraft.SharedConstants;
import thunder.hack.core.Managers;
import thunder.hack.core.manager.client.ConfigManager;
import thunder.hack.features.modules.Module;
import thunder.hack.utility.math.MathUtility;

import java.io.File;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

import static thunder.hack.features.modules.client.ClientSettings.isRu;

public class UnHook extends Module {
    public UnHook() {
        super("UnHook", Category.CLIENT);
    }

    private List<Module> list;
    public int code = 0;
    private Boolean previousCustomMainMenu;
    private File backupFolder;
    private volatile boolean cancelled;

    @Override
    public void onEnable() {
        code = (int) MathUtility.random(10, 99);
        for (int i = 0; i < 20; i++)
            sendMessage(isRu()
                    ? ChatFormatting.RED + "Ща все свернется, напиши в чат " + ChatFormatting.WHITE + code + ChatFormatting.RED + " чтобы все вернуть!"
                    : ChatFormatting.RED + "It's all close now, write to the chat " + ChatFormatting.WHITE + code + ChatFormatting.RED + " to return everything!");

        list = Managers.MODULE.getEnabledModules();
        List<Module> targets = new ArrayList<>(list);
        cancelled = false;
        previousCustomMainMenu = ClientSettings.customMainMenu.getValue();
        backupFolder = new File(mc.gameDirectory, "XaeroWaypoints_BACKUP092738");

        mc.gui.setScreen(null);

        Managers.ASYNC.run(() -> mc.execute(() -> {
            if (cancelled) return;
            for (Module module : targets) {
                if (module.equals(this))
                    continue;
                module.disable();
            }
            ClientSettings.customMainMenu.setValue(false);

            try {
                mc.getWindow().setIcon(mc.getVanillaPackResources(),
                        SharedConstants.SNAPSHOT ? IconSet.SNAPSHOT : IconSet.RELEASE);
            } catch (Exception ignored) {
            }

            mc.gui.hud.getChat().clearMessages(true);
            setEnabled(true);

            try {
                File logFile = new File(mc.gameDirectory, "logs" + File.separator + "latest.log");
                if (logFile.exists()) {
                    List<String> lines = Files.readAllLines(logFile.toPath(), StandardCharsets.UTF_8);
                    List<String> filtered = new ArrayList<>();
                    for (String line : lines) {
                        if (line.contains("thunderhack") || line.contains("ThunderHack") || line.contains("$$")
                                || line.contains("\\______/") || line.contains("By pan4ur, 06ED")
                                || line.contains("\u26A1") || line.contains("thunder.hack"))
                            continue;
                        filtered.add(line);
                    }
                    Files.write(logFile.toPath(), filtered, StandardCharsets.UTF_8);
                }
            } catch (Exception ignored) {
            }

            try {
                if (ConfigManager.MAIN_FOLDER.exists() && (backupFolder == null || !backupFolder.exists()))
                    ConfigManager.MAIN_FOLDER.renameTo(backupFolder);
            } catch (Exception ignored) {
            }
        }), 5000);
    }

    @Override
    public void onDisable() {
        if (list == null)
            return;

        cancelled = true;
        for (Module module : list) {
            if (module.equals(this))
                continue;
            module.enable();
        }
        ClientSettings.customMainMenu.setValue(previousCustomMainMenu == null || previousCustomMainMenu);

        try {
            if (backupFolder != null && backupFolder.exists())
                backupFolder.renameTo(ConfigManager.MAIN_FOLDER);
        } catch (Exception ignored) {
        }
        list = null;
    }
}
