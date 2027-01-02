package io.github.codeonigiri.urv.legacy1710.platform;

import io.github.codeonigiri.urv.api.declarative.PluginData;
import io.github.codeonigiri.urv.ir.EntryKey;
import io.github.codeonigiri.urv.legacy1710.bridge.nei.LegacyNeiBridgeState;
import io.github.codeonigiri.urv.legacy1710.plugin.LegacyPluginManager;
import io.github.codeonigiri.urv.spi.GhostSlotTarget;
import io.github.codeonigiri.urv.spi.GuiRect;
import io.github.codeonigiri.urv.spi.PlatformServices;
import io.github.codeonigiri.urv.spi.RecipeClickArea;
import io.github.codeonigiri.urv.spi.ScreenBridge;
import cpw.mods.fml.relauncher.ReflectionHelper;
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
        return new GuiRect(ReflectionHelper.getPrivateValue(GuiContainer.class, gui, "field_147003_i", "guiLeft"),
                ReflectionHelper.getPrivateValue(GuiContainer.class, gui, "field_147009_r", "guiTop"),
                ReflectionHelper.getPrivateValue(GuiContainer.class, gui, "field_146999_f", "xSize"),
                ReflectionHelper.getPrivateValue(GuiContainer.class, gui, "field_147000_g", "ySize"));
    }

    public EntryKey ingredientUnderMouse(GuiContainer screen, int mouseX, int mouseY) {
        EntryKey entry = LegacyNeiBridgeState.getScreenBridge().ingredientUnderMouse(screen, mouseX, mouseY);
        if (entry != null) return entry;
        GuiRect bounds = containerBounds(screen);
        for (Object candidate : screen.inventorySlots.inventorySlots) {
            Slot slot = (Slot) candidate;
            int x = mouseX - bounds.getX() - slot.xDisplayPosition;
            int y = mouseY - bounds.getY() - slot.yDisplayPosition;
            if (x >= -1 && x < 17 && y >= -1 && y < 17 && slot.func_111238_b()) {
                return LegacyEntryKeys.fromItem(slot.getStack());
            }
        }
        return null;
    }

    @Override
    public List<GuiRect> getExclusionZones(Object screen) {
        if (!(screen instanceof GuiContainer)) return Collections.emptyList();
        List<GuiRect> zones = collect(LegacyPluginManager.getPluginData().getExclusionZones(),
                definition -> definition.getExclusionZones(screen));
        zones.addAll(LegacyNeiBridgeState.getScreenBridge().getExclusionZones(screen));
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
        GuiRect bounds = containerBounds(gui);
        PluginData data = LegacyPluginManager.getPluginData();
        return collect(data.getClickAreas(), definition ->
                definition.getRecipeClickAreas(screen, bounds.getX(), bounds.getY()));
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
