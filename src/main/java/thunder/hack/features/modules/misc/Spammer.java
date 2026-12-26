package thunder.hack.features.modules.misc;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import thunder.hack.core.Managers;
import thunder.hack.core.manager.client.ConfigManager;
import thunder.hack.features.hud.impl.StaffBoard;
import thunder.hack.features.modules.Module;
import thunder.hack.setting.Setting;
import thunder.hack.utility.Timer;

import java.io.*;
import java.net.HttpURLConnection;
import java.net.URI;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import static thunder.hack.features.modules.client.ClientSettings.isRu;

public class Spammer extends Module {
    public static volatile ArrayList<String> SpamList = new ArrayList<>();
    public Setting<Mode> mode = new Setting<>("mode", Mode.Chat);
    public Setting<Messages> messages = new Setting<>("messages", Messages.File);
    public Setting<WhisperPrefix> whisper_prefix = new Setting<>("prefix", WhisperPrefix.W, v -> mode.getValue() == Mode.Whispers);
    public Setting<Boolean> global = new Setting<>("global", true, v -> mode.getValue() == Mode.Chat);
    public Setting<Boolean> antiSpam = new Setting<>("AntiSpam", false);
    public Setting<Float> delay = new Setting<>("delay", 5f, 0f, 30f);
    private final Timer timerDelay = new Timer();
    private final Random random = new Random();
    private volatile String fact;

    public Spammer() {
        super("Spammer", Category.MISC);
    }

    public static void loadSpammer() {
        try {
            if (!ConfigManager.MISC_FOLDER.exists())
                ConfigManager.MISC_FOLDER.mkdirs();
            File file = new File(ConfigManager.MISC_FOLDER, "spammer.txt");
            if (!file.exists())
                file.createNewFile();
            new Thread(() -> {
                try {
                    List<String> lines = java.nio.file.Files.readAllLines(file.toPath(), StandardCharsets.UTF_8);
                    boolean newline = lines.contains("");
                    ArrayList<String> spamList = new ArrayList<>();
                    if (newline) {
                        StringBuilder spamChunk = new StringBuilder();
                        for (String line : lines) {
                            if (line.isEmpty()) {
                                if (!spamChunk.isEmpty()) {
                                    spamList.add(spamChunk.toString());
                                    spamChunk = new StringBuilder();
                                }
                            } else {
                                spamChunk.append(line).append(" ");
                            }
                        }
                        if (!spamChunk.isEmpty())
                            spamList.add(spamChunk.toString());
                    } else {
                        spamList.addAll(lines);
                    }
                    SpamList = spamList;
                } catch (Exception ignored) {
                }
            }, "ThunderHack-Spammer").start();
        } catch (IOException ignored) {
        }
    }

    public String getPlayerName() {
        try {
            List<String> list = StaffBoard.getOnlinePlayer();
            if (list.isEmpty())
                return "";
            return list.get(random.nextInt(list.size()));
        } catch (NullPointerException e) {
            return null;
        }
    }

    private void changeFact() {
        Managers.ASYNC.run(() -> {
            try {
                HttpURLConnection connection = (HttpURLConnection) URI.create("https://catfact.ninja/fact?max_length=200").toURL().openConnection();
                connection.setConnectTimeout(5000);
                connection.setReadTimeout(5000);
                try (var input = connection.getInputStream()) {
                    String jsonResponse = new String(input.readAllBytes(), StandardCharsets.UTF_8);
                    JsonObject jsonObject = JsonParser.parseString(jsonResponse).getAsJsonObject();
                    fact = jsonObject.get("fact").getAsString();
                }
            } catch (Exception e) {
                mc.execute(() -> disable(isRu() ? "Не удалось загрузить факт, может ты включишь интернет?" : "Failed to load the fact, can you turn on the Internet?"));
            }
        });
    }

    public static String generateRandomSymbol() {
        Random random = new Random();
        String randomSymbol = "[";
        randomSymbol += (char) (random.nextInt(26) + 'a');
        randomSymbol += random.nextInt(10);
        randomSymbol += (char) (random.nextInt(26) + 'a');
        randomSymbol += "]";
        return randomSymbol;
    }

    @Override
    public void onEnable() {
        loadSpammer();
        if (messages.getValue() == Messages.CatFacts)
            changeFact();
    }

    @Override
    public void onUpdate() {
        if (!timerDelay.passedMs((long) (delay.getValue() * 1000)))
            return;

        String message;
        if (messages.getValue() == Messages.File) {
            if (SpamList.isEmpty()) {
                disable(isRu() ? "Файл spammer пустой!" : "The spammer file is empty!");
                return;
            }
            message = SpamList.get(new Random().nextInt(SpamList.size()));
        } else {
            if (fact == null)
                return;
            message = fact;
            changeFact();
        }
        if (message.isEmpty())
            return;
        if (antiSpam.getValue())
            message += generateRandomSymbol();

        if (mode.getValue() == Mode.Chat) {
            if (message.charAt(0) == '/')
                sendChatCommand(message.substring(1));
            else
                sendChatMessage(global.getValue() ? "!" + message : message);
        } else {
            String playerName = getPlayerName();
            if (playerName == null || playerName.isEmpty())
                return;
            sendChatCommand(whisper_prefix.getValue().prefix + playerName + " " + message);
        }

        timerDelay.reset();
    }

    private enum Messages {
        File, CatFacts
    }

    private enum Mode {
        Chat, Whispers
    }

    private enum WhisperPrefix {
        W("w "),
        Msg("msg "),
        Tell("tell ");

        final String prefix;

        WhisperPrefix(String p) {
            prefix = p;
        }
    }
}
