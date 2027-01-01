package io.github.codeonigiri.urv.mc.bridge.jei.mixin;

import io.github.codeonigiri.urv.mc.bridge.jei.JeiBridgeState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "mezz.jei.gui.events.GuiEventHandler", remap = false)
abstract class JeiGuiEventMixin {
    @Inject(method = {"onDrawForeground", "onDrawScreenPost"}, at = @At("HEAD"), cancellable = true)
    private void urv$suppressOverlay(CallbackInfo callback) {
        if (JeiBridgeState.isSuppressingJei()) callback.cancel();
    }

    //? if <1.21 {
    /*@Inject(method = "onDrawBackgroundPost", at = @At("HEAD"), cancellable = true)
    private void urv$suppressBackground(CallbackInfo callback) {
        if (JeiBridgeState.isSuppressingJei()) callback.cancel();
    }
    *///?}

    @Inject(method = "renderCompactPotionIndicators", at = @At("HEAD"), cancellable = true)
    private void urv$suppressPotionOverlay(CallbackInfoReturnable<Boolean> callback) {
        if (JeiBridgeState.isSuppressingJei()) callback.setReturnValue(false);
    }
}
