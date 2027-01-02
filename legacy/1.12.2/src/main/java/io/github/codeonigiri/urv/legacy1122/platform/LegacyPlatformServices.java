package io.github.codeonigiri.urv.legacy1122.platform;

import io.github.codeonigiri.urv.api.declarative.PluginData;
import io.github.codeonigiri.urv.ir.EntryKey;
import io.github.codeonigiri.urv.legacy1122.bridge.jei.LegacyJeiBridgeState;
import io.github.codeonigiri.urv.legacy1122.plugin.LegacyPluginManager;
import io.github.codeonigiri.urv.spi.GhostSlotTarget;
import io.github.codeonigiri.urv.spi.GuiRect;
import io.github.codeonigiri.urv.spi.PlatformServices;
import io.github.codeonigiri.urv.spi.RecipeClickArea;
import io.github.codeonigiri.urv.spi.ScreenBridge;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.inventory.Slot;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.Function;

public final class LegacyPlatformServices implements PlatformServices, ScreenBridge {
    private static final Logger LOGGER = LogManager.getLogger(LegacyPlatformServices.class);

    @Override
    public ScreenBridge getScreenBridge() {
        return this;
    }

    public static GuiRect containerBounds(GuiContainer gui) {
        return new GuiRect(gui.getGuiLeft(), gui.getGuiTop(), gui.getXSize(), gui.getYSize());
    }

    public EntryKey ingredientUnderMouse(GuiContainer screen, int mouseX, int mouseY) {
        EntryKey entry = LegacyJeiBridgeState.getScreenBridge().ingredientUnderMouse(screen, mouseX, mouseY);
        if (entry != null) return entry;
        Slot slot = screen.getSlotUnderMouse();
        return slot == null ? null : LegacyEntryKeys.fromItem(slot.getStack());
    }

    @Override
    public List<GuiRect> getExclusionZones(Object screen) {
        if (!(screen instanceof GuiContainer)) return Collections.emptyList();
        List<GuiRect> zones = collect(LegacyPluginManager.getPluginData().getExclusionZones(),
                definition -> definition.getExclusionZones(screen));
        zones.addAll(LegacyJeiBridgeState.getScreenBridge().getExclusionZones(screen));
        return zones;
    }

    @Override
    public List<GhostSlotTarget> getGhostSlotTargets(Object screen, EntryKey entry) {
        if (!(screen instanceof GuiContainer)) return Collections.emptyList();
        return collect(LegacyPluginManager.getPluginData().getGhostSlots(),
                definition -> definition.getGhostSlotTargets(screen, entry));
    }

    @Override
    public List<RecipeClickArea> getRecipeClickAreas(Object screen) {
        if (!(screen instanceof GuiContainer)) return Collections.emptyList();
        GuiContainer gui = (GuiContainer) screen;
        PluginData data = LegacyPluginManager.getPluginData();
        return collect(data.getClickAreas(), definition ->
                definition.getRecipeClickAreas(screen, gui.getGuiLeft(), gui.getGuiTop()));
    }

    private static <T, R> List<R> collect(List<T> providers, Function<T, List<R>> query) {
        List<R> results = new ArrayList<>();
        for (T provider : providers) {
            try {
                List<R> values = query.apply(provider);
                if (values != null) for (R value : values) if (value != null) results.add(value);
            } catch (RuntimeException | LinkageError error) {
                LOGGER.warn("Could not query URV screen plugin", error);
            }
        }
        return results;
    }
}
