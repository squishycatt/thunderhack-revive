package smoke;

import java.lang.reflect.Field;
import net.fabricmc.fabric.api.client.gametest.v1.FabricClientGameTest;
import net.fabricmc.fabric.api.client.gametest.v1.context.ClientGameTestContext;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.renderer.ItemInHandRenderer;
import net.minecraft.core.particles.ExplosionParticleInfo;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.protocol.game.ClientboundExplodePacket;
import net.minecraft.network.protocol.game.ClientboundPlayerPositionPacket;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.world.entity.PositionMoveRotation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.random.WeightedList;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.component.DataComponents;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import thunder.hack.core.manager.client.ModuleManager;
import thunder.hack.features.modules.Module;
import thunder.hack.gui.mainmenu.MainMenuScreen;
import thunder.hack.injection.accesors.IExplosionS2CPacket;
import thunder.hack.injection.accesors.IPlayerPositionLookS2CPacket;
import thunder.hack.injection.accesors.ISPacketEntityVelocity;
import thunder.hack.setting.Setting;
import org.lwjgl.glfw.GLFW;
import java.util.Optional;
import java.util.Set;

public final class FeatureAudit implements FabricClientGameTest {
    private static void require(boolean passed, String message) {
        if (!passed) throw new AssertionError(message);
    }

    private static void mark(String message) {
        System.out.println("REVIVE_VISUAL_TEST " + message);
    }

