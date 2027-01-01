package io.github.codeonigiri.urv.mc.bridge.rei.mixin;

import io.github.codeonigiri.urv.mc.bridge.rei.ReiBridgeState;
import io.github.codeonigiri.urv.mc.platform.UrvClientRuntime;
import me.shedaniel.rei.RoughlyEnoughItemsCoreClient;
import me.shedaniel.rei.impl.client.REIRuntimeImpl;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(value = RoughlyEnoughItemsCoreClient.class, remap = false)
abstract class ReiCoreClientMixin {
    @Inject(method = "shouldReturn", at = @At("HEAD"), cancellable = true)
    private static void urv$suppressOverlay(Screen screen, CallbackInfoReturnable<Boolean> callback) {
        if (ReiBridgeState.isSuppressingRei() && screen instanceof AbstractContainerScreen<?> container
                && UrvClientRuntime.get().getOverlay().isVisible(container)) {
            var search = REIRuntimeImpl.getInstance().getSearchTextField();
            if (search != null) search.setFocused(false);
            callback.setReturnValue(true);
        }
    }
}
