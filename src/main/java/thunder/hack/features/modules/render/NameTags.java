package thunder.hack.features.modules.render;

import net.minecraft.ChatFormatting;
import net.fabricmc.fabric.api.client.rendering.v1.level.LevelExtractionEvents;
import net.minecraft.client.renderer.entity.state.AvatarRenderState;
import net.minecraft.world.entity.player.Player;
import thunder.hack.features.modules.Module;
import thunder.hack.utility.render.Render3DEngine;
import thunder.hack.setting.Setting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.core.component.DataComponents;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.projectile.Projectile;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.ShulkerBoxBlock;
import net.minecraft.world.level.block.entity.SpawnerBlockEntity;
import net.minecraft.world.scores.DisplaySlot;
import net.minecraft.world.phys.Vec3;
import thunder.hack.core.Managers;
import thunder.hack.core.manager.client.ModuleManager;
import thunder.hack.features.modules.client.HudEditor;
import thunder.hack.features.modules.misc.NameProtect;
import thunder.hack.gui.font.FontRenderers;
import thunder.hack.setting.impl.ColorSetting;
import thunder.hack.utility.render.Render2DEngine;
import thunder.hack.injection.accesors.SpawnerDelayAccessor;
import java.util.Map;

public class NameTags extends Module {
    public NameTags() {
        super("NameTags", Category.RENDER);
        LevelExtractionEvents.END_EXTRACTION.register(context -> {
            if (!isEnabled() || fullNullCheck()) return;
            for (var state : context.levelState().entityRenderStates) {
                if (state instanceof AvatarRenderState avatar
                        && mc.level.getEntity(avatar.id) instanceof Player player
                        && shouldDrawLabel(player)) {
                    avatar.nameTag = null;
                }
            }
        });
    }
    private final Setting<Boolean> self = new Setting<>("Self", false);
    private final Setting<Float> scale = new Setting<>("Scale", 1f, 0.1f, 10f);
    private final Setting<Boolean> resize = new Setting<>("Resize", false);
    private final Setting<Float> height = new Setting<>("Height", 2f, 0.1f, 10f);
    private final Setting<Boolean> gamemode = new Setting<>("Gamemode", false);
    private final Setting<Boolean> spawners = new Setting<>("SpawnerNameTag", false);
    private final Setting<Boolean> entityOwner = new Setting<>("EntityOwner", false);
    private final Setting<Boolean> ping = new Setting<>("Ping", false);
    private final Setting<Boolean> hp = new Setting<>("HP", true);
    private final Setting<Boolean> distance = new Setting<>("Distance", true);
    private final Setting<Boolean> pops = new Setting<>("TotemPops", true);
    private final Setting<OutlineColor> outline = new Setting<>("OutlineType", OutlineColor.New);
    private final Setting<OutlineColor> friendOutline = new Setting<>("FriendOutline", OutlineColor.None);
    private final Setting<ColorSetting> outlineColor = new Setting<>("OutlineColor", new ColorSetting(0x80000000));
    private final Setting<ColorSetting> friendOutlineColor = new Setting<>("FriendOutlineColor", new ColorSetting(0x80000000));
    private final Setting<Boolean> enchantss = new Setting<>("Enchants", true);
    private final Setting<Boolean> onlyHands = new Setting<>("OnlyHands", false, v -> enchantss.getValue());
    private final Setting<Boolean> funtimeHp = new Setting<>("FunTimeHp", false);
    private final Setting<Boolean> ignoreBots = new Setting<>("IgnoreBots", false);
    private final Setting<Boolean> potions = new Setting<>("Potions", true);
    private final Setting<Boolean> shulkers = new Setting<>("Shulkers", true);
    private final Setting<ColorSetting> fillColorA = new Setting<>("Fill", new ColorSetting(0x80000000));
    private final Setting<ColorSetting> fillColorF = new Setting<>("FriendFill", new ColorSetting(0x80000000));
    private final Setting<Font> font = new Setting<>("FontMode", Font.Fancy);
    private final Setting<Armor> armorMode = new Setting<>("ArmorMode", Armor.Full);
    private final Setting<Health> health = new Setting<>("Health", Health.Number);


    public static int getEntityPing(Player p) {
        var info = mc.getConnection() == null ? null : mc.getConnection().getPlayerInfo(p.getUUID());
        return info == null ? 0 : info.getLatency();
    }
    public String getHealthColor(float hp) {
        return (hp > 15 ? ChatFormatting.GREEN : hp > 7 ? ChatFormatting.YELLOW : ChatFormatting.RED).toString();
    }
    public enum Font {
        Fancy, Fast
    }

