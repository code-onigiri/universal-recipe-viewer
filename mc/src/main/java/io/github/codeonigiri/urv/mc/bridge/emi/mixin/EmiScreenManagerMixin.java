package io.github.codeonigiri.urv.mc.bridge.emi.mixin;

import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.stack.EmiStackInteraction;
import dev.emi.emi.screen.EmiScreenManager;
import io.github.codeonigiri.urv.mc.bridge.emi.EmiBridgeState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = EmiScreenManager.class, remap = false)
abstract class EmiScreenManagerMixin {
    @Inject(method = {"drawBackground", "render", "drawForeground"}, at = @At("HEAD"), cancellable = true)
    private static void urv$hideOverlay(CallbackInfo callback) {
        if (EmiBridgeState.isSuppressingEmi()) {
            EmiScreenManager.search.setFocused(false);
            EmiScreenManager.pressedStack = EmiStack.EMPTY;
            EmiScreenManager.draggedStack = EmiStack.EMPTY;
            callback.cancel();
        }
    }

    @Inject(method = {"mouseScrolled", "mouseClicked", "mouseReleased", "mouseDragged", "keyPressed",
            "genericInteraction", "stackInteraction"}, at = @At("HEAD"), cancellable = true)
    private static void urv$ignoreInput(CallbackInfoReturnable<Boolean> callback) {
        if (EmiBridgeState.isSuppressingEmi()) {
            EmiScreenManager.search.setFocused(false);
            callback.setReturnValue(false);
        }
    }

    @Inject(method = "getHoveredStack(IIZZ)Ldev/emi/emi/api/stack/EmiStackInteraction;",
            at = @At("HEAD"), cancellable = true)
    private static void urv$hideHoveredStack(CallbackInfoReturnable<EmiStackInteraction> callback) {
        if (EmiBridgeState.isSuppressingEmi()) callback.setReturnValue(EmiStackInteraction.EMPTY);
    }
}
