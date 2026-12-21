package thunder.hack.utility;

import com.mojang.authlib.GameProfile;
import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.Identifier;
import thunder.hack.core.manager.client.ModuleManager;
import java.io.ByteArrayInputStream;
import java.net.HttpURLConnection;
import java.net.URI;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.atomic.AtomicInteger;

/** Asynchronous, bounded OptiFine cape lookup. */
public final class OptifineCapes {
    private static final java.util.regex.Pattern PROFILE_NAME = java.util.regex.Pattern.compile("[A-Za-z0-9_]{1,16}");
    private static final int MAX_BYTES = 1_048_576;
    private static final int MAX_ENTRIES = 256;
    private static final long RETRY_NANOS = 300_000_000_000L;
    private static final ConcurrentHashMap<UUID, Entry> CACHE = new ConcurrentHashMap<>();
    private static final AtomicInteger GENERATION = new AtomicInteger();
    private static final ExecutorService WORKERS = Executors.newFixedThreadPool(2, task -> {
        Thread thread = new Thread(task, "ThunderHack cape downloader");
        thread.setDaemon(true);
        return thread;
    });
    private static final class Entry {
        final String name;
        volatile Identifier texture;
        volatile long failedAt;
        Entry(String name) { this.name = name; }
    }
    private OptifineCapes() {}

    public static Identifier lookup(GameProfile profile) {
        if (profile == null || profile.id() == null || profile.name() == null
                || !PROFILE_NAME.matcher(profile.name()).matches()) return null;
        Entry entry = CACHE.get(profile.id());
        if (entry != null && !entry.name.equals(profile.name())) {
            if (CACHE.remove(profile.id(), entry) && entry.texture != null)
                Minecraft.getInstance().getTextureManager().release(entry.texture);
            entry = null;
        }
        if (entry != null && entry.failedAt != 0 && System.nanoTime() - entry.failedAt >= RETRY_NANOS) {
            CACHE.remove(profile.id(), entry);
            entry = null;
        }
        if (entry == null && CACHE.size() < MAX_ENTRIES) {
            Entry candidate = new Entry(profile.name());
            Entry prior = CACHE.putIfAbsent(profile.id(), candidate);
            entry = prior == null ? candidate : prior;
            if (prior == null) {
                int generation = GENERATION.get();
                WORKERS.execute(() -> download(profile.id(), candidate, generation));
            }
        }
        return entry == null ? null : entry.texture;
    }

    private static boolean isCurrent(UUID id, Entry entry, int generation) {
        return GENERATION.get() == generation && CACHE.get(id) == entry;
    }

    private static void download(UUID id, Entry entry, int generation) {
        if (!isCurrent(id, entry, generation)) return;
        HttpURLConnection connection = null;
        NativeImage image = null;
        try {
            connection = (HttpURLConnection) URI.create("https://optifine.net/capes/" + entry.name + ".png").toURL().openConnection();
            connection.setConnectTimeout(4000);
            connection.setReadTimeout(6000);
            connection.setInstanceFollowRedirects(false);
            if (connection.getResponseCode() != 200 || connection.getContentLengthLong() > MAX_BYTES) throw new java.io.IOException("Cape unavailable");
            byte[] data;
            try (var input = connection.getInputStream()) { data = input.readNBytes(MAX_BYTES + 1); }
            if (data.length > MAX_BYTES) throw new java.io.IOException("Cape too large");
            if (data.length < 33 || data[0] != (byte)0x89 || data[1] != 0x50 || data[2] != 0x4e || data[3] != 0x47
                    || data[4] != 13 || data[5] != 10 || data[6] != 26 || data[7] != 10)
                throw new java.io.IOException("Invalid cape PNG");
            var header = java.nio.ByteBuffer.wrap(data, 8, 16);
            if (header.getInt() != 13 || header.getInt() != 0x49484452) // IHDR
                throw new java.io.IOException("Invalid cape PNG header");
            int width = header.getInt(), height = header.getInt();
            if (width < 1 || width > 1024 || height < 1 || height > 512) throw new java.io.IOException("Invalid cape dimensions");
            image = NativeImage.read(new ByteArrayInputStream(data));
            NativeImage decoded = image;
            image = null;
            NativeImage ready = parseCape(decoded);
            try {
                Minecraft.getInstance().execute(() -> {
                    if (!isCurrent(id, entry, generation) || !ModuleManager.optifineCapes.isEnabled()) { ready.close(); return; }
                    Identifier texture = Identifier.fromNamespaceAndPath("thunderhack", "dynamic/capes/" + id.toString().replace("-", ""));
                    try {
                        Minecraft.getInstance().getTextureManager().register(texture, new DynamicTexture(() -> "OptiFine cape", ready));
                        entry.texture = texture;
                    } catch (RuntimeException error) { ready.close(); entry.failedAt = System.nanoTime(); }
                });
            } catch (RuntimeException error) {
                ready.close();
                throw error;
            }
        } catch (Exception ignored) {
            entry.failedAt = System.nanoTime();
        } finally {
            if (image != null) image.close();
            if (connection != null) connection.disconnect();
        }
    }

    public static NativeImage parseCape(NativeImage image) {
        int width = 64, height = 32;
        while (width < image.getWidth() || height < image.getHeight()) { width *= 2; height *= 2; }
        NativeImage result = new NativeImage(width, height, true);
        try {
            for (int x = 0; x < image.getWidth(); x++)
                for (int y = 0; y < image.getHeight(); y++) result.setPixel(x, y, image.getPixel(x, y));
            return result;
        } catch (RuntimeException error) { result.close(); throw error; }
        finally { image.close(); }
    }

    public static void clear() {
        GENERATION.incrementAndGet();
        var textures = CACHE.values().stream().map(entry -> entry.texture).filter(java.util.Objects::nonNull).toList();
        CACHE.clear();
        Minecraft.getInstance().execute(() -> textures.forEach(texture -> Minecraft.getInstance().getTextureManager().release(texture)));
    }
}
