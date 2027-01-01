//? if fabric {
package io.github.codeonigiri.urv.mc.platform.mixin;

import io.github.codeonigiri.urv.mc.platform.ClientOverlayHooks;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Screen.class)
abstract class ScreenOverlayMixin {
    @Inject(method = "renderWithTooltip", at = @At("TAIL"))
    private void urvRenderOverlay(GuiGraphics graphics, int x, int y, float partialTick, CallbackInfo ci) {
        ClientOverlayHooks.render((Screen) (Object) this, graphics, x, y);
    }
}
//?}
