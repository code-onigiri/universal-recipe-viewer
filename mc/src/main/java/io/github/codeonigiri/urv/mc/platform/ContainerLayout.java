package io.github.codeonigiri.urv.mc.platform;

import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.world.inventory.Slot;

//? if fabric {
import io.github.codeonigiri.urv.mc.platform.mixin.ContainerScreenAccessor;
//?}

public record ContainerLayout(int left, int top, int width) {
    public static ContainerLayout get(AbstractContainerScreen<?> screen) {
        //? if fabric {
        var access = (ContainerScreenAccessor) screen;
        return new ContainerLayout(access.urvLeft(), access.urvTop(), access.urvWidth());
        //?} else {
        /*return new ContainerLayout(screen.getGuiLeft(), screen.getGuiTop(), screen.getXSize());
        *///?}
    }

    public static Slot hoveredSlot(AbstractContainerScreen<?> screen) {
        //? if fabric {
        return ((ContainerScreenAccessor) screen).urvHoveredSlot();
        //?} else {
        /*return screen.getSlotUnderMouse();
        *///?}
    }
}
