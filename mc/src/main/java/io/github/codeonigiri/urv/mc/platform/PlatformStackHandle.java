package io.github.codeonigiri.urv.mc.platform;

import net.minecraft.world.item.ItemStack;

public final class PlatformStackHandle {
    private final ItemStack stack;

    public PlatformStackHandle(ItemStack stack) {
        this.stack = stack;
    }

    public boolean hasMetadata() {
        //? if >=1.21 {
        return !stack.getComponentsPatch().isEmpty();
        //?} else {
        /*return stack.hasTag();
        *///?}
    }
}
