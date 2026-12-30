package thunder.hack.gui.misc;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import thunder.hack.features.modules.player.MapArt;
import thunder.hack.features.modules.client.HudEditor;
import thunder.hack.setting.Setting;
import thunder.hack.utility.mapart.ArtJob;
import thunder.hack.utility.mapart.ArtPlan;
import thunder.hack.utility.render.Render2DEngine;

import java.util.ArrayList;
import java.util.List;

import static thunder.hack.features.modules.Module.mc;
import static thunder.hack.features.modules.player.MapArt.tr;

public final class MapArtScreen extends Screen {
    private enum Page { Build, Files, Materials, Differences, Options }
    private final MapArt art;
    private Page page = Page.Build;
    private final EditBox[] fields = new EditBox[3];
    private final List<Button> entries = new ArrayList<>();
    private int left, top, span, offset;
    private Button start, file;
    private boolean valid = true;
    private BlockPos displayed;

    public MapArtScreen(MapArt art) {
        super(Component.literal("MapArt"));
        this.art = art;
    }

    @Override public boolean isPauseScreen() { return false; }
    @Override public void extractBackground(GuiGraphicsExtractor graphics, int x, int y, float tick) {
        // Keep the 3D preview visible outside the panel.
    }

    private Button button(int row, int slot, int slots, String text, Runnable click) {
        int x = left + span * slot / slots;
        int w = left + span * (slot + 1) / slots - x - 2;
        return addRenderableWidget(new Action(x, top + row, w, text, click));
    }

    private final class Action extends Button {
        Action(int x, int y, int w, String label, Runnable click) {
            super(x, y, w, 17, Component.literal(font.plainSubstrByWidth(label, w - 5)), b -> click.run(), DEFAULT_NARRATION);
        }

        @Override protected void extractContents(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta) {
            int x = getX(), y = getY(), right = x + getWidth();
            boolean hot = active && isHoveredOrFocused();
            String label = getMessage().getString();
            boolean selected = active && (this == start || label.startsWith("✓"));
            int accent = HudEditor.getColor(y).getRGB() | 0xff000000;
            int color = hot ? 0xff3d4656 : selected ? 0xff2e3b48 : active ? 0xff242a34 : 0xff1a1e26;
            graphics.fill(x + 1, y, right - 1, y + 17, color);
            graphics.fill(x, y + 1, right, y + 16, color);
            if (selected || hot) graphics.fill(x, y + 2, x + 2, y + 15, accent);
            graphics.centeredText(font, label, x + getWidth() / 2, y + 5, active ? 0xfff1f5ff : 0xff768194);
        }
    }

    private void page(Page next) {
        page = next;
        offset = 0;
        rebuildWidgets();
    }

    private void toggle(int row, int col, int n, String key, Setting<Boolean> setting) {
        button(row, col, n, (setting.getValue() ? "✓ " : "· ") + tr(key), () -> {
            setting.setValue(!setting.getValue());
            art.updateTransform();
            rebuildWidgets();
        });
    }

    private void cycle(int row, int col, String key, Setting<Integer> setting, int step) {
        button(row, col, 3, tr(key) + " " + setting.getValue(), () -> {
            int value = setting.getValue() + step;
            setting.setValue(value > setting.getMax() ? setting.getMin() : value);
            rebuildWidgets();
        });
    }

    private void update() {
        try {
            int x = Integer.parseInt(fields[0].getValue()), y = Integer.parseInt(fields[1].getValue()),
                    z = Integer.parseInt(fields[2].getValue());
            valid = Math.abs((long)x) <= 30000000 && Math.abs((long)z) <= 30000000 && Math.abs((long)y) <= 1000000;
            if (valid) art.setInput(displayed = new BlockPos(x, y, z));
        } catch (NumberFormatException incomplete) {
            valid = false;
        }
    }

    private void position(BlockPos pos) {
        art.setInput(pos);
        valid = true;
        rebuildWidgets();
    }

