package thunder.hack.features.modules.player;

import com.google.gson.JsonObject;
import com.mojang.blaze3d.vertex.PoseStack;
import meteordevelopment.orbit.EventHandler;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientLifecycleEvents;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayConnectionEvents;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.core.BlockPos;
import net.minecraft.world.item.Item;
import thunder.hack.ThunderHack;
import thunder.hack.core.Managers;
import thunder.hack.core.manager.client.AsyncManager;
import thunder.hack.core.manager.client.ConfigManager;
import thunder.hack.events.impl.EventKeyboardInput;
import thunder.hack.features.modules.Module;
import thunder.hack.gui.misc.MapArtScreen;
import thunder.hack.setting.Setting;
import thunder.hack.setting.impl.Bind;
import thunder.hack.utility.mapart.*;

import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.concurrent.*;

public final class MapArt extends Module {
    public enum Travel { Stationary, Rows, Columns, Baritone }
    public final Setting<Boolean> preview = new Setting<>("Preview", true);
    public final Setting<Boolean> snap = new Setting<>("MapGrid", false);
    public final Setting<Boolean> mirrorX = new Setting<>("MirrorX", false);
    public final Setting<Boolean> mirrorZ = new Setting<>("MirrorZ", false);
    public final Setting<Boolean> foundation = new Setting<>("CarpetSupport", false);
    public final Setting<String> fallback = new Setting<>("UnknownBlock", "-");
    public final Setting<Boolean> creative = new Setting<>("CreativeFast", false);
    public final Setting<Travel> travel = new Setting<>("Travel", Travel.Stationary);
    public final Setting<Integer> rate = new Setting<>("BlocksPerTick", 1, 1, 4);
    public final Setting<Integer> delay = new Setting<>("DelayTicks", 3, 0, 40);
    public final Setting<Integer> jitter = new Setting<>("JitterTicks", 0, 0, 10);
    public final Setting<Integer> fast = new Setting<>("CreativeRate", 5, 1, 16, v -> creative.getValue());
    public final Setting<Integer> angleStep = new Setting<>("RotationStep", 45, 5, 180);
    public final Setting<Boolean> silent = new Setting<>("RiskySilentRotation", false);
    public final Setting<Boolean> flight = new Setting<>("RiskyFlightAssist", false, v -> creative.getValue());
    public final Setting<Boolean> commands = new Setting<>("AllowSetblock", false, v -> creative.getValue());
    public final Setting<Boolean> replace = new Setting<>("ReplaceIncorrect", false);
    public final Setting<Boolean> refill = new Setting<>("Refill", true);
    public final Setting<Boolean> autoResume = new Setting<>("AutoResume", true);
    public final Setting<Integer> health = new Setting<>("PauseHealth", 6, 0, 20);
    public final Setting<Boolean> hostiles = new Setting<>("PauseHostiles", true);
    public final Setting<Bind> menuKey = new Setting<>("OpenMenu", new Bind(-1, false, false));
    public final Setting<Bind> pauseKey = new Setting<>("PauseResume", new Bind(-1, false, false));
    public final Setting<Bind> startKey = new Setting<>("StartJob", new Bind(-1, false, false));
    public final Setting<Bind> stopKey = new Setting<>("StopJob", new Bind(-1, false, false));
    public final Setting<Bind> verifyKey = new Setting<>("VerifyJob", new Bind(-1, false, false));
    public final Setting<Bind> repairKey = new Setting<>("RepairJob", new Bind(-1, false, false));
    public final Setting<Boolean> debug = new Setting<>("Debug", false);
    private final Setting<Integer> x = new Setting<>("OriginX", 0, v -> false);
    private final Setting<Integer> y = new Setting<>("OriginY", 64, v -> false);
    private final Setting<Integer> z = new Setting<>("OriginZ", 0, v -> false);
    private final Setting<Integer> turns = new Setting<>("QuarterTurns", 0, 0, 3, v -> false);

