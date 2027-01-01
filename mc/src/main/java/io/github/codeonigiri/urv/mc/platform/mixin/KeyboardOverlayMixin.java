//? if fabric {
package io.github.codeonigiri.urv.mc.platform.mixin;

import io.github.codeonigiri.urv.mc.platform.ClientOverlayHooks;
import net.minecraft.client.KeyboardHandler;
import net.minecraft.client.Minecraft;
import org.lwjgl.glfw.GLFW;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(KeyboardHandler.class)
abstract class KeyboardOverlayMixin {
    @Shadow @Final private Minecraft minecraft;

    @Inject(method = "keyPress", at = @At("HEAD"), cancellable = true)
    private void urvKey(long window, int key, int scanCode, int action, int modifiers, CallbackInfo ci) {
        if (window != minecraft.getWindow().getWindow() || minecraft.getOverlay() != null) return;
        if (key == GLFW.GLFW_KEY_F8 && action == GLFW.GLFW_REPEAT) return;
        if ((action == GLFW.GLFW_PRESS || action == GLFW.GLFW_REPEAT)
                && ClientOverlayHooks.key(minecraft.screen, key, scanCode, modifiers)) ci.cancel();
    }

    @Inject(method = "charTyped", at = @At("HEAD"), cancellable = true)
    private void urvCharacter(long window, int codePoint, int modifiers, CallbackInfo ci) {
        if (window != minecraft.getWindow().getWindow() || minecraft.getOverlay() != null) return;
        if (ClientOverlayHooks.character(minecraft.screen, codePoint, modifiers)) ci.cancel();
    }
}
//?}