    @Override protected void init() {
        entries.clear();
        span = Math.min(484, width - 18);
        left = (width - span) / 2;
        top = (height - 224) / 2;
        if (page == Page.Options) {
            toggle(21, 0, 3, "Creative", art.creative);
            toggle(21, 1, 3, "Silent", art.silent);
            toggle(21, 2, 3, "Replace", art.replace);
            toggle(40, 0, 3, "Refill", art.refill);
            toggle(40, 1, 3, "Auto", art.autoResume);
            toggle(40, 2, 3, "Foundation", art.foundation);
            cycle(59, 0, "Rate", art.rate, 1);
            cycle(59, 1, "Delay", art.delay, 1);
            cycle(59, 2, "Jitter", art.jitter, 1);
            cycle(78, 0, "Step", art.angleStep, 5);
            cycle(78, 1, "Health", art.health, 1);
            toggle(78, 2, 3, "Hostiles", art.hostiles);
            button(97, 0, 2, tr(art.travel.getValue().name()), () -> {
                var values = MapArt.Travel.values();
                art.travel.setValue(values[(art.travel.getValue().ordinal() + 1) % values.length]);
                art.updateTransform();
                rebuildWidgets();
            });
            toggle(97, 1, 2, "Preview", art.preview);
            if (art.creative.getValue()) {
                cycle(116, 0, "Fast", art.fast, 1);
                toggle(116, 1, 3, "Flight", art.flight);
                toggle(116, 2, 3, "Commands", art.commands);
            }
            button(202, 0, 1, tr("Back"), () -> page(Page.Build));
        } else if (page != Page.Build) {
            for (int i = 0; i < 9; i++) {
                int row = i;
                entries.add(button(21 + i * 19, 0, 1, "", () -> {
                    int index = offset + row;
                    if (page == Page.Files && index < art.files().size()) {
                        art.load(art.files().get(index));
                        page(Page.Build);
                    }
                }));
            }
            button(202, 0, 4, "◀", () -> scroll(-9));
            button(202, 1, 4, "▶", () -> scroll(9));
            button(202, 2, 4, tr("Refresh"), art::refresh);
            button(202, 3, 4, tr("Back"), () -> page(Page.Build));
            rows();
        } else {
            valid = true;
            file = button(18, 0, 2, tr("Files"), () -> { art.refresh(); page(Page.Files); });
            button(18, 2, 4, tr("Refresh"), art::refresh);
            button(18, 3, 4, tr("Options"), () -> page(Page.Options));
            BlockPos p = displayed = art.input();
            int[] coords = {p.getX(), p.getY(), p.getZ()};
            for (int i = 0; i < 3; i++) {
                EditBox field = new EditBox(font, left + i * span / 3 + 12, top + 50,
                        span / 3 - 17, 15, Component.literal("XYZ".substring(i, i + 1)));
                field.setMaxLength(10);
                field.setValue(Integer.toString(coords[i]));
                fields[i] = addRenderableWidget(field);
                field.setResponder(value -> update());
            }
            button(69, 0, 3, tr("Feet"), () -> {
                if (mc.player != null) position(mc.player.blockPosition());
            });
            button(69, 1, 3, tr("Look"), () -> {
                if (mc.hitResult instanceof BlockHitResult hit && hit.getType() == HitResult.Type.BLOCK)
                    position(hit.getBlockPos());
            });
            toggle(69, 2, 3, "Snap", art.snap);
            button(88, 0, 4, "↻ " + art.rotation() + "°", () -> { art.rotate(art.rotation() + 90); rebuildWidgets(); });
            toggle(88, 1, 4, "MirrorX", art.mirrorX);
            toggle(88, 2, 4, "MirrorZ", art.mirrorZ);
            toggle(88, 3, 4, "Preview", art.preview);
            button(132, 0, 2, tr("Materials"), () -> page(Page.Materials));
            button(132, 1, 2, tr("Differences"), () -> page(Page.Differences));
            String[] actions = {"start", "pause", "resume", "stop", "verify", "repair", "reset"};
            for (int i = 0; i < actions.length; i++) {
                String action = actions[i];
                Button b = button(i < 4 ? 181 : 201, i % 4, 4, tr(action), () -> {
                    if (valid || action.equals("reset") || action.equals("stop") || action.equals("pause"))
                        art.action(action);
                    if (action.equals("start") && valid && !art.travel.is(MapArt.Travel.Stationary)) onClose();
                    if (action.equals("reset")) rebuildWidgets();
                });
                if (i == 0) start = b;
            }
            button(201, 3, 4, tr("Close"), this::onClose);
        }
    }

    private int length() {
        return switch (page) {
            case Files -> art.files().size();
            case Materials -> art.plan() == null ? 0 : art.plan().materials().size();
            case Differences -> art.job() == null ? 0 : art.job().errors();
            default -> 0;
        };
    }

