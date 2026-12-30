package thunder.hack.utility.mapart;

import net.minecraft.core.BlockPos;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.storage.LevelResource;
import thunder.hack.ThunderHack;
import thunder.hack.core.manager.client.AsyncManager;
import thunder.hack.features.modules.player.MapArt;
import thunder.hack.utility.mapart.ArtPlacement.Result;
import thunder.hack.utility.mapart.ArtVerifier.Difference;

import java.util.*;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ThreadLocalRandom;

import static thunder.hack.features.modules.Module.mc;
import static thunder.hack.features.modules.player.MapArt.tr;

public final class ArtJob {
    public enum Phase {
        Ready, Building, Waiting, Paused, Verifying, Comparing, Repairing, Review, Done, Stopped;

        boolean allows(Phase next) {
            if (next == Stopped) return true;
            return switch (this) {
                case Ready, Stopped, Done -> next == Building || next == Verifying;
                case Building, Repairing -> next == Paused || next == Waiting || next == Verifying;
                case Waiting -> next == Building || next == Repairing || next == Paused || next == Verifying;
                case Paused -> next == Building || next == Repairing || next == Verifying;
                case Verifying -> next == Comparing || next == Paused;
                case Comparing -> next == Review || next == Done || next == Paused || next == Building || next == Repairing;
                case Review -> next == Repairing || next == Building || next == Verifying;
            };
        }
    }

    private final MapArt options;
    public final ArtPlan plan;
    public final BlockPos origin;
    private final ArtPlacement placement;
    private ArtTravel travel;
    private MapArt.Travel mode;
    private int destinationIndex, missingCursor;
    private final String world;
    private Phase phase = Phase.Ready, previous = Phase.Building;
    private BitSet correct = new BitSet(), repair;
    private final Map<Integer, Long> pending = new LinkedHashMap<>();
    private Map<Integer, Difference> differences = Map.of();
    private List<Integer> indices = List.of();
    private Map<Item, Integer> remaining;
    private ArtVerifier verifier;
    private long tick, next, elapsed, lastProgress, epoch;
    private int cursor, count, skipped, sent, previousCount, rounds;
    private final int[] window = new int[24];
    private int first = -1, end;
    private Item required;
    private String detail = "";
    private BlockPos destination;
    private double arrivalDistanceSq;

    public ArtJob(MapArt options, ArtPlan plan, BlockPos origin) {
        this.options = options;
        this.plan = plan;
        this.origin = origin;
        world = worldId();
        placement = new ArtPlacement(options);
        mode = options.travel.getValue();
        travel = ArtTravel.create(options);
        remaining = new HashMap<>(plan.materials());
    }

    public static String worldId() {
        var server = mc.getSingleplayerServer();
        var data = mc.getCurrentServer();
        String id = server != null ? server.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().toString()
                : data == null ? "local" : data.ip;
        return id + "/" + mc.level.dimension().identifier();
    }

    public Phase phase() { return phase; }
    public int count() { return count; }
    public int cursor() { return cursor; }
    public String world() { return world; }
    public int errors() { return indices.size(); }
    public boolean mismatch(int i) { return differences.containsKey(i); }
    public boolean confirmed(int i) { return correct.get(i); }
    public BitSet snapshot() { return (BitSet)correct.clone(); }
    public boolean active() {
        return switch (phase) {
            case Building, Repairing, Waiting, Verifying, Comparing -> true;
            default -> false;
        };
    }

    public String error(int row) {
        if (row < 0 || row >= indices.size()) return "";
        int index = indices.get(row);
        return origin.offset(plan.cells().get(index).pos()).toShortString() + "  " + tr(differences.get(index).name());
    }

    private void change(Phase nextPhase) {
        if (!phase.allows(nextPhase)) throw new IllegalStateException(phase + " -> " + nextPhase);
        if (options.debug.getValue()) ThunderHack.LOGGER.info("MapArt {} -> {} at {}", phase, nextPhase, cursor);
        phase = nextPhase;
        if (phase != Phase.Building && phase != Phase.Repairing) {
            placement.release();
            travel.stop();
            destination = null;
        }
        options.checkpoint();
    }