    private enum Load { Empty, Loading, Ready, Failed }
    private Load load = Load.Empty;
    private List<String> files = List.of();
    private String selected = "", message = "", appliedFallback = "";
    private Blueprint blueprint;
    private ArtPlan plan;
    private ArtJob job;
    private volatile int generation;
    private int ticks, fingerprint, pressed;
    private boolean listing, initialized, requestedMenu;
    private CompletableFuture<Void> loads = CompletableFuture.completedFuture(null);
    private CompletableFuture<Void> writes = CompletableFuture.completedFuture(null);
    private final Path folder = mc.gameDirectory.toPath().resolve("mapart");
    private final File checkpoint = new File(ConfigManager.MISC_FOLDER, "mapart.th");

    public MapArt() { super("MapArt", Category.PLAYER); }

    public static String tr(String key) { return I18n.get("mapart." + key.toLowerCase(Locale.ROOT)); }
    public List<String> files() { return files; }
    public String file() { return selected; }
    public int rotation() { return turns.getValue() * 90; }
    public ArtPlan plan() { return plan; }
    public ArtJob job() { return job; }
    public BlockPos input() { return new BlockPos(x.getValue(), y.getValue(), z.getValue()); }
    public BlockPos origin() { return plan == null ? input() : plan.origin(input(), snap.getValue()); }
    public String status() {
        if (load == Load.Loading) return tr("Loading");
        if (load == Load.Failed) return tr("Failed");
        if (job != null) return job.status();
        return !message.isBlank() ? message : tr(load.name());
    }

    public void registerLifecycle() {
        ClientPlayConnectionEvents.DISCONNECT.register((listener, client) -> onLogout());
        ClientLifecycleEvents.CLIENT_STOPPING.register(client -> {
            onLogout();
            writes.join();
        });
        refresh();
    }

    public void open() {
        if (fullNullCheck()) return;
        if (isOff()) enable();
        mc.gui.setScreen(new MapArtScreen(this));
    }

    @Override public void onEnable() {
        initialize();
    }

    public void requestMenu() {
        requestedMenu = true;
    }

    @Override public void toggle() {
        if (isOff() && !fullNullCheck()) open();
        else super.toggle();
    }

    public void initialize() {
        if (initialized || fullNullCheck()) return;
        initialized = true;
        refresh();
        int token = generation;
        String world = ArtJob.worldId();
        writes.thenApplyAsync(ignored -> {
            try {
                if (!checkpoint.isFile()) return null;
                return ConfigManager.readSnapshot(checkpoint, "MapArt");
            } catch (Exception error) {
                ThunderHack.LOGGER.warn("MapArt checkpoint", error);
                return null;
            }
        }, AsyncManager.executor).thenAccept(saved -> mc.execute(() -> {
            if (saved == null || token != generation || fullNullCheck() || !world.equals(ArtJob.worldId())) return;
            try {
                if (!world.equals(saved.get("World").getAsString())) return;
                setInput(new BlockPos(saved.get("OriginX").getAsInt(), saved.get("OriginY").getAsInt(), saved.get("OriginZ").getAsInt()));
                turns.setValueSilent(saved.get("QuarterTurns").getAsInt());
                for (Setting<Boolean> setting : List.of(mirrorX, mirrorZ, snap, foundation))
                    setting.setValueSilent(saved.get(setting.getName()).getAsBoolean());
                fallback.setValueSilent(saved.get("UnknownBlock").getAsString());
                travel.setValueSilent(Travel.valueOf(saved.get("Order").getAsString()));
                load(saved.get("File").getAsString(), saved);
            } catch (RuntimeException error) {
                ThunderHack.LOGGER.warn("Invalid MapArt checkpoint", error);
                message = tr("Failed");
            }
        }));
    }

    public void refresh() {
        if (listing) return;
        listing = true;
        CompletableFuture.supplyAsync(() -> {
            try {
                Files.createDirectories(folder);
                try (var entries = Files.list(folder)) {
                    return entries.filter(p -> Files.isRegularFile(p, LinkOption.NOFOLLOW_LINKS))
                            .map(p -> p.getFileName().toString()).filter(n -> !n.startsWith("."))
                            .sorted(String.CASE_INSENSITIVE_ORDER).toList();
                }
            } catch (IOException e) {
                throw new CompletionException(e);
            }
        }, AsyncManager.executor).whenComplete((names, error) -> mc.execute(() -> {
            listing = false;
            if (error == null) files = names;
            else {
                message = tr("Failed");
                ThunderHack.LOGGER.warn("MapArt directory", error);
            }
        }));
    }

