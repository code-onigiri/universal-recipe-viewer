package io.github.codeonigiri.urv.mc.bridge.jei.mixin;

import io.github.codeonigiri.urv.mc.bridge.jei.JeiBridgeState;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Pseudo
@Mixin(targets = "mezz.jei.gui.input.ClientInputHandler", remap = false)
abstract class JeiInputMixin {
    @Inject(method = {"onKeyboardKeyPressedPre", "onKeyboardKeyPressedPost", "onKeyboardCharTypedPre",
            "onGuiMouseClicked", "onGuiMouseReleased", "onGuiMouseScroll"}, at = @At("HEAD"), cancellable = true)
    private void urv$suppressInput(CallbackInfoReturnable<Boolean> callback) {
        if (JeiBridgeState.isSuppressingJei()) callback.setReturnValue(false);
    }

    @Inject(method = "onKeyboardCharTypedPost", at = @At("HEAD"), cancellable = true)
    private void urv$suppressCharacter(CallbackInfo callback) {
        if (JeiBridgeState.isSuppressingJei()) callback.cancel();
    }
}
