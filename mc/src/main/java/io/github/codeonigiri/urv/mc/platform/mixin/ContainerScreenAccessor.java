//? if fabric {
package io.github.codeonigiri.urv.mc.platform.mixin;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(AbstractContainerScreen.class)
public interface ContainerScreenAccessor {
    @Accessor("leftPos")
    int urvLeft();

    @Accessor("topPos")
    int urvTop();

    @Accessor("imageWidth")
    int urvWidth();

    @Accessor("hoveredSlot")
    Slot urvHoveredSlot();
}
//?}
