package thunder.hack.core.manager.client;

import com.google.common.collect.Lists;
import meteordevelopment.orbit.EventHandler;
import meteordevelopment.orbit.EventPriority;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.world.entity.Entity;
import thunder.hack.core.Managers;
import com.mojang.logging.LogUtils;
import thunder.hack.core.manager.IManager;
import thunder.hack.events.impl.EventPostTick;
import thunder.hack.events.impl.EventSync;
import thunder.hack.events.impl.EventTick;
import thunder.hack.features.modules.Module;

import java.util.Collections;
import java.util.List;
import java.util.concurrent.ScheduledExecutorService;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicBoolean;

public class AsyncManager implements IManager {
    private ClientService clientService = new ClientService();
    public static final ScheduledExecutorService executor = Executors.newScheduledThreadPool(4,
            Thread.ofPlatform().daemon().name("ThunderHack-worker-", 0).factory());
    private volatile Iterable<Entity> threadSafeEntityList = Collections.emptyList();
    private volatile List<AbstractClientPlayer> threadSafePlayersList = Collections.emptyList();
    public final AtomicBoolean ticking = new AtomicBoolean(false);

    public static void sleep(int delay) {
        try {
            Thread.sleep(delay);
        } catch (Exception ignored) {
        }
    }

    @EventHandler(priority = EventPriority.LOWEST)
    public void onPostTick(EventPostTick e) {
        if (mc.level == null) return;

        threadSafeEntityList = Lists.newArrayList(mc.level.entitiesForRendering());
        threadSafePlayersList = Lists.newArrayList(mc.level.players());
        ticking.set(false);
    }

    public Iterable<Entity> getAsyncEntities() {
        return threadSafeEntityList;
    }

    public List<AbstractClientPlayer> getAsyncPlayers() {
        return threadSafePlayersList;
    }

    public AsyncManager() {
        clientService.setName("ThunderHack-AsyncProcessor");
        clientService.setDaemon(true);
        clientService.start();
    }

    @EventHandler
    public void onSync(EventSync e) {
        if (!clientService.isAlive()) {
            clientService = new ClientService();
            clientService.setName("ThunderHack-AsyncProcessor");
            clientService.setDaemon(true);
            clientService.start();
        }
    }

    public static class ClientService extends Thread {
        @Override
        public void run() {
            long lastWarning = 0;
            while (!isInterrupted()) {
                try {
                    if (thunder.hack.features.modules.client.ClientSettings.telemetry.getValue()) Managers.TELEMETRY.onUpdate();
                    if (!Module.fullNullCheck()) {
                        for (var module : new java.util.ArrayList<>(Managers.MODULE.modules)) {
                            if (!module.isEnabled()) continue;
                            try {
                                module.onThread();
                            } catch (RuntimeException error) {
                                if (System.currentTimeMillis() - lastWarning >= 10000) {
                                    LogUtils.getLogger().warn("Background update failed for " + module.getName(), error);
                                    lastWarning = System.currentTimeMillis();
                                }
                            }
                        }
                    }
                } catch (Exception error) {
                    if (System.currentTimeMillis() - lastWarning >= 10000) {
                        LogUtils.getLogger().warn("Background update failed", error);
                        lastWarning = System.currentTimeMillis();
                    }
                }
                try {
                    Thread.sleep(mc.level == null ? 250 : 100);
                } catch (InterruptedException stopped) {
                    return;
                }
            }
        }
    }

    @EventHandler(priority = EventPriority.HIGHEST)
    public void onTick(EventTick e) {
        ticking.set(true);
    }

    public void run(Runnable runnable, long delay) {
        executor.schedule(runnable, delay, TimeUnit.MILLISECONDS);
    }

    public void run(Runnable r) {
        executor.execute(r);
    }
}