    public void setInput(BlockPos p) {
        if (p.equals(input())) return;
        if (load == Load.Empty) generation++;
        discard();
        x.setValueSilent(p.getX());
        y.setValueSilent(p.getY());
        z.setValueSilent(p.getZ());
    }

    public void rotate(int degrees) {
        if (degrees % 90 != 0) { sendMessage(tr("Invalid")); return; }
        turns.setValue(Math.floorMod(degrees / 90, 4));
        updateTransform();
    }

    private ArtPlan.Transform transform() {
        return new ArtPlan.Transform(turns.getValue(), mirrorX.getValue(), mirrorZ.getValue(),
                foundation.getValue(), travel.is(Travel.Columns));
    }

    public void updateTransform() {
        if (load != Load.Ready) return;
        if (!appliedFallback.equals(fallback.getValue())) load(selected);
        else if (!transform().equals(plan.transform())) prepare(selected, blueprint, null);
        else if (job != null && !job.origin.equals(origin())) discard();
    }

    public void load(String name) { load(name, null); }
    private void load(String name, JsonObject saved) {
        if (name.isBlank() || name.contains("/") || name.contains("\\") || name.startsWith(".") || name.indexOf(0) >= 0) {
            sendMessage(tr("Invalid"));
            return;
        }
        prepare(name, null, saved);
    }

    private record Loaded(ArtPlan plan, int fingerprint, int cursor, ArtJob.Phase resume, BitSet bits, Map<Item, Integer> remaining) {}

    private void prepare(String name, Blueprint previous, JsonObject saved) {
        discard();
        int token = ++generation;
        selected = name;
        load = Load.Loading;
        message = "";
        plan = null;
        String substitute = fallback.getValue();
        var transform = transform();
        // Coalesce rapid file/transform changes instead of queuing multiple full-size decoded models.
        loads = loads.handleAsync((ignored, previousError) -> {
            if (generation != token) return (Loaded)null;
            try {
                var source = previous == null ? Blueprint.read(folder.resolve(name), substitute) : previous;
                var built = ArtPlan.build(source, transform);
                BitSet bits = new BitSet();
                var remaining = new HashMap<>(built.materials());
                int fingerprint = signature(built);
                int resumeAt = -1;
                ArtJob.Phase resume = ArtJob.Phase.Building;
                if (saved != null && saved.get("Signature").getAsInt() == fingerprint) {
                    resumeAt = saved.get("Cursor").getAsInt();
                    if (saved.has("Resume")) resume = ArtJob.Phase.valueOf(saved.get("Resume").getAsString());
                    bits = BitSet.valueOf(Base64.getUrlDecoder().decode(saved.get("Progress").getAsString()));
                    if (bits.length() > built.cells().size()) throw new IOException("Invalid checkpoint");
                    for (int i = bits.nextSetBit(0); i >= 0; i = bits.nextSetBit(i + 1)) {
                        var state = built.cells().get(i).state();
                        if (state != null) remaining.merge(state.getBlock().asItem(), -1, Integer::sum);
                    }
                }
                return new Loaded(built, fingerprint, resumeAt, resume, bits, remaining);
            } catch (IOException e) {
                throw new CompletionException(e);
            }
        }, AsyncManager.executor).whenComplete((result, error) -> mc.execute(() -> {
            if (token != generation || fullNullCheck()) return;
            if (error != null) {
                load = Load.Failed;
                ThunderHack.LOGGER.warn("MapArt load failed: {}", name, error);
                sendMessage(tr("Failed") + " " + name);
                return;
            }
            plan = result.plan;
            fingerprint = result.fingerprint;
            blueprint = plan.source();
            appliedFallback = substitute;
            load = Load.Ready;
            if (!blueprint.unknown().isEmpty()) {
                message = tr("Unknown") + " " + blueprint.unknown().size() + " • " + blueprint.unknown().iterator().next();
                sendMessage(message);
            }
            if (result.cursor >= 0) {
                job = new ArtJob(this, plan, origin());
                job.restore(result.cursor, result.resume, result.bits, result.remaining);
            }
            updateTransform();
        })).handle((result, failure) -> null);
    }