    public Phase resumeMode() {
        return switch (phase) {
            case Paused, Waiting -> previous;
            case Verifying, Comparing, Review -> Phase.Verifying;
            case Repairing -> Phase.Repairing;
            default -> Phase.Building;
        };
    }

    public void restore(int index, Phase resume, BitSet bits, Map<Item, Integer> rest) {
        if (phase != Phase.Ready) return;
        correct = bits;
        remaining = rest;
        count = correct.cardinality();
        cursor = Math.clamp(index, 0, plan.cells().size());
        previousCount = count;
        previous = resume == Phase.Repairing || resume == Phase.Building ? resume : Phase.Verifying;
        if (previous == Phase.Repairing) {
            repair = (BitSet)bits.clone();
            repair.flip(0, plan.cells().size());
        }
        phase = Phase.Paused;
    }

    public void start() {
        if (active() || phase == Phase.Paused || !world.equals(worldId())) return;
        cursor = count = previousCount = skipped = rounds = sent = 0;
        elapsed = next = end = 0;
        lastProgress = tick;
        pending.clear();
        correct = new BitSet();
        repair = null;
        differences = Map.of();
        indices = List.of();
        detail = "";
        remaining = new HashMap<>(plan.materials());
        change(Phase.Building);
    }

    public void pause(String why) {
        if (!active()) return;
        epoch++;
        if (phase != Phase.Waiting) previous = phase == Phase.Comparing ? Phase.Verifying : phase;
        detail = why;
        change(Phase.Paused);
    }

    public void resume() {
        if (!world.equals(worldId())) {
            options.sendMessage(tr("World"));
            return;
        }
        if (phase != Phase.Paused && phase != Phase.Waiting && phase != Phase.Review) return;
        if (phase == Phase.Review) {
            repair();
            return;
        }
        detail = "";
        if (previous == Phase.Verifying) verify();
        else change(previous);
    }

    public void stop() {
        epoch++;
        pending.clear();
        verifier = null;
        detail = "";
        change(Phase.Stopped);
    }

    public void verify() {
        if (phase == Phase.Verifying || phase == Phase.Comparing || !world.equals(worldId())) return;
        pending.clear();
        detail = "";
        verifier = new ArtVerifier(plan, origin);
        next = tick + 6;
        change(Phase.Verifying);
    }

    public void repair() {
        if (phase != Phase.Review || !world.equals(worldId())) return;
        cursor = skipped = rounds = 0;
        previousCount = count;
        lastProgress = tick;
        detail = "";
        change(Phase.Repairing);
    }

    private void compare() {
        var batch = verifier;
        verifier = null;
        change(Phase.Comparing);
        long version = ++epoch;
        CompletableFuture.supplyAsync(() -> {
            var report = batch.diff();
            BitSet diff = new BitSet(plan.cells().size());
            report.differences().keySet().forEach(diff::set);
            var list = List.copyOf(report.differences().keySet());
            return (Runnable) () -> {
                if (epoch != version || phase != Phase.Comparing) return;
                differences = report.differences();
                indices = list;
                correct = report.correct();
                remaining = report.remaining();
                repair = diff;
                count = correct.cardinality();
                skipped = indices.size();
                if (skipped == 0) {
                    detail = "";
                    change(Phase.Done);
                } else {
                    detail = error(0);
                    change(Phase.Review);
                }
                options.sendMessage(status());
            };
        }, AsyncManager.executor).whenComplete((apply, failure) -> mc.execute(() -> {
            if (failure == null) apply.run();
            else if (epoch == version) {
                ThunderHack.LOGGER.warn("MapArt verification failed", failure);
                pause(tr("Failed"));
            }
        }));
    }

    private void mark(int index) {
        if (correct.get(index)) return;
        correct.set(index);
        count++;
        lastProgress = tick;
        var state = plan.cells().get(index).state();
        if (state != null) remaining.computeIfPresent(state.getBlock().asItem(), (k, n) -> Math.max(0, n - 1));
    }

