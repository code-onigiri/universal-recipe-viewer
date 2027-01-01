//? if fabric {
package io.github.codeonigiri.urv.mc.platform.mixin;

import io.github.codeonigiri.urv.mc.platform.ClientOverlayHooks;
import net.minecraft.client.Minecraft;
import net.minecraft.client.MouseHandler;
import net.minecraft.client.gui.screens.Screen;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(MouseHandler.class)
abstract class MouseOverlayMixin {
    @Shadow @Final private Minecraft minecraft;
    @Shadow public abstract double xpos();
    @Shadow public abstract double ypos();

    @Inject(method = "onPress", at = @At("HEAD"), cancellable = true)
    private void urvClick(long window, int button, int action, int modifiers, CallbackInfo ci) {
        Screen screen = minecraft.screen;
        if (window != minecraft.getWindow().getWindow() || minecraft.getOverlay() != null) return;
        double x = screen == null ? 0 : xpos() * screen.width / minecraft.getWindow().getScreenWidth();
        double y = screen == null ? 0 : ypos() * screen.height / minecraft.getWindow().getScreenHeight();
        if (action == GLFW.GLFW_PRESS && ClientOverlayHooks.click(screen, x, y, button)) {
            ci.cancel();
        } else if (action == GLFW.GLFW_RELEASE && ClientOverlayHooks.release(screen, x, y, button)) {
            ci.cancel();
        }
    }

    @Inject(method = "onMove", at = @At("HEAD"))
    private void urvDrag(long window, double x, double y, CallbackInfo ci) {
        Screen screen = minecraft.screen;
        if (screen == null || window != minecraft.getWindow().getWindow() || minecraft.getOverlay() != null) return;
        double scaleX = (double) screen.width / minecraft.getWindow().getScreenWidth();
        double scaleY = (double) screen.height / minecraft.getWindow().getScreenHeight();
        ClientOverlayHooks.dragCapturedButtons(screen, x * scaleX, y * scaleY,
                (x - xpos()) * scaleX, (y - ypos()) * scaleY);
    }

    @Inject(method = "onScroll", at = @At("HEAD"), cancellable = true)
    private void urvScroll(long window, double horizontal, double vertical, CallbackInfo ci) {
        Screen screen = minecraft.screen;
        if (screen == null || window != minecraft.getWindow().getWindow() || minecraft.getOverlay() != null) return;
        double x = xpos() * screen.width / minecraft.getWindow().getScreenWidth();
        double y = ypos() * screen.height / minecraft.getWindow().getScreenHeight();
        if (ClientOverlayHooks.scroll(screen, x, y, vertical)) ci.cancel();
    }
}
//?}