    public enum Armor {
        None, Full, Durability
    }

    public enum Health {
        Number, Hearts, Dots
    }

    private enum OutlineColor {
        Sync, Custom, None, New
    }

    private static final EquipmentSlot[] SLOTS = { EquipmentSlot.OFFHAND, EquipmentSlot.FEET,
            EquipmentSlot.LEGS, EquipmentSlot.CHEST, EquipmentSlot.HEAD, EquipmentSlot.MAINHAND };
    private static final Map<String, String> ENCHANTS = Map.of("blast_protection", "B", "protection", "P",
            "sharpness", "S", "efficiency", "E", "unbreaking", "U", "power", "PO", "thorns", "T");

    private boolean shouldDrawLabel(Player player) {
        return !player.isRemoved() && !mc.gui.hud.isHidden()
                && (player != mc.player || self.getValue() && !mc.options.getCameraType().isFirstPerson())
                && (!ignoreBots.getValue() || getEntityPing(player) > 0);
    }

    private float healthOf(Player player) {
        if (funtimeHp.getValue() || mc.getCurrentServer() != null && mc.getCurrentServer().ip.contains("funtime")) {
            var board = mc.level.getScoreboard();
            var objective = board.getDisplayObjective(DisplaySlot.BELOW_NAME);
            if (objective != null) {
                var score = board.getPlayerScoreInfo(player, objective);
                if (score != null) return score.value();
            }
        }
        return player.getHealth() + player.getAbsorptionAmount();
    }

    private String label(Player player, float range, float life, boolean friend) {
        var text = new StringBuilder();
        if (ping.getValue()) {
            int ms = getEntityPing(player);
            text.append(ms <= 60 ? ChatFormatting.GREEN : ms < 120 ? ChatFormatting.YELLOW : ChatFormatting.RED)
                    .append(ms).append("ms ").append(ChatFormatting.WHITE);
        }
        if (gamemode.getValue()) {
            var info = mc.getConnection() == null ? null : mc.getConnection().getPlayerInfo(player.getUUID());
            text.append(info == null ? "[BOT] " : switch (info.getGameMode()) {
                case CREATIVE -> "[C] ";
                case SURVIVAL -> "[S] ";
                case ADVENTURE -> "[A] ";
                case SPECTATOR -> "[SP] ";
            });
        }
        boolean hide = ModuleManager.nameProtect.isEnabled() && (player == mc.player || friend && NameProtect.hideFriends.getValue());
        text.append(hide ? NameProtect.getCustomName() : player.getDisplayName().getString());
        if (hp.getValue() && health.is(Health.Number))
            text.append(' ').append(getHealthColor(life)).append(Math.round(life * 100) / 100f);
        if (distance.getValue()) text.append(ChatFormatting.WHITE).append(' ').append(Math.round(range * 10) / 10f).append('m');
        int count = pops.getValue() ? Managers.COMBAT.getPops(player) : 0;
        if (count > 0) text.append(ChatFormatting.RESET).append(' ').append(count);
        return text.toString();
    }