    private static int signature(ArtPlan plan) {
        int hash = 1;
        for (var cell : plan.cells())
            hash = 31 * hash + cell.pos().hashCode() + (cell.state() == null ? -1 : net.minecraft.world.level.block.Block.getId(cell.state()));
        return hash;
    }

    public void checkpoint() {
        if (job == null) return;
        var current = job;
        boolean clear = current.phase() == ArtJob.Phase.Stopped || current.phase() == ArtJob.Phase.Done;
        var json = Managers.CONFIG.getModuleObject(this);
        var values = json.getAsJsonObject(getName());
        values.addProperty("File", selected);
        values.addProperty("World", current.world());
        values.addProperty("Cursor", current.cursor());
        values.addProperty("Resume", current.resumeMode().name());
        values.addProperty("Order", travel.getValue().name());
        values.addProperty("UnknownBlock", fallback.getValue());
        values.addProperty("Signature", fingerprint);
        BitSet bits = current.snapshot();
        writes = writes.thenRunAsync(() -> {
            try {
                if (clear) Files.deleteIfExists(checkpoint.toPath());
                else {
                    values.addProperty("Progress", Base64.getUrlEncoder().encodeToString(bits.toByteArray()));
                    ConfigManager.saveSnapshot(checkpoint, json);
                }
            } catch (Exception error) {
                ThunderHack.LOGGER.warn("MapArt save failed", error);
                mc.execute(() -> sendMessage(tr("SaveError")));
            }
        }, AsyncManager.executor);
    }

    private void discard() {
        if (job != null) job.stop();
        job = null;
    }

    public void action(String name) {
        if (fullNullCheck()) return;
        if (name.equals("reset")) {
            generation++;
            discard();
            load = Load.Empty;
            selected = message = "";
            blueprint = null;
            plan = null;
            return;
        }
        if (name.equals("status")) { sendMessage(status()); return; }
        updateTransform();
        if (plan == null) { sendMessage(status()); return; }
        if (job == null) job = new ArtJob(this, plan, origin());
        switch (name) {
            case "start" -> job.start();
            case "stop" -> job.stop();
            case "pause" -> job.pause("");
            case "resume" -> job.resume();
            case "verify" -> job.verify();
            case "repair" -> job.repair();
            default -> sendMessage(tr("Invalid"));
        }
    }

    @Override public void onUpdate() {
        initialize();
        if (requestedMenu) {
            requestedMenu = false;
            open();
        }
        if (++ticks % 60 == 0) refresh();
        int keys = (isKeyPressed(menuKey) ? 1 : 0) | (isKeyPressed(pauseKey) ? 2 : 0)
                | (isKeyPressed(startKey) ? 4 : 0) | (isKeyPressed(stopKey) ? 8 : 0)
                | (isKeyPressed(verifyKey) ? 16 : 0) | (isKeyPressed(repairKey) ? 32 : 0);
        int down = keys & ~pressed;
        pressed = keys;
        if (mc.gui.screen() == null && down != 0) {
            if ((down & 8) != 0) action("stop");
            else if ((down & 1) != 0) open();
            else if ((down & 2) != 0 && job != null) action(job.active() ? "pause" : "resume");
            else if ((down & 4) != 0) action("start");
            else if ((down & 16) != 0) action("verify");
            else if ((down & 32) != 0) action("repair");
        }
        updateTransform();
        if (job != null) {
            job.tick();
            if (job.active() && ticks % 100 == 0) checkpoint();
        }
    }

    @EventHandler public void input(EventKeyboardInput event) {
        if (job != null) job.move();
    }

    @Override public void onDisable() {
        if (job != null) job.pause("");
    }

    @Override public void onLogout() {
        onDisable();
        generation++;
        job = null;
        blueprint = null;
        plan = null;
        initialized = requestedMenu = false;
        selected = message = "";
        load = Load.Empty;
    }

    @Override public void onUnload() { onLogout(); }

    @Override public void onRender3D(PoseStack stack) {
        if (!fullNullCheck() && plan != null && preview.getValue()
                && (job == null || job.world().equals(ArtJob.worldId()))) ArtPreview.draw(plan, origin(), job);
    }

    @Override public void onRender2D(GuiGraphicsExtractor context) {
        if (job != null && mc.gui.screen() == null && !fullNullCheck()) ArtPreview.hud(context, job);
    }
}