    private void scroll(int step) {
        offset = Math.clamp(offset + step, 0, Math.max(0, length() - 9));
        rows();
    }

    @Override public boolean mouseScrolled(double x, double y, double horizontal, double vertical) {
        if (entries.isEmpty()) return super.mouseScrolled(x, y, horizontal, vertical);
        scroll(vertical < 0 ? 1 : -1);
        return true;
    }

    private void rows() {
        if (entries.isEmpty()) return;
        offset = Math.min(offset, Math.max(0, length() - 9));
        for (int i = 0; i < entries.size(); i++) {
            Button button = entries.get(i);
            int index = offset + i;
            button.visible = index < length();
            if (!button.visible) continue;
            String value = switch (page) {
                case Files -> art.files().get(index);
                case Differences -> art.job().error(index);
                case Materials -> art.plan().materials().entrySet().stream().skip(index).findFirst()
                        .map(e -> ArtPlan.item(e.getKey()) + " ×" + e.getValue()).orElse("");
                default -> "";
            };
            button.setMessage(Component.literal(font.plainSubstrByWidth(value, span - 10)));
        }
    }

    @Override public void tick() {
        if (page == Page.Build && !art.input().equals(displayed)) rebuildWidgets();
        rows();
    }

    private void line(GuiGraphicsExtractor g, int row, String text, int color) {
        g.text(font, font.plainSubstrByWidth(text, span), left, top + row, color);
    }

    @Override public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float delta) {
        Render2DEngine.beginFrame(g);
        try {
            Render2DEngine.drawFlatHudBase(g.pose(), left - 6, top - 4, span + 10, 230, 5);
        } finally {
            Render2DEngine.endFrame();
        }
        g.fill(left - 4, top - 2, left + span + 2, top + 223, 0xe0131720);
        line(g, 4, "MapArt  /  " + (page == Page.Build ? tr("Origin") : tr(page.name()))
                + (page == Page.Files ? "  •  mapart/" : "") + (entries.isEmpty() ? "" : "   " + length()), 0xff8ad9ff);
        if (page == Page.Build) {
            file.setMessage(Component.literal(font.plainSubstrByWidth(art.file().isEmpty() ? tr("Files") : art.file(), span / 2 - 8)));
            for (int i = 0; i < 3; i++) g.text(font, "XYZ".substring(i, i + 1), left + i * span / 3, top + 53, 0xffffffff);
            ArtPlan p = art.plan();
            ArtJob job = art.job();
            start.active = valid && p != null && (job == null || !job.active() && job.phase() != ArtJob.Phase.Paused);
            if (p != null) {
                line(g, 38, p.source().format() + " • " + p.size().toShortString() + " • " + p.cells().size() + " • "
                        + tr(p.staircase() ? "Stairs" : "Flat") + " • " + p.materials().size() + " " + tr("Materials")
                        + (p.helpers() == 0 ? "" : "  +" + p.helpers()), 0xffc7cfdf);
                line(g, 119, p.bounds(art.origin()), 0xffc7cfdf);
            } else line(g, 38, tr("Folder"), 0xffc7cfdf);
            line(g, 108, tr("Origin") + "  " + art.origin().toShortString(), 0xff8ad9ff);
            line(g, 153, valid ? art.status() : tr("Invalid"), 0xffffffff);
            if (job == null && p != null) {
                var summary = new java.util.StringJoiner("   ");
                p.materials().entrySet().stream().limit(4).forEach(e -> summary.add(ArtPlan.item(e.getKey()) + " ×" + e.getValue()));
                line(g, 165, summary.toString(), 0xffc7cfdf);
            }
            if (job != null) {
                line(g, 165, job.speed(), 0xffc7cfdf);
                g.fill(left, top + 176, left + span * job.count() / p.cells().size(), top + 178, 0xff71d6bd);
            }
        } else if (page == Page.Options) {
            line(g, 143, tr("Risk"), 0xffffcc83);
            line(g, 157, tr("TravelHint"), 0xffc7cfdf);
            line(g, 171, tr("ShadeHint"), 0xffc7cfdf);
        } else if (length() == 0) line(g, 30, page == Page.Files ? tr("Folder") : "—", 0xffc7cfdf);
        super.extractRenderState(g, mouseX, mouseY, delta);
    }
}