    @Override
    public void onRender2D(GuiGraphicsExtractor g) {
        if (fullNullCheck() || mc.gui.hud.isHidden()) return;
        float delta = Render3DEngine.getTickDelta();
        for (Player player : mc.level.players()) {
            if (!shouldDrawLabel(player)) continue;
            Vec3 pos = Render3DEngine.worldSpaceToScreenSpace(player.getPosition(delta).add(0, height.getValue(), 0));
            if (pos.z <= 0 || pos.z >= 1) continue;
            float range = mc.player.distanceTo(player);
            float size = scale.getValue() / (resize.getValue() ? Math.max(1f, range) : 1f);
            if (pos.x < -160 * size || pos.x > g.guiWidth() + 160 * size
                    || pos.y < -40 * size || pos.y > g.guiHeight() + 200 * size) continue;
            boolean friend = Managers.FRIEND.isFriend(player);
            float life = healthOf(player);
            g.pose().pushMatrix();
            try {
                g.pose().translate((float) pos.x, (float) pos.y - 6.5f);
                g.pose().scale(size, size);
                int halfWidth = drawLabel(g, label(player, range, life, friend), friend);
                if (Managers.TELEMETRY.isOnline(player.getGameProfile().name()))
                    g.blit(RenderPipelines.GUI_TEXTURED, thunder.hack.utility.render.TextureStorage.miniLogo,
                            -halfWidth - 12, -6, 0, 0, 11, 11, 11, 11);
                if (hp.getValue() && health.not(Health.Number)) drawHealth(g, player, life);
                int top = drawEquipment(g, player);
                if (potions.getValue() && !player.getActiveEffects().isEmpty()) {
                    int x = -player.getActiveEffects().size() * 9;
                    top -= 19;
                    for (var effect : player.getActiveEffects()) {
                        var id = effect.getEffect().unwrapKey().orElseThrow().identifier();
                        g.blit(RenderPipelines.GUI_TEXTURED, id.withPath(path -> "textures/mob_effect/" + path + ".png"),
                                x, top, 0, 0, 16, 16, 16, 16);
                        x += 18;
                    }
                }
                if (shulkers.getValue() && !drawShulker(g, player.getMainHandItem(), top))
                    drawShulker(g, player.getOffhandItem(), top);
            } finally {
                g.pose().popMatrix();
            }
        }
        if (spawners.getValue()) {
            for (var block : StorageEsp.renderSnapshot()) {
                if (!(block instanceof SpawnerBlockEntity spawner) || block.isRemoved()) continue;
                var logic = spawner.getSpawner();
                var mob = logic.getOrCreateDisplayEntity(mc.level, block.getBlockPos());
                if (mob == null) continue;
                int ticks = ((SpawnerDelayAccessor) logic).thunderhack$getSpawnDelay();
                String time = ticks == 20 && logic.getSpin() == 0 && logic.getOSpin() == 0
                        ? "loot!" : String.format(java.util.Locale.ROOT, "%.1fs", ticks / 20f);
                drawExtra(g, Vec3.atCenterOf(block.getBlockPos()).add(0, 1, 0), mob.getName().getString() + " " + time);
            }
        }
        if (entityOwner.getValue()) {
            for (var entity : mc.level.entitiesForRendering()) {
                if (entity instanceof net.minecraft.world.entity.animal.equine.AbstractHorse horse && horse.getOwnerReference() != null) {
                    var uuid = horse.getOwnerReference().getUUID();
                    var info = mc.getConnection() == null ? null : mc.getConnection().getPlayerInfo(uuid);
                    drawExtra(g, horse.getPosition(delta).add(0, horse.getBbHeight() + .3, 0),
                            info == null ? uuid.toString() : info.getProfile().name());
                    continue;
                }
                var owner = entity instanceof Projectile shot ? shot.getOwner()
                        : entity instanceof TamableAnimal pet ? pet.getOwner() : null;
                if (owner != null) drawExtra(g, entity.getPosition(delta).add(0, entity.getBbHeight() + .3, 0),
                        owner.getDisplayName().getString());
            }
        }
    }

    private void drawExtra(GuiGraphicsExtractor g, Vec3 point, String name) {
        Vec3 pos = Render3DEngine.worldSpaceToScreenSpace(point);
        if (pos.z <= 0 || pos.z >= 1) return;
        g.pose().pushMatrix();
        try {
            g.pose().translate((float) pos.x, (float) pos.y);
            drawLabel(g, name, false);
        } finally {
            g.pose().popMatrix();
        }
    }

    private int drawLabel(GuiGraphicsExtractor g, String text, boolean friend) {
        boolean fancy = font.is(Font.Fancy);
        int half = (int) Math.ceil((fancy ? FontRenderers.sf_bold.getStringWidth(text) : mc.font.width(text)) / 2f) + 2;
        var fill = (friend ? fillColorF : fillColorA).getValue().getColorObject();
        var border = (friend ? friendOutlineColor : outlineColor).getValue().getColorObject();
        var style = (friend ? friendOutline : outline).getValue();
        if (style == OutlineColor.New) {
            Render2DEngine.drawRectWithOutline(g.pose(), -half, -6, half * 2, 11, fill, border);
        } else {
            g.fill(-half, -6, half, 5, fill.getRGB());
            if (style == OutlineColor.Custom) g.outline(-half - 1, -7, half * 2 + 2, 13, border.getRGB());
            if (style == OutlineColor.Sync) {
                g.fill(-half - 1, -7, half + 1, -6, HudEditor.getColor(270).getRGB());
                g.fill(-half - 1, 5, half + 1, 6, HudEditor.getColor(0).getRGB());
                g.fill(-half - 1, -6, -half, 5, HudEditor.getColor(180).getRGB());
                g.fill(half, -6, half + 1, 5, HudEditor.getColor(90).getRGB());
            }
        }
        if (fancy) FontRenderers.sf_bold.drawString(g.pose(), text, 2 - half, -3, -1);
        else g.text(mc.font, text, 2 - half, -4, -1, false);
        return half;
    }

