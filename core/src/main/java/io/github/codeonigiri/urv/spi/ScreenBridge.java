package io.github.codeonigiri.urv.spi;

import io.github.codeonigiri.urv.ir.EntryKey;

import java.util.Collections;
import java.util.List;

public interface ScreenBridge {
    default List<GuiRect> getExclusionZones(Object screen) { return Collections.emptyList(); }
    default List<GhostSlotTarget> getGhostSlotTargets(Object screen, EntryKey entry) { return Collections.emptyList(); }
    default List<RecipeClickArea> getRecipeClickAreas(Object screen) { return Collections.emptyList(); }
}
