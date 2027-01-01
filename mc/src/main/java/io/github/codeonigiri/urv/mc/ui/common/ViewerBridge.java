package io.github.codeonigiri.urv.mc.ui.common;

import io.github.codeonigiri.urv.index.IndexEntry;
import io.github.codeonigiri.urv.ir.EntryKey;
import io.github.codeonigiri.urv.spi.RecipeSourceSpi;
import io.github.codeonigiri.urv.spi.ScreenBridge;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.Rect2i;

import java.util.List;

public interface ViewerBridge extends RecipeSourceSpi, ScreenBridge {
    List<IndexEntry> getItems();
    void drawIngredient(GuiGraphics graphics, EntryKey key, int x, int y);
    List<Rect2i> exclusions(AbstractContainerScreen<?> screen);
    GhostDrag startDrag(AbstractContainerScreen<?> screen, EntryKey ingredient);

    interface GhostDrag {
        List<Rect2i> areas();
        void finish(double x, double y);
        void cancel();
    }
}