    private int drawEquipment(GuiGraphicsExtractor g, Player player) {
        int top = -9;
        if (armorMode.is(Armor.None)) return top;
        boolean full = armorMode.is(Armor.Full);
        for (int i = 0; i < SLOTS.length; i++) {
            boolean hand = i == 0 || i == SLOTS.length - 1;
            if (hand && !full) continue;
            ItemStack item = player.getItemBySlot(SLOTS[i]);
            if (item.isEmpty()) continue;
            int x = i * 18 - 53;
            int y = full ? -26 : -16;
            if (full) {
                g.item(item, x, y);
                g.itemDecorations(mc.font, item, x, y);
            } else if (item.isDamageableItem()) {
                int percent = 100 * (item.getMaxDamage() - item.getDamageValue()) / item.getMaxDamage();
                smallText(g, percent + "%", x + 8, y, percent < 33 ? 0xFFFF5555 : percent < 66 ? 0xFFFFFF55 : 0xFF55FF55);
            }
            if (enchantss.getValue() && (hand || !onlyHands.getValue())) {
                for (var entry : item.getEnchantments().entrySet()) {
                    var key = entry.getKey().unwrapKey();
                    if (key.isEmpty()) continue;
                    String shortName = ENCHANTS.get(key.get().identifier().getPath());
                    if (shortName == null) continue;
                    y -= 8;
                    String level = shortName + entry.getIntValue();
                    if (font.is(Font.Fancy)) FontRenderers.sf_bold.drawCenteredString(g.pose(), level, x + 8, y, -1);
                    else smallText(g, level, x + 8, y, -1);
                }
            }
            top = Math.min(top, y - 2);
        }
        return top;
    }

    private void smallText(GuiGraphicsExtractor g, String text, int x, int y, int color) {
        g.pose().pushMatrix();
        try {
            g.pose().translate(x, y);
            g.pose().scale(.7f, .7f);
            g.text(mc.font, text, -mc.font.width(text) / 2, 0, color);
        } finally {
            g.pose().popMatrix();
        }
    }

    private boolean drawShulker(GuiGraphicsExtractor g, ItemStack stack, int top) {
        if (!(stack.getItem() instanceof BlockItem item) || !(item.getBlock() instanceof ShulkerBoxBlock)) return false;
        var data = stack.get(DataComponents.CONTAINER);
        if (data == null) return false;
        int y = top - 59;
        g.fill(-83, y - 2, 83, y + 56, 0xDF251E31);
        var items = data.allItemsCopyStream().limit(27).iterator();
        for (int i = 0; i < 27; i++) {
            int left = -81 + i % 9 * 18;
            int row = y + i / 9 * 18;
            g.fill(left, row, left + 17, row + 17, 0x664F4264);
            if (!items.hasNext()) continue;
            var content = items.next();
            if (content.isEmpty()) continue;
            g.item(content, left, row);
            g.itemDecorations(mc.font, content, left, row);
        }
        return true;
    }

    private void drawHealth(GuiGraphicsExtractor g, Player player, float life) {
        int normal = Math.max(0, (int) Math.ceil(life - player.getAbsorptionAmount()));
        int slots = Math.clamp((int) Math.ceil(Math.max(player.getMaxHealth(), life) / 2), 1, 50);
        for (int i = 0; i < slots; i++) {
            int x = (i % 10) * 9 - Math.min(10, slots) * 9 / 2;
            int y = 7 + (i / 10) * 10;
            boolean gold = i * 2 >= normal;
            int points = Math.clamp((int) Math.ceil(life) - 2 * i, 0, 2);
            if (health.is(Health.Dots)) {
                g.fill(x, y, x + 7, y + 5, 0xAA151515);
                if (points > 0) g.fill(x, y, x + (points == 2 ? 7 : 3), y + 5,
                        gold ? 0xFFFFCC33 : life > 15 ? 0xFF55FF55 : life > 7 ? 0xFFFFFF55 : 0xFFFF5555);
            } else {
                g.blitSprite(RenderPipelines.GUI_TEXTURED, Identifier.parse("hud/heart/container"), x, y, 9, 9);
                if (points > 0) g.blitSprite(RenderPipelines.GUI_TEXTURED,
                        Identifier.parse("hud/heart/" + (gold ? "absorbing_" : "") + (points == 1 ? "half" : "full")), x, y, 9, 9);
            }
        }
    }
}