    private static Field field(Class<?> owner, String name) {
        try {
            var field = owner.getDeclaredField(name);
            field.setAccessible(true);
            return field;
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    @SuppressWarnings("unchecked")
    private static <T> T read(Field field, Object owner) {
        try {
            return (T) field.get(owner);
        } catch (ReflectiveOperationException e) {
            throw new AssertionError(e);
        }
    }

    private static void setBooleanField(Class<?> owner, String name, Object target, boolean value) {
        try {
            field(owner, name).setBoolean(target, value);
        } catch (IllegalAccessException e) {
            throw new AssertionError(e);
        }
    }

    @Override
    public void runTest(ClientGameTestContext test) {
        test.waitForScreen(MainMenuScreen.class);
        try (var world = test.worldBuilder().create()) {
            test.waitFor(mc -> mc.player != null && mc.level != null && mc.gui.screen() == null);
            test.runOnClient(mc -> {
                require(thunder.hack.core.Managers.MODULE.modules.stream().anyMatch(m -> m instanceof thunder.hack.features.modules.combat.BowPop), "BowPop registered");
                require(thunder.hack.core.Managers.MODULE.modules.stream().anyMatch(m -> m instanceof thunder.hack.features.modules.misc.ChorusExploit), "ChorusExploit registered");
                require(thunder.hack.core.Managers.MODULE.modules.stream().anyMatch(m -> m instanceof thunder.hack.features.modules.misc.EbatteSratte), "EbatteSratte registered");
                require(thunder.hack.core.Managers.MODULE.modules.stream().anyMatch(m -> m instanceof thunder.hack.features.modules.misc.NoCommentExploit), "NoCommentExploit registered");
                require(thunder.hack.core.Managers.MODULE.modules.stream().anyMatch(m -> m instanceof thunder.hack.features.modules.movement.PacketFly), "PacketFly registered");
                require(thunder.hack.core.Managers.MODULE.modules.stream().anyMatch(m -> m instanceof thunder.hack.features.modules.misc.Spammer), "Spammer registered");
                require(thunder.hack.core.Managers.MODULE.modules.stream().anyMatch(m -> m instanceof thunder.hack.features.modules.client.UnHook), "UnHook registered");
                require(thunder.hack.core.Managers.MODULE.modules.stream().anyMatch(m -> m instanceof thunder.hack.features.modules.movement.Velocity), "Velocity registered");
                require(thunder.hack.core.Managers.MODULE.modules.stream().anyMatch(m -> m instanceof thunder.hack.features.modules.combat.LiquidAura), "LiquidAura registered");
                require(thunder.hack.core.Managers.MODULE.modules.stream().anyMatch(m -> m instanceof thunder.hack.features.modules.movement.LiquidTargetStrafe), "LiquidTargetStrafe registered");
                require(thunder.hack.core.Managers.MODULE.modules.stream().anyMatch(m -> m instanceof thunder.hack.features.modules.combat.ElytraTarget), "ElytraTarget registered");
                require(thunder.hack.core.Managers.MODULE.get("MaceAura") == ModuleManager.maceAura, "MaceAura registered");
                require(thunder.hack.core.Managers.MODULE.get("SpearAura") == ModuleManager.spearAura, "SpearAura registered");

                int settingCount = 0;
                for (Module module : thunder.hack.core.Managers.MODULE.modules) {
                    require(module.getName() != null && !module.getName().isBlank(), "module name");
                    require(net.minecraft.locale.Language.getInstance().has(module.getDescription()),
                            "missing description: " + module.getDescription());
                    for (Class<?> owner = module.getClass(); owner != null && owner != Object.class; owner = owner.getSuperclass()) {
                        for (Field settingField : owner.getDeclaredFields()) {
                            if (!Setting.class.isAssignableFrom(settingField.getType())) continue;
                            settingField.setAccessible(true);
                            Setting<?> setting = (Setting<?>) read(settingField, module);
                            require(setting != null, "null setting in " + module.getName());
                            require(setting.getValue() != null, "null value in " + module.getName() + "." + settingField.getName());
                            settingCount++;
                        }
                    }
                }
                mark("modules=" + thunder.hack.core.Managers.MODULE.modules.size() + " settings=" + settingCount);

                var motion = new ClientboundSetEntityMotionPacket(0, new Vec3(1, 2, 3));
                ((ISPacketEntityVelocity) (Object) motion).setMovement(new Vec3(4, 5, 6));
                require(motion.movement().equals(new Vec3(4, 5, 6)), "entity motion accessor");

                var rotation = new PositionMoveRotation(Vec3.ZERO, Vec3.ZERO, 0, 0);
                var position = new ClientboundPlayerPositionPacket(1, rotation, Set.of());
                ((IPlayerPositionLookS2CPacket) (Object) position).setChange(position.change().withRotation(10, 20));
                require(position.change().yRot() == 10 && position.change().xRot() == 20, "position accessor");

                var explosion = new ClientboundExplodePacket(Vec3.ZERO, 1f, 0, Optional.of(new Vec3(1, 2, 3)),
                        ParticleTypes.EXPLOSION, SoundEvents.GENERIC_EXPLODE,
                        WeightedList.of(new ExplosionParticleInfo(ParticleTypes.EXPLOSION, 1f, 1f)));
                ((IExplosionS2CPacket) (Object) explosion).setPlayerKnockback(Optional.empty());
                require(explosion.playerKnockback().isEmpty(), "explosion accessor");
            });
            var server = world.getServer();
            server.runCommand("item replace entity @a weapon.mainhand with minecraft:diamond_sword");
            test.waitTicks(15);
            test.runOnClient(mc -> {
                ModuleManager.animations.enable();
                ModuleManager.extraTab.enable();
                ModuleManager.aspectRatio.ratio.setValue(1.4f);
                ModuleManager.aspectRatio.enable();
                ModuleManager.soundESP.enable();
                ModuleManager.noRender.enable();
                ModuleManager.noRender.explosions.setValue(true);
                require(mc.particleEngine.createParticle(net.minecraft.core.particles.ParticleTypes.EXPLOSION,0,0,0,0,0,0)==null,"explosion filter");
            });
            test.waitTicks(4);
            test.runOnClient(mc -> {
                var renderer = mc.gameRenderer.itemInHandRenderer;
                require(((ItemStack) read(field(ItemInHandRenderer.class, "mainHandItem"), renderer)).is(Items.DIAMOND_SWORD),
                        "main hand starts with the sword");
                mc.player.getInventory().setItem(1, new ItemStack(Items.GOLDEN_APPLE));
                mc.player.getInventory().setSelectedSlot(1);
            });
            test.waitTicks(4);
            test.runOnClient(mc -> {
                var renderer = mc.gameRenderer.itemInHandRenderer;
                require(((ItemStack) read(field(ItemInHandRenderer.class, "mainHandItem"), renderer)).is(Items.GOLDEN_APPLE),
                        "main hand item changes with Animations enabled");
                mc.player.getInventory().setSelectedSlot(0);
            });
            test.waitTicks(4);
            for (var mode : thunder.hack.features.modules.render.Animations.Mode.values()) {
                test.runOnClient(mc -> {
                    ModuleManager.animations.mode.setValue(mode);
                    mc.player.swing(net.minecraft.world.InteractionHand.MAIN_HAND);
                    for (var arm : net.minecraft.world.entity.HumanoidArm.values()) {
                        var pose = new com.mojang.blaze3d.vertex.PoseStack();
                        ModuleManager.animations.renderSwordAnimation(pose,0f,.45f,0f,arm);
                        require(pose.last().pose().isFinite(),"invalid transform "+mode);
                    }
                });
                test.waitTicks(4);
            }
            mark("16 animation modes and explosion filter passed");
            test.takeScreenshot("hands");
            test.runOnClient(mc -> {
                var button = new thunder.hack.gui.clickui.ModuleButton(ModuleManager.xray);
                button.setX(12);
                button.setY(20);
                button.setWidth(100);
                button.setHeight(16);
                button.setOpen(true);
                var elements = button.getElements();
                require(elements.size() > 5, "xray settings test setup");
                var hidden = elements.get(elements.size() - 1);
                hidden.setX(12);
                hidden.setY(100);
                hidden.setWidth(100);
                hidden.setHeight(13);
                try { field(thunder.hack.gui.clickui.AbstractElement.class, "hovered").setBoolean(hidden, true); }
                catch (IllegalAccessException error) { throw new AssertionError(error); }
                boolean before = (boolean) hidden.getSetting().getValue();
                button.setClipBounds(0, 60);
                button.mouseClicked(20, 104, 0);
                require((boolean) hidden.getSetting().getValue() == before, "offscreen setting received click");
                button.setClipBounds(0, 200);
                button.mouseClicked(20, 104, 0);
                require((boolean) hidden.getSetting().getValue() != before, "visible setting click");
            });
            mark("ClickGUI offscreen setting click isolation passed");
            test.runOnClient(mc -> {
                ModuleManager.animations.disable();
                ModuleManager.extraTab.disable();
                ModuleManager.aspectRatio.disable();
                ModuleManager.soundESP.disable();
                ModuleManager.noRender.disable();
            });
            test.waitTicks(8);
            var screen = test.computeOnClient(mc -> {
                ModuleManager.tooltips.enable();
                var id = new net.minecraft.world.level.saveddata.maps.MapId(147);
                var data = net.minecraft.world.level.saveddata.maps.MapItemSavedData.createFresh(0,0,(byte)0,false,false,mc.level.dimension());
                for(int y=0;y<128;y++) for(int x=0;x<128;x++) data.setColor(x,y,(byte)(x>y?18:50));
                mc.level.overrideMapData(id,data);
                var stack = new ItemStack(Items.FILLED_MAP);
                stack.set(DataComponents.MAP_ID,id);
                mc.player.getInventory().setItem(0, stack);
                var inventory = new InventoryScreen(mc.player);
                mc.gui.setScreen(inventory);
                return inventory;
            });
            test.waitTicks(4);
            test.runOnClient(mc -> {
                var slot = screen.getMenu().getSlot(36);
                int x = (Integer) read(field(AbstractContainerScreen.class, "leftPos"), screen) + slot.x + 8;
                int y = (Integer) read(field(AbstractContainerScreen.class, "topPos"), screen) + slot.y + 8;
                try {
                    field(net.minecraft.client.MouseHandler.class,"xpos").setDouble(mc.mouseHandler,x/net.minecraft.client.MouseHandler.getScaledXPos(mc.getWindow(),1.0));
                    field(net.minecraft.client.MouseHandler.class,"ypos").setDouble(mc.mouseHandler,y/net.minecraft.client.MouseHandler.getScaledYPos(mc.getWindow(),1.0));
                } catch (Exception e) { throw new RuntimeException(e); }
            });
            test.waitTicks(6);
            test.takeScreenshot("map");
            test.runOnClient(mc -> { mc.gui.setScreen(null); ModuleManager.tooltips.disable(); });
            server.runCommand("fill -5 120 -5 5 120 8 minecraft:stone");
            server.runCommand("tp @a 0.5 121 0.5 0 7");
            server.runCommand("summon minecraft:end_crystal 0.5 121 5.5");
            test.runOnClient(mc -> {
                ModuleManager.chams.crystals.setValue(true);
                ModuleManager.chams.enable();
                ModuleManager.noBob.enable();
                ModuleManager.portalInventory.enable();
            });
            for (var mode : thunder.hack.features.modules.render.Chams.CMode.values()) {
                test.runOnClient(mc -> ModuleManager.chams.crystalMode.setValue(mode));
                test.waitTicks(8);
                test.takeScreenshot("crystal"+mode);
            }
            test.runOnClient(mc -> {
                ModuleManager.chams.disable();
                ModuleManager.noBob.disable();
                ModuleManager.portalInventory.disable();
            });

            // ---- Visual option visibility and config persistence audit ----
            test.runOnClient(mc -> {
                var oldEsp = ModuleManager.aura.esp.getValue();
                ModuleManager.aura.esp.setValue(thunder.hack.features.modules.combat.Aura.ESP.ThunderHack);
                ModuleManager.aura.targetEspGroup.getValue().setExtended(true);
                require(ModuleManager.aura.targetEspOpacity.isVisible(), "TargetESP opacity visibility");
                ModuleManager.aura.targetEspUseHudColor.setValue(false);
                require(ModuleManager.aura.targetEspColor1.isVisible(), "TargetESP color visibility");
                ModuleManager.aura.targetEspUseHudColor.setValue(true);
                ModuleManager.aura.targetEspGroup.getValue().setExtended(false);
                ModuleManager.aura.esp.setValue(oldEsp);

                float original = ModuleManager.aura.targetEspOpacity.getValue();
                ModuleManager.aura.targetEspOpacity.setValue(0.37f);
                thunder.hack.core.Managers.CONFIG.save("revive-audit");
                ModuleManager.aura.targetEspOpacity.setValue(original);
                thunder.hack.core.Managers.CONFIG.loadModuleOnly("revive-audit", ModuleManager.aura);
                require(Math.abs(ModuleManager.aura.targetEspOpacity.getValue() - 0.37f) < 0.001f, "config persistence for new setting");
                ModuleManager.aura.targetEspOpacity.setValue(original);
                mark("visual options and config persistence passed");
            });

            // ---- ClickGUI interaction and layout audit ----
            test.runOnClient(mc -> {
                ModuleManager.clickGui.closeAnimation.setValue(false);
                ModuleManager.clickGui.scrollMode.setValue(thunder.hack.features.modules.client.ClickGui.scrollModeEn.New);
                mc.gui.setScreen(thunder.hack.gui.clickui.ClickGUI.getClickGui());
            });
            test.waitTicks(4);
            test.runOnClient(mc -> {
                var category = (thunder.hack.gui.clickui.Category) thunder.hack.gui.clickui.ClickGUI.windows.stream()
                        .filter(w -> w.getName().equals("Combat")).findFirst().orElseThrow();
                @SuppressWarnings("unchecked")
                var buttons = (java.util.List<thunder.hack.gui.clickui.AbstractButton>) read(
                        field(thunder.hack.gui.clickui.Category.class, "buttons"), category);
                var button = buttons.stream()
                        .filter(b -> b instanceof thunder.hack.gui.clickui.ModuleButton mb && mb.module == ModuleManager.aura)
                        .map(b -> (thunder.hack.gui.clickui.ModuleButton) b).findFirst().orElseThrow();
                setBooleanField(thunder.hack.gui.clickui.ModuleButton.class, "hovered", button, true);
                button.mouseClicked((int) button.getX() + 2, (int) button.getY() + 2, 1);
                require(button.isOpen(), "RMB opens module settings");
                require(!button.getElements().isEmpty(), "module settings present");
            });
            test.waitTicks(12);
            test.runOnClient(mc -> {
                var category = (thunder.hack.gui.clickui.Category) thunder.hack.gui.clickui.ClickGUI.windows.stream()
                        .filter(w -> w.getName().equals("Combat")).findFirst().orElseThrow();
                require(category.getButtonsHeight() > ModuleManager.clickGui.catHeight.getValue(), "long list test setup");
                var gui = (thunder.hack.gui.clickui.ClickGUI) mc.gui.screen();
                double mouseX = category.getX() + category.getWidth() / 2;
                double mouseY = category.getY() + category.getHeight() + 30;
                try {
                    field(net.minecraft.client.MouseHandler.class, "xpos").setDouble(mc.mouseHandler,
                            mouseX / net.minecraft.client.MouseHandler.getScaledXPos(mc.getWindow(), 1.0));
                    field(net.minecraft.client.MouseHandler.class, "ypos").setDouble(mc.mouseHandler,
                            mouseY / net.minecraft.client.MouseHandler.getScaledYPos(mc.getWindow(), 1.0));
                } catch (Exception e) {
                    throw new AssertionError(e);
                }
                gui.mouseScrolled(mouseX, mouseY, 0, -10000);
            });
            test.waitTicks(4);
            test.runOnClient(mc -> {
                var category = (thunder.hack.gui.clickui.Category) thunder.hack.gui.clickui.ClickGUI.windows.stream()
                        .filter(w -> w.getName().equals("Combat")).findFirst().orElseThrow();
                double expected = Math.min(0f, ModuleManager.clickGui.catHeight.getValue() - (float) category.getButtonsHeight());
                mark("clickgui scroll offset=" + category.moduleOffset + " expected=" + expected
                        + " buttons=" + category.getButtonsHeight() + " cat=" + category.catHeight
                        + " max=" + ModuleManager.clickGui.catHeight.getValue());
                require(Math.abs(category.moduleOffset - expected) < 8f, "scroll reaches last setting");
            });
            test.runOnClient(mc -> {
                var category = (thunder.hack.gui.clickui.Category) thunder.hack.gui.clickui.ClickGUI.windows.stream()
                        .filter(w -> w.getName().equals("Combat")).findFirst().orElseThrow();
                category.moduleOffset = 0f;
                ModuleManager.itemESP.enable();
            });
            test.waitTicks(4);
            test.takeScreenshot("clickgui");
            test.runOnClient(mc -> {
                var category = (thunder.hack.gui.clickui.Category) thunder.hack.gui.clickui.ClickGUI.windows.stream()
                        .filter(w -> w.getName().equals("Render")).findFirst().orElseThrow();
                @SuppressWarnings("unchecked")
                var buttons = (java.util.List<thunder.hack.gui.clickui.AbstractButton>) read(
                        field(thunder.hack.gui.clickui.Category.class, "buttons"), category);
                var button = buttons.stream()
                        .filter(b -> b instanceof thunder.hack.gui.clickui.ModuleButton mb && mb.module == ModuleManager.itemESP)
                        .map(b -> (thunder.hack.gui.clickui.ModuleButton) b).findFirst().orElseThrow();
                setBooleanField(thunder.hack.gui.clickui.ModuleButton.class, "hovered", button, true);
                if (!button.isOpen()) button.mouseClicked((int) button.getX() + 2, (int) button.getY() + 2, 1);
                require(button.isOpen(), "RMB opens ItemESP");
            });
            test.waitTicks(8);
            test.runOnClient(mc -> {
                var category = (thunder.hack.gui.clickui.Category) thunder.hack.gui.clickui.ClickGUI.windows.stream()
                        .filter(w -> w.getName().equals("Render")).findFirst().orElseThrow();
                @SuppressWarnings("unchecked")
                var buttons = (java.util.List<thunder.hack.gui.clickui.AbstractButton>) read(
                        field(thunder.hack.gui.clickui.Category.class, "buttons"), category);
                var button = buttons.stream()
                        .filter(b -> b instanceof thunder.hack.gui.clickui.ModuleButton mb && mb.module == ModuleManager.itemESP)
                        .map(b -> (thunder.hack.gui.clickui.ModuleButton) b).findFirst().orElseThrow();
                category.moduleOffset = -button.offsetY + 6f;
            });
            test.waitTicks(3);
            test.takeScreenshot("clickgui_settings");
            var combat = test.computeOnClient(mc -> (thunder.hack.gui.clickui.Category)
                    thunder.hack.gui.clickui.ClickGUI.windows.stream()
                            .filter(w -> w.getName().equals("Combat")).findFirst().orElseThrow());
            var maceButton = test.computeOnClient(mc -> {
                var buttons = (java.util.List<?>) read(field(thunder.hack.gui.clickui.Category.class, "buttons"), combat);
                for (Object button : buttons)
                    if (button instanceof thunder.hack.gui.clickui.ModuleButton mb) mb.setOpen(false);
                return buttons.stream().filter(b -> b instanceof thunder.hack.gui.clickui.ModuleButton mb
                                && mb.module == ModuleManager.maceAura)
                        .map(thunder.hack.gui.clickui.ModuleButton.class::cast).findFirst().orElseThrow();
            });
            test.waitTicks(8);
            test.runOnClient(mc -> {
                setBooleanField(thunder.hack.gui.clickui.ModuleButton.class, "hovered", maceButton, true);
                maceButton.mouseClicked((int) maceButton.getX() + 2, (int) maceButton.getY() + 2, 1);
                require(maceButton.isOpen() && maceButton.getElements().size() >= 17, "MaceAura settings");
            });
            test.waitTicks(8);
            test.runOnClient(mc -> combat.moduleOffset = -maceButton.target_offset + 20);
            test.waitTicks(5);
            // Expanded rows get their final height on the first frame inside the scissor.
            test.runOnClient(mc -> {
                combat.moduleOffset = -maceButton.target_offset + 20;
                ModuleManager.clickGui.descriptions.setValue(false);
            });
            test.waitTicks(5);
            test.takeScreenshot("maceaura");
            test.runOnClient(mc -> ModuleManager.clickGui.descriptions.setValue(true));
            test.runOnClient(mc -> {
                var gui = (thunder.hack.gui.clickui.ClickGUI) mc.gui.screen();
                boolean handled = gui.keyPressed(new net.minecraft.client.input.KeyEvent(GLFW.GLFW_KEY_ESCAPE, 0, 0));
                require(handled, "Esc handled");
                require(mc.gui.screen() != gui, "Esc closes ClickGUI");
            });
            test.runOnClient(mc -> mc.gui.setScreen(thunder.hack.gui.clickui.ClickGUI.getClickGui()));
            test.waitTicks(2);
            test.runOnClient(mc -> {
                var gui = (thunder.hack.gui.clickui.ClickGUI) mc.gui.screen();
                var bind = ModuleManager.clickGui.getBind();
                int key = bind.isMouse() ? GLFW.GLFW_KEY_P : bind.getKey();
                boolean handled = gui.keyPressed(new net.minecraft.client.input.KeyEvent(key, 0, 0));
                require(handled, "bind handled");
                require(mc.gui.screen() != gui, "bind closes ClickGUI");
                ModuleManager.clickGui.closeAnimation.setValue(true);
                ModuleManager.clickGui.scrollMode.setValue(thunder.hack.features.modules.client.ClickGui.scrollModeEn.Old);
            });
            MapArtAudit.run(test, server::runCommand);
            int oldNoFallMode = test.computeOnClient(mc -> java.util.Arrays.asList(ModuleManager.noFall.mode.getModes())
                    .indexOf(ModuleManager.noFall.mode.currentEnumName()));
            // Both modules used to suppress aerial attacks even when no movement keys were held.
            test.runOnClient(mc -> {
                var mode = ModuleManager.noFall.mode;
                mode.setEnumByNumber(java.util.Arrays.asList(mode.getModes()).indexOf("Items"));
                ModuleManager.noFall.enable();
                ModuleManager.strafe.enable();
            });
            try {
                MaceAuraAudit.run(test, server::runCommand);
                mark("MaceAura target lock, player and mob filters, grounded guard, ground and Elytra smash, rocket use and equipment restoration passed");
                SpearAuraAudit.run(test, server::runCommand);
                mark("SpearAura target lock, spear damage, slot restoration and Elytra flight passed");
                CombatAudit.run(test, server::runCommand);
                mark("Spear ground stab, ElytraTarget steering, crystal friend protection and explosion passed");
            } finally {
                test.runOnClient(mc -> {
                    ModuleManager.strafe.disable();
                    ModuleManager.noFall.disable();
                    ModuleManager.noFall.mode.setEnumByNumber(oldNoFallMode);
                });
            }
            AuraAudit.run(test, server::runCommand);
            mark("Aura wall, axe damage, slot restore and target handoff passed");
            NoFallAudit.run(test, server);
            mark("NoFall survival control, short jump, water recovery and cobweb passed");
            if (net.fabricmc.loader.api.FabricLoader.getInstance().isModLoaded("meteor-client")) {
                MeteorAudit.run(test, server);
                mark("Meteor module toggles and empty-inventory drop passed");
            }
        }
        test.runOnClient(mc -> {
            var menu = MainMenuScreen.getInstance();
            menu.confirm = true;
            try {
                mc.gui.setScreen(new TitleScreen());
            } finally {
                menu.confirm = true;
            }
        });
        test.waitForScreen(TitleScreen.class); mark("PASSED");
    }
}
