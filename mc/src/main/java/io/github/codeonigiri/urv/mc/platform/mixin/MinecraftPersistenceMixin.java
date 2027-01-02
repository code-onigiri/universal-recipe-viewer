//? if fabric {
package io.github.codeonigiri.urv.mc.platform.mixin;

import io.github.codeonigiri.urv.mc.platform.UrvClientRuntime;
import net.minecraft.client.Minecraft;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(Minecraft.class)
abstract class MinecraftPersistenceMixin {
    @Inject(method = "tick", at = @At("TAIL"))
    private void urvUpdateWorldScope(CallbackInfo ci) {
        UrvClientRuntime.get().updatePersistence((Minecraft) (Object) this);
    }

    @Inject(method = "close", at = @At("HEAD"))
    private void urvFlushWorldState(CallbackInfo ci) {
        UrvClientRuntime.get().flushPersistence();
    }
}
//?}
