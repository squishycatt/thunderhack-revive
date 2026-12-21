package thunder.hack.injection;

import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.KeyEvent;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.inventory.ContainerInput;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;
import thunder.hack.core.manager.client.ModuleManager;
import thunder.hack.features.modules.render.Tooltips;
import thunder.hack.gui.misc.PeekScreen;

@Mixin(AbstractContainerScreen.class)
abstract class MixinContainerPreview extends Screen {
    @Shadow
    private Slot getHoveredSlot(double x, double y) {
        throw new AssertionError();
    }

    @Shadow protected abstract void slotClicked(Slot slot, int index, int button, ContainerInput input);
    @Unique private long thunderhack$nextMove;

    @Inject(method="extractContents", at=@At("HEAD"))
    private void thunderhack$moveHeld(GuiGraphicsExtractor graphics, int x, int y, float delta, CallbackInfo ci) {
        var scroller = ModuleManager.itemScroller;
        if (!scroller.isEnabled() || thunderhack$shulkerPreview != null || minecraft.player == null
                || !minecraft.player.containerMenu.getCarried().isEmpty()
                || GLFW.glfwGetMouseButton(minecraft.getWindow().handle(), GLFW.GLFW_MOUSE_BUTTON_LEFT) != GLFW.GLFW_PRESS
                || !(scroller.isKeyPressed(GLFW.GLFW_KEY_LEFT_SHIFT) || scroller.isKeyPressed(GLFW.GLFW_KEY_RIGHT_SHIFT))) return;
        long now = net.minecraft.util.Util.getMillis();
        if (now < thunderhack$nextMove) return;
        Slot slot = getHoveredSlot(x, y);
        if (slot == null || !slot.isActive() || !slot.hasItem() || !slot.mayPickup(minecraft.player)) return;
        thunderhack$nextMove = now + scroller.delay.getValue();
        slotClicked(slot, slot.index, 0, ContainerInput.QUICK_MOVE);
    }

    @Unique private PeekScreen thunderhack$shulkerPreview;
    @Unique private boolean thunderhack$consumeRelease;

    protected MixinContainerPreview(Component title) {
        super(title);
    }

    @Inject(method = "mouseClicked", at = @At("HEAD"), cancellable = true)
    private void thunderhack$previewClick(MouseButtonEvent event, boolean twice, CallbackInfoReturnable<Boolean> cir) {
        if (thunderhack$shulkerPreview != null) {
            if (event.button() == GLFW.GLFW_MOUSE_BUTTON_MIDDLE
                    || !thunderhack$shulkerPreview.contains(event.x(), event.y(), width, height)) {
                thunderhack$shulkerPreview = null;
            }
            thunderhack$consumeRelease = true;
            cir.setReturnValue(true);
            return;
        }
        if (event.button() != GLFW.GLFW_MOUSE_BUTTON_MIDDLE || minecraft.player == null
                || !ModuleManager.tooltips.isEnabled() || !Tooltips.storage.getValue() || !Tooltips.middleClickOpen.getValue()
                || !minecraft.player.containerMenu.getCarried().isEmpty()) return;
        Slot slot = getHoveredSlot(event.x(), event.y());
        if (slot == null) return;
        thunderhack$shulkerPreview = PeekScreen.from(slot.getItem());
        if (thunderhack$shulkerPreview != null) {
            thunderhack$consumeRelease = true;
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "mouseReleased", at = @At("HEAD"), cancellable = true)
    private void thunderhack$previewRelease(MouseButtonEvent event, CallbackInfoReturnable<Boolean> cir) {
        if (thunderhack$shulkerPreview != null || thunderhack$consumeRelease) {
            thunderhack$consumeRelease = false;
            cir.setReturnValue(true);
        }
    }

    @Inject(method = "mouseDragged", at = @At("HEAD"), cancellable = true)
    private void thunderhack$previewDrag(MouseButtonEvent event, double deltaX, double deltaY,
                                         CallbackInfoReturnable<Boolean> cir) {
        if (thunderhack$shulkerPreview != null || thunderhack$consumeRelease) cir.setReturnValue(true);
    }

    @Inject(method = "removed", at = @At("HEAD"))
    private void thunderhack$clearPreview(CallbackInfo ci) {
        thunderhack$shulkerPreview = null;
        thunderhack$consumeRelease = false;
    }

    @Inject(method = "keyPressed", at = @At("HEAD"), cancellable = true)
    private void thunderhack$previewKey(KeyEvent event, CallbackInfoReturnable<Boolean> cir) {
        if (thunderhack$shulkerPreview == null) return;
        if (event.key() == GLFW.GLFW_KEY_ESCAPE) thunderhack$shulkerPreview = null;
        cir.setReturnValue(true);
    }

    @Inject(method = "extractTooltip", at = @At("HEAD"), cancellable = true)
    private void thunderhack$hideOriginalTooltip(GuiGraphicsExtractor graphics, int mouseX, int mouseY, CallbackInfo ci) {
        if (thunderhack$shulkerPreview != null) {
            ci.cancel();
            return;
        }
        if (!ModuleManager.tooltips.isEnabled() || !Tooltips.maps.getValue() || minecraft.level == null) return;
        Slot slot = getHoveredSlot(mouseX, mouseY);
        if (slot == null || !slot.getItem().is(net.minecraft.world.item.Items.FILLED_MAP)) return;
        var id = slot.getItem().get(net.minecraft.core.component.DataComponents.MAP_ID);
        if (id == null) return;
        var data = minecraft.level.getMapData(id);
        if (data == null) return;
        var state = new net.minecraft.client.renderer.state.MapRenderState();
        minecraft.getMapRenderer().extractRenderState(id, data, state);
        int size = Math.min(128, Math.min(width, height) - 12);
        if (size <= 0) return;
        int x = Math.max(5, mouseX + size + 17 <= width ? mouseX + 12 : mouseX - size - 12);
        int y = Math.clamp(mouseY - size / 2, 5, height - size - 5);
        graphics.nextStratum();
        graphics.fill(x - 4, y - 4, x + size + 4, y + size + 4, 0xff382c20);
        graphics.fill(x - 2, y - 2, x + size + 2, y + size + 2, 0xffdfc89b);
        graphics.pose().pushMatrix();
        try {
            graphics.pose().translate(x, y);
            graphics.pose().scale(size / 128f, size / 128f);
            graphics.map(state);
        } finally {
            graphics.pose().popMatrix();
        }
        ci.cancel();
    }

    @Inject(method = "extractContents", at = @At("RETURN"))
    private void thunderhack$drawPreview(GuiGraphicsExtractor graphics, int mouseX, int mouseY, float delta, CallbackInfo ci) {
        if (!ModuleManager.tooltips.isEnabled()) thunderhack$shulkerPreview = null;
        if (thunderhack$shulkerPreview != null) {
            thunderhack$shulkerPreview.draw(graphics, font, width, height, mouseX, mouseY);
        }
    }
}