    private void confirm() {
        for (Iterator<Map.Entry<Integer, Long>> it = pending.entrySet().iterator(); it.hasNext();) {
            var entry = it.next();
            if (entry.getValue() > tick) break;
            var cell = plan.cells().get(entry.getKey());
            BlockPos p = origin.offset(cell.pos());
            if (ArtPlacement.check(p) == null && mc.level.getBlockState(p) == cell.state()) mark(entry.getKey());
            else skipped++;
            it.remove();
        }
    }

    // A close, full-height block can hide every face behind it. Order a bounded run of
    // equal-height targets back-to-front without moving supports above their dependants.
    private int nextCell() {
        if (phase == Phase.Repairing) return cursor;
        if (cursor >= first && cursor < end) return window[cursor - first];
        first = cursor;
        end = cursor;
        BlockPos eye = mc.player.blockPosition().subtract(origin);
        int y = plan.cells().get(cursor).pos().getY();
        while (end < plan.cells().size() && end - first < window.length) {
            BlockPos pos = plan.cells().get(end).pos();
            if (pos.getY() != y) break;
            int slot = end - first;
            double distance = pos.distSqr(eye);
            if (distance <= 20) {
                while (slot > 0) {
                    double prior = plan.cells().get(window[slot - 1]).pos().distSqr(eye);
                    if (prior >= distance && prior <= 20) break;
                    window[slot] = window[slot - 1];
                    slot--;
                }
            }
            window[slot] = end++;
        }
        return window[0];
    }

