package thunder.hack.core.manager.client;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.Version;
import net.minecraft.client.Minecraft;
import thunder.hack.ThunderHack;
import thunder.hack.core.Managers;
import thunder.hack.core.manager.IManager;

import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.MessageDigest;
import java.time.Duration;
import java.util.HashMap;
import java.util.HexFormat;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.atomic.AtomicBoolean;

public final class UpdateManager implements IManager {
    private static final String RELEASES = "https://api.github.com/repos/squishycatt/thunderhack-revive/releases?per_page=30";
    private static final String JAR_PREFIX = "thunderhack-";
    private static final String JAR_SUFFIX = ".jar";

    private final HttpClient http = HttpClient.newBuilder()
            .connectTimeout(Duration.ofSeconds(10))
            .followRedirects(HttpClient.Redirect.NORMAL)
            .build();
    private final AtomicBoolean started = new AtomicBoolean();

    private record Candidate(String version, String jarUrl, String jarName, String shaUrl) {}

    public void checkForUpdates() {
        if (!started.compareAndSet(false, true))
            return;
        if (FabricLoader.getInstance().isDevelopmentEnvironment())
            return;
        Managers.ASYNC.run(() -> {
            try {
                updateIfAvailable();
            } catch (Throwable error) {
                ThunderHack.LOGGER.warn("[ThunderHack] update check failed", error);
            }
        });
    }

    private void updateIfAvailable() throws Exception {
        String body = get(RELEASES);
        JsonArray releases = JsonParser.parseString(body).getAsJsonArray();
        Map<String, Candidate> candidates = new HashMap<>();

        for (JsonElement element : releases) {
            JsonObject release = element.getAsJsonObject();
            if (release.has("draft") && release.get("draft").getAsBoolean())
                continue;

            JsonArray assets = release.getAsJsonArray("assets");
            String jarUrl = null, jarName = null, shaUrl = null;
            if (assets != null) {
                for (JsonElement assetElement : assets) {
                    JsonObject asset = assetElement.getAsJsonObject();
                    String name = asset.get("name").getAsString();
                    String url = asset.get("browser_download_url").getAsString();
                    if (name.startsWith(JAR_PREFIX) && name.endsWith(JAR_SUFFIX) && !name.endsWith("-sources.jar")) {
                        jarName = name;
                        jarUrl = url;
                    } else if (name.equals("SHA256SUMS")) {
                        shaUrl = url;
                    }
                }
            }
            if (jarName == null || jarUrl == null)
                continue;

            String version = jarName.substring(JAR_PREFIX.length(), jarName.length() - JAR_SUFFIX.length());
            Candidate existing = candidates.get(version);
            if (existing == null)
                candidates.put(version, new Candidate(version, jarUrl, jarName, shaUrl));
            else if (existing.shaUrl == null && shaUrl != null)
                candidates.put(version, new Candidate(version, jarUrl, jarName, shaUrl));
        }

        Version current = Version.parse(ThunderHack.VERSION);
        Candidate best = null;
        Version bestVersion = null;
        for (Candidate candidate : candidates.values()) {
            if (candidate.shaUrl == null)
                continue;
            Version remote;
            try {
                remote = Version.parse(candidate.version);
            } catch (Exception ignored) {
                continue;
            }
            if (remote.compareTo(current) <= 0)
                continue;
            if (bestVersion == null || remote.compareTo(bestVersion) > 0) {
                best = candidate;
                bestVersion = remote;
            }
        }
        if (best == null)
            return;

        Optional<Path> target = currentModJar();
        if (target.isEmpty())
            return;
        Path jarPath = target.get();
        Path temp = Files.createTempFile(jarPath.getParent(), ".thunderhack-update-", ".jar");
        try {
            download(best.jarUrl, temp);
            String expected = parseChecksum(get(best.shaUrl), best.jarName);
            String actual = sha256(temp);
            if (!actual.equalsIgnoreCase(expected)) {
                ThunderHack.LOGGER.warn("[ThunderHack] update checksum mismatch for {}", best.version);
                return;
            }

            Path backupDir = Minecraft.getInstance().gameDirectory.toPath()
                    .resolve("ThunderHackRecode").resolve("updates");
            Files.createDirectories(backupDir);
            Files.copy(jarPath, backupDir.resolve(jarPath.getFileName() + ".bak"), StandardCopyOption.REPLACE_EXISTING);
            try {
                Files.move(temp, jarPath, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (Exception atomicMoveFailed) {
                Files.move(temp, jarPath, StandardCopyOption.REPLACE_EXISTING);
            }
            ThunderHack.updateReady = true;
            ThunderHack.latestVersion = best.version;
            ThunderHack.LOGGER.info("[ThunderHack] downloaded update {} for next launch", best.version);
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    private Optional<Path> currentModJar() {
        return FabricLoader.getInstance().getModContainer("thunderhack")
                .flatMap(container -> container.getOrigin().getPaths().stream()
                        .filter(path -> path.toString().endsWith(".jar"))
                        .filter(Files::isRegularFile)
                        .findFirst());
    }

    private String get(String url) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(20))
                .header("User-Agent", "ThunderHack-Revive-Updater")
                .header("Accept", "application/vnd.github+json")
                .GET()
                .build();
        HttpResponse<String> response = http.send(request, HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() / 100 != 2)
            throw new IllegalStateException("HTTP " + response.statusCode() + " for " + url);
        return response.body();
    }

    private void download(String url, Path target) throws Exception {
        HttpRequest request = HttpRequest.newBuilder(URI.create(url))
                .timeout(Duration.ofSeconds(60))
                .header("User-Agent", "ThunderHack-Revive-Updater")
                .GET()
                .build();
        HttpResponse<InputStream> response = http.send(request, HttpResponse.BodyHandlers.ofInputStream());
        if (response.statusCode() / 100 != 2)
            throw new IllegalStateException("HTTP " + response.statusCode() + " for " + url);
        try (InputStream input = response.body()) {
            Files.copy(input, target, StandardCopyOption.REPLACE_EXISTING);
        }
    }

    private static String parseChecksum(String checksums, String fileName) {
        for (String line : checksums.split("\\R")) {
            String[] parts = line.trim().split("\\s+");
            if (parts.length >= 2 && parts[1].replace("*", "").equals(fileName))
                return parts[0];
        }
        throw new IllegalStateException("No checksum for " + fileName);
    }

    private static String sha256(Path file) throws Exception {
        MessageDigest digest = MessageDigest.getInstance("SHA-256");
        try (InputStream input = Files.newInputStream(file)) {
            byte[] buffer = new byte[8192];
            int read;
            while ((read = input.read(buffer)) > 0)
                digest.update(buffer, 0, read);
        }
        return HexFormat.of().formatHex(digest.digest());
    }
}
