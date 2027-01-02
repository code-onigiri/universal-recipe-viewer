package io.github.codeonigiri.urv.mc.ui.common;

import io.github.codeonigiri.urv.api.declarative.PluginData;
import io.github.codeonigiri.urv.ir.EntryKey;
import io.github.codeonigiri.urv.spi.GhostSlotTarget;
import io.github.codeonigiri.urv.spi.GuiRect;
import io.github.codeonigiri.urv.spi.RecipeClickArea;
import net.minecraft.client.renderer.Rect2i;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.WeakHashMap;
import java.util.function.Supplier;

public final class PluginGuiBridge {
    private static final Logger LOGGER = LoggerFactory.getLogger(PluginGuiBridge.class);
    private static final Set<Object> FAILED = Collections.newSetFromMap(new WeakHashMap<>());

    private PluginGuiBridge() {
    }

    public static List<GuiRect> exclusions(PluginData plugins, Object screen) {
        List<GuiRect> zones = new ArrayList<>();
        for (var definition : plugins.getExclusionZones()) {
            for (GuiRect zone : query(definition, "exclusion zones", () -> definition.getExclusionZones(screen))) {
                if (!zone.isEmpty()) zones.add(zone);
            }
        }
        return zones;
    }

    public static List<RecipeClickArea> clickAreas(PluginData plugins, Object screen, int left, int top) {
        List<RecipeClickArea> areas = new ArrayList<>();
        for (var definition : plugins.getClickAreas()) {
            for (var area : query(definition, "recipe click areas", () -> definition.getRecipeClickAreas(screen, left, top))) {
                if (!area.getArea().isEmpty() && !area.getCategoryIds().isEmpty()) areas.add(area);
            }
        }
        return areas;
    }

    public static ViewerBridge.GhostDrag startDrag(PluginData plugins, Object screen, EntryKey entry) {
        List<DropTarget> targets = new ArrayList<>();
        for (var definition : plugins.getGhostSlots()) {
            for (var target : query(definition, "ghost slots", () -> definition.getGhostSlotTargets(screen, entry))) {
                if (!target.getArea().isEmpty()) targets.add(new DropTarget(definition, target));
            }
        }
        if (targets.isEmpty()) return null;
        List<Rect2i> areas = targets.stream().map(drop -> rect(drop.target().getArea())).toList();
        return new ViewerBridge.GhostDrag() {
            @Override public List<Rect2i> areas() { return areas; }

            @Override
            public boolean finish(double x, double y) {
                for (var drop : targets) {
                    if (!drop.target().getArea().contains(x, y)) continue;
                    try {
                        drop.target().getAcceptor().accept(entry);
                        return true;
                    } catch (VirtualMachineError | ThreadDeath fatal) {
                        throw fatal;
                    } catch (Throwable error) {
                        warn(drop.definition(), "ghost drop", error);
                    }
                }
                return false;
            }

            @Override public void cancel() {}
        };
    }

    private static <T> List<T> query(Object definition, String context, Supplier<List<T>> provider) {
        try {
            List<T> values = provider.get();
            return values == null ? List.of() : values.stream().filter(Objects::nonNull).toList();
        } catch (VirtualMachineError | ThreadDeath fatal) {
            throw fatal;
        } catch (Throwable error) {
            warn(definition, context, error);
            return List.of();
        }
    }

    private static void warn(Object definition, String context, Throwable error) {
        if (FAILED.add(definition)) LOGGER.warn("Could not handle URV plugin {}", context, error);
    }

    private static Rect2i rect(GuiRect area) {
        return new Rect2i(area.getX(), area.getY(), area.getWidth(), area.getHeight());
    }

    private record DropTarget(Object definition, GhostSlotTarget target) {}
}
