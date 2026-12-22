package thunder.hack.features.modules.misc;

import meteordevelopment.orbit.EventHandler;
import net.minecraft.world.entity.player.Player;
import org.jetbrains.annotations.NotNull;
import thunder.hack.core.manager.client.ConfigManager;
import thunder.hack.events.impl.EventAttack;
import thunder.hack.features.modules.Module;
import thunder.hack.setting.Setting;
import thunder.hack.utility.Timer;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

public class EbatteSratte extends Module {
    private final Setting<Integer> delay = new Setting<>("Delay", 5, 1, 30);
    private final Setting<Server> server = new Setting<>("Server", Server.FunnyGame);
    private final Setting<Messages> mode = new Setting<>("Mode", Messages.Default);

    private static final String[] WORDS = new String[]{
            "Я TBOЮ MATЬ БЛЯTЬ ПOДВEСИЛ НА КОЛ ОНА EБAHAЯ БЛЯДИHA",
            "МАМАШУ ТВОЮ АРМАТУРОЙ С ШИПАМИ ПО ХРЕБТУ ПИЗДИЛ",
            "Я ТВОЕЙ МАТЕРИ ПИЗДАК РАЗОРВАЛ СЫН БЛЯДИНЫ ТЫ ЕБАННОЙ",
            "ВГЕТАЙ ТАНДЕРХАК СЫН ЕБАННОЙ ШЛЮХИ",
            "ТЫ ПСИНА БЕЗ БРЕЙНА ДАВАЙ ТЕРПИ ТЕРПИ",
            "я твою мать об стол xуяpил сын тупорылой овчарки мать продал чит на кубики купил?",
            "СКУЛИ СВИHЬЯ ЕБAHAЯ , Я ТВОЮ MATЬ ПОДBECИЛ НА ЦЕПЬ И С ОКНА СБРОСИЛ ОНА ФЕМИНИСТКА ЕБАHAЯ ОНА СВОИМ ВЕСОМ 180КГ ПРОБУРИЛАСЬ ДО ЯДРА ЗЕМЛИ И СГОРЕЛА HAXУЙ АХАХАХАХА ЕБATЬ ОНА ГОРИТ ПРИКОЛЬНО",
            "ты мейн сначало свой пукни потом чет овысирай, с основы пиши нищ",
            "БАБКА СДОХЛА ОТ СТАРОСТИ Т.К. КОГДА ТВОЮ МATЬ РОДИЛИ ЕЙ БЫЛО 99 ЛЕТ И ОТ НЕРВОВ РАДОСТИ ОНА СДОХЛА ОЙ БЛ9TЬ ОТ РАДОСТИ ДЕД ТОЖЕ ОТ РАДОСТИ СДОХ HAXУЙ ДOЛБAЁБ EБAHЫЙ ЧТОБЫ ВЫЖИТЬ НА ПОМОЙКА МATЬ ТВOЯ ПOКА НЕ СДОХЛА EБAЛAСЬ С МУЖИКАМИ ЗА 2 КОПЕЙКИ",
            "ТЫ ПОНИМАЕШЬ ЧТО Я ТВОЮ МАТЬ ОТПРАВИЛ СО СВОЕГО XУЯ В НЕБО, ЧТОБ ОНА СВОИМ ПИЗДAKOМ ПРИНИМАЛА МИТЕОРИТНУЮ АТАКУ?)",
            "ТЫ ПОНИМАЕШЬ ЧТО ТBОЯ МATЬ СИДИТ У МЕНЯ НА ЦЕПИ И КАК БУЛЬДОГ EБАHЫЙ НА МОЙ XУЙ СЛЮНИ БЛ9ДЬ ПУСКАЕТ?))",
            "В ДЕТДОМЕ ТЕБЯ ПИЗДUЛИ ВСЕ КТО МОГ В ИТОГЕ ТЫ СДОХ НА УЛИЦЕ В 13 ЛЕТ ОТ НЕДОСТАТКА ЕДЫ ВОДУ ТЫ ЖЕ БРАЛ ЭТИМ ФИЛЬТРОМ И МОЧОЙ ДOЛБAЁБ ЕБAHЫЙ СУКA БЕЗ МATEPHAЯ ХУETА.",
            "Чё как нищий, купи тандерхак не позорься",
            "Your mom owned by Thunderhack Recode",
            "АЛО БОМЖАТИНА БЕЗ МАТЕРИ Я ТВОЮ МАТЬ ОБ СТОЛ УБИЛ ЧЕРЕП ЕЙ РАЗБИЛ НОГОЙ БАТЮ ТВОЕГО С ОКНА ВЫКИНУЛ СУКА ЧМО ЕБАННОЕ ОТВЕТЬ ЧМО ЕБЛАН ТВАРЬ ШАЛАВА",
            "1",
            "ГО 1 НА 1 РН СЫН ШЛЮХИ",
            "СКАЖЕШЬ - БАТЯ ПИДОР, ПРОМОЛЧИШЬ - МАТЬ ШЛЮХА"
    };

    private final Timer timer = new Timer();
    private volatile List<String> words = new ArrayList<>();

    public EbatteSratte() {
        super("EbatteSratte", Module.Category.MISC);
        loadEZ();
    }

    @Override
    public void onEnable() {
        loadEZ();
    }

    @EventHandler
    public void onAttackEntity(@NotNull EventAttack event) {
        if (event.getEntity() instanceof Player entity && !event.isPre() && timer.passedS(delay.getValue())) {
            if (mode.getValue() == Messages.Custom && words.isEmpty())
                return;

            int n;
            String message;
            if (mode.getValue() == Messages.Default) {
                n = (int) Math.floor(Math.random() * WORDS.length);
                message = WORDS[n];
            } else {
                n = (int) Math.floor(Math.random() * words.size());
                message = words.get(n);
            }

            switch (server.getValue()) {
                case FunnyGame -> sendChatMessage("!" + entity.getName().getString() + " " + message);
                case OldServer -> sendChatMessage(">" + entity.getName().getString() + " " + message);
                case DirectMessage -> sendChatCommand("msg " + entity.getName().getString() + " " + message);
                case Local -> sendChatMessage(entity.getName().getString() + " " + message);
            }
            timer.reset();
        }
    }

    private void loadEZ() {
        try {
            File directory = ConfigManager.MISC_FOLDER;
            if (!directory.exists())
                directory.mkdirs();
            File file = new File(directory, "EbatteSratte.txt");
            if (!file.exists() && !file.createNewFile())
                sendMessage("Error with creating file");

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
                    words = spamList;
                } catch (Exception ignored) {
                }
            }, "ThunderHack-EbatteSratte").start();
        } catch (IOException ignored) {
        }
    }

    public enum Server {
        FunnyGame,
        DirectMessage,
        OldServer,
        Local
    }

    public enum Messages {
        Default,
        Custom
    }
}