    public void tick() {
        if (!active() || mc.isPaused()) return;
        if (!world.equals(worldId()) || !mc.player.isAlive() || mc.player.isSpectator()) {
            pause(tr("World"));
            return;
        }
        tick++;
        if (phase == Phase.Verifying) {
            if (tick >= next && verifier.sample(System.nanoTime() + 1_500_000L)) compare();
            return;
        }
        if (phase == Phase.Comparing) return;
        if (phase == Phase.Waiting) {
            if (options.autoResume.getValue() && tick % 10 == 0 && ArtPlacement.available(required) > 0) {
                resume();
                return;
            }
            // Refine the shortage only after pausing. Already-built cells later in the queue cost nothing.
            long deadline = System.nanoTime() + 1_000_000L;
            int limit = Math.min(missingCursor + 256, plan.cells().size());
            while (missingCursor < limit && System.nanoTime() < deadline) {
                int i = missingCursor++;
                if (correct.get(i)) continue;
                var cell = plan.cells().get(i);
                if (cell.state() == null) continue;
                var pos = origin.offset(cell.pos());
                if (ArtPlacement.check(pos) == null && mc.level.getBlockState(pos) == cell.state()) mark(i);
            }
            if (options.autoResume.getValue() && remaining.getOrDefault(required, 0) == 0) resume();
            return;
        }
        if (mc.player.getHealth() <= options.health.getValue() || options.hostiles.getValue() && tick % 10 == 1
                && !mc.level.getEntitiesOfClass(Monster.class, mc.player.getBoundingBox().inflate(8)).isEmpty()) {
            pause(tr("Danger"));
            return;
        }
        if (mc.gui.screen() != null && !(mc.gui.screen() instanceof thunder.hack.gui.misc.MapArtScreen)
                || mc.player.isUsingItem() || mc.gameMode == null) {
            travel.stop();
            return;
        }
        if (mode != options.travel.getValue()) {
            travel.stop();
            mode = options.travel.getValue();
            travel = ArtTravel.create(options);
            destination = null;
        }
        if (destination != null && mc.player.distanceToSqr(Vec3.atCenterOf(destination)) <= arrivalDistanceSq
                && ArtPlacement.check(destination) == null) {
            cursor = destinationIndex;
            end = 0;
            destination = null;
            travel.stop();
        }
        confirm();
        elapsed++;
        if (tick < next) return;
        int budget = placement.creative() ? options.fast.getValue() : options.rate.getValue();
        long deadline = System.nanoTime() + 1_500_000L;
        for (int attempts = 0; attempts < 192 && budget > 0 && System.nanoTime() < deadline; attempts++) {
            if (phase == Phase.Repairing) {
                int bit = repair.nextSetBit(cursor);
                cursor = bit < 0 ? plan.cells().size() : bit;
            }
            if (cursor >= plan.cells().size()) {
                if (!pending.isEmpty()) return;
                if (count < plan.cells().size() && (count > previousCount || rounds == 0 ||
                        destination != null && tick - lastProgress < 400)) {
                    cursor = skipped = 0;
                    end = 0;
                    previousCount = count;
                    rounds++;
                    return;
                }
                verify();
                return;
            }
            int index = nextCell();
            if (correct.get(index) || pending.containsKey(index)) {
                cursor++;
                continue;
            }
            var cell = plan.cells().get(index);
            BlockPos pos = origin.offset(cell.pos());
            required = cell.state() == null ? null : cell.state().getBlock().asItem();
            Result result = placement.tryPlace(pos, cell.state());
            if (options.debug.getValue() && result != Result.Reach && result != Result.Unloaded)
                ThunderHack.LOGGER.info("MapArt {} at {}", result, pos);
            switch (result) {
                case Correct -> {
                    mark(index);
                    cursor++;
                }
                case Sent -> {
                    pending.put(index, tick + 5);
                    cursor++;
                    sent++;
                    budget--;
                    destination = null;
                    travel.stop();
                    detail = "";
                    int delay = options.delay.getValue() + ThreadLocalRandom.current().nextInt(options.jitter.getValue() + 1);
                    next = tick + delay;
                    // Delay separates bursts. The per-tick budget still caps every burst.
                }
                case Turning, Mining -> {
                    destination = null;
                    travel.stop();
                    return;
                }
                case Missing -> {
                    missingCursor = 0;
                    previous = phase;
                    change(Phase.Waiting);
                    options.sendMessage(status());
                    return;
                }
                case Permission, Inventory -> {
                    pause(tr(result.name()));
                    options.sendMessage(status());
                    return;
                }
                default -> {
                    // Inside nominal reach a completed neighbor can still obscure the support.
                    // Walk alongside that cell until the exposed strip is actually visible.
                    double approach = result == Result.Face ? 1.65 : 9;
                    if ((result == Result.Reach || result == Result.Unloaded || result == Result.Face)
                            && mc.player.distanceToSqr(Vec3.atCenterOf(pos)) > approach && destination == null
                            && !options.travel.is(MapArt.Travel.Stationary)) {
                        destination = pos;
                        arrivalDistanceSq = approach;
                        destinationIndex = index;
                    }
                    if (skipped == 0 || result == Result.Occupied || result == Result.Unknown)
                        detail = tr(result.name()) + " " + pos.toShortString();
                    skipped++;
                    cursor++;
                }
            }
        }
    }

    public void move() {
        if (destination != null && mode == options.travel.getValue() && (phase == Phase.Building || phase == Phase.Repairing)
                && mc.gui.screen() == null && mc.player != null && mc.level != null && mc.player.isAlive()
                && world.equals(worldId()) && !mc.isPaused()) travel.move(destination);
    }

    public String status() {
        int total = plan.cells().size();
        int progress = phase == Phase.Verifying ? verifier.cursor : count;
        String suffix = phase == Phase.Waiting && required != null ? tr("Missing") + " " + ArtPlan.item(required)
                + " ×" + Math.max(0, remaining.getOrDefault(required, 0) - ArtPlacement.available(required)) : detail;
        return tr(phase.name()) + "  " + progress + "/" + total + "  " + (100L * progress / total) + "%  " + suffix;
    }

    public String speed() {
        double rate = elapsed == 0 ? 0 : 20.0 * sent / elapsed;
        return String.format(Locale.ROOT, "%.1f/s   ETA %s   %s %d   %s", rate,
                rate == 0 ? "—" : (int)((plan.cells().size() - count) / rate) + "s",
                tr("Skipped"), skipped, required == null ? "" : ArtPlan.item(required));
    }
}
