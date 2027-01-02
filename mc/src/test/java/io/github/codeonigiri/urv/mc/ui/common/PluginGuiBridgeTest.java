package io.github.codeonigiri.urv.mc.ui.common;

import io.github.codeonigiri.urv.api.UniversalRecipePlugin;
import io.github.codeonigiri.urv.api.declarative.ClickAreaDefinition;
import io.github.codeonigiri.urv.api.declarative.ClickAreaRegistrar;
import io.github.codeonigiri.urv.api.declarative.ExclusionZoneDefinition;
import io.github.codeonigiri.urv.api.declarative.ExclusionZoneRegistrar;
import io.github.codeonigiri.urv.api.declarative.GhostSlotDefinition;
import io.github.codeonigiri.urv.api.declarative.GhostSlotRegistrar;
import io.github.codeonigiri.urv.api.declarative.PluginData;
import io.github.codeonigiri.urv.api.declarative.RecipeRegistrar;
import io.github.codeonigiri.urv.api.declarative.UniversalPluginRegistry;
import io.github.codeonigiri.urv.ir.EntryKey;
import io.github.codeonigiri.urv.spi.GhostSlotTarget;
import io.github.codeonigiri.urv.spi.GuiRect;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PluginGuiBridgeTest {
    private final GuiRect rect = new GuiRect(2, 5, 16, 16);
    private final Object screen = new Object();
    private final List<EntryKey> drops = new ArrayList<>();

    @Test
    void resolvesExclusionsAndFixedClickAreasWithoutBrokenProvidersBlockingOtherPlugins() {
        PluginData plugins = plugins();
        assertEquals(List.of(rect), PluginGuiBridge.exclusions(plugins, screen));
        assertTrue(PluginGuiBridge.exclusions(plugins, "other screen").isEmpty());
        var click = PluginGuiBridge.clickAreas(plugins, screen, 30, 60).get(0);
        assertEquals(new GuiRect(32, 65, 16, 16), click.getArea());
        assertEquals(List.of("test:machines"), click.getCategoryIds());
        assertEquals("Machine recipes", click.getTooltip());
        assertTrue(PluginGuiBridge.clickAreas(plugins, "other screen", 30, 60).isEmpty());
    }

    @Test
    void acceptsItemFluidAndChemicalOnlyWhenDroppedOnAMatchingTarget() {
        PluginData plugins = plugins();
        var entries = List.of(EntryKey.item("test:item", 1), EntryKey.fluid("test:water", 1000),
                EntryKey.chemical("test:chemical", 10));
        assertNull(PluginGuiBridge.startDrag(plugins, "other screen", entries.get(0)));
        for (EntryKey entry : entries) {
            var cancelled = PluginGuiBridge.startDrag(plugins, screen, entry);
            assertNotNull(cancelled);
            cancelled.cancel();
            var drag = PluginGuiBridge.startDrag(plugins, screen, entry);
            var highlight = drag.areas().get(0);
            assertEquals(2, highlight.getX());
            assertEquals(5, highlight.getY());
            assertEquals(16, highlight.getWidth());
            assertFalse(drag.finish(18, 5));
            assertTrue(drag.finish(2, 5));
        }
        assertEquals(entries, drops);
    }

    private PluginData plugins() {
        var plugin = new UniversalRecipePlugin() {
            @Override public void registerRecipes(RecipeRegistrar registrar) {}

            @Override
            public void registerExclusionZones(ExclusionZoneRegistrar registrar) {
                registrar.register(new ExclusionZoneDefinition(screen::equals, ignored -> {
                    throw new IllegalStateException("broken provider");
                }));
                registrar.register(new ExclusionZoneDefinition(screen::equals, ignored -> Arrays.asList(rect, null)));
            }

            @Override
            public void registerClickAreas(ClickAreaRegistrar registrar) {
                registrar.register(new ClickAreaDefinition(screen::equals, ignored -> null));
                registrar.register(new ClickAreaDefinition(screen::equals, rect, List.of("test:machines"), "Machine recipes"));
            }

            @Override
            public void registerGhostSlots(GhostSlotRegistrar registrar) {
                registrar.register(new GhostSlotDefinition(screen::equals, (ignored, entry) -> List.of(
                        new GhostSlotTarget(rect, key -> { throw new IllegalStateException("broken acceptor"); }),
                        new GhostSlotTarget(rect, drops::add))));
            }
        };
        return new UniversalPluginRegistry().register(plugin).collect(new ClassLoader(null) {});
    }
}
