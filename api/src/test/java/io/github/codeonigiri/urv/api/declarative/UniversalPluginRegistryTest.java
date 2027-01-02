package io.github.codeonigiri.urv.api.declarative;

import io.github.codeonigiri.urv.api.UniversalRecipePlugin;
import io.github.codeonigiri.urv.dedup.RecipeDeduplicator;
import io.github.codeonigiri.urv.index.RecipeIndex;
import io.github.codeonigiri.urv.ir.EntryDomain;
import io.github.codeonigiri.urv.ir.EntryKey;
import io.github.codeonigiri.urv.ir.RecipeRecord;
import io.github.codeonigiri.urv.spi.GhostSlotTarget;
import io.github.codeonigiri.urv.spi.GuiRect;
import io.github.codeonigiri.urv.spi.RecipeClickArea;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.ServiceConfigurationError;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

public class UniversalPluginRegistryTest {
    private static final ClassLoader NO_PROVIDERS = new ClassLoader(null) {};

    @Test
    void exposesEmptyImmutableSnapshots() {
        UniversalPluginRegistry registry = new UniversalPluginRegistry();
        PluginData snapshot = registry.collect(NO_PROVIDERS);
        assertTrue(snapshot.getCategories().isEmpty());
        assertTrue(snapshot.getDomains().isEmpty());
        assertTrue(snapshot.getRecipes().isEmpty());
        assertTrue(snapshot.getTransfers().isEmpty());
        assertTrue(snapshot.getExclusionZones().isEmpty());
        assertTrue(snapshot.getGhostSlots().isEmpty());
        assertTrue(snapshot.getClickAreas().isEmpty());
        assertTrue(snapshot.getFailures().isEmpty());
        assertThrows(UnsupportedOperationException.class, () -> snapshot.getCategories().add(null));
        assertThrows(UnsupportedOperationException.class, () -> snapshot.getRecipes().add(null));
        assertThrows(UnsupportedOperationException.class, () -> snapshot.getTransfers().add(null));
        assertThrows(UnsupportedOperationException.class, () -> snapshot.getExclusionZones().add(null));
        assertThrows(UnsupportedOperationException.class, () -> snapshot.getGhostSlots().add(null));
        assertThrows(UnsupportedOperationException.class, () -> snapshot.getClickAreas().add(null));
        assertThrows(UnsupportedOperationException.class, () -> snapshot.getFailures().add(null));
        assertThrows(NullPointerException.class, () -> registry.register(null));
    }

    @Test
    void collectsDomainsInAnImmutableSnapshotAndSandboxesRegistration() {
        EntryDomain heat = EntryDomain.custom("test:heat", "K");
        UniversalRecipePlugin plugin = new UniversalRecipePlugin() {
            @Override
            public void registerDomains(DomainRegistrar registrar) {
                registrar.register(heat);
                registrar.register(null);
            }

            @Override
            public void registerRecipes(RecipeRegistrar registrar) {
                registrar.register(RecipeBuilder.builder("test:heat", "test:heater")
                        .customOutput(heat, "test:heat", 20, "K").build());
            }
        };
        PluginData data = new UniversalPluginRegistry().register(plugin).collect(NO_PROVIDERS);
        assertEquals(Collections.singletonList(heat), data.getDomains());
        assertEquals(1, data.getRecipes().size());
        assertEquals(1, data.getFailures().size());
        assertThrows(UnsupportedOperationException.class, () -> data.getDomains().clear());
    }

    @Test
    void collectsProgrammaticPluginsAndSandboxesFailingCallbacks() {
        IllegalStateException failure = new IllegalStateException("broken category");
        CategoryDefinition category = CategoryDefinition.builder("test:category").build();
        TransferDefinition transfer = TransferDefinition.builder("test:category", "test:menu").build();
        UniversalRecipePlugin first = new UniversalRecipePlugin() {
            @Override
            public String getPluginId() {
                return "test:broken";
            }

            @Override
            public void registerCategories(CategoryRegistrar registrar) {
                registrar.register(category);
                throw failure;
            }

            @Override
            public void registerRecipes(RecipeRegistrar registrar) {
                registrar.register(RecipeBuilder.builder("test:first", "test:category").build());
            }

            @Override
            public void registerTransfers(TransferRegistrar registrar) {
                registrar.register(transfer);
            }
        };
        UniversalRecipePlugin second = registrar ->
                registrar.register(RecipeBuilder.builder("test:second", "test:category").build());

        UniversalPluginRegistry registry = new UniversalPluginRegistry().register(first);
        PluginData snapshot = registry.collect(NO_PROVIDERS);
        PluginData next = registry.register(second).collect(NO_PROVIDERS);
        assertEquals(Collections.singletonList(category), snapshot.getCategories());
        assertEquals(Collections.singletonList(transfer), snapshot.getTransfers());
        assertEquals(1, snapshot.getRecipes().size());
        assertEquals("test:first", next.getRecipes().get(0).getRecipeId());
        assertEquals("test:second", next.getRecipes().get(1).getRecipeId());
        assertEquals(1, next.getFailures().size());
        assertEquals("test:broken", next.getFailures().get(0).getSourceName());
        assertEquals("registerCategories", next.getFailures().get(0).getContext());
        assertSame(failure, next.getFailures().get(0).getException());
    }

    @Test
    void collectsGuiDefinitionsAndResolvesThemForTheMatchingScreen() {
        GuiRect rect = new GuiRect(3, 4, 20, 30);
        String machine = MachineScreen.class.getName();
        MachineScreen screen = new MachineScreen() {};
        AtomicReference<EntryKey> accepted = new AtomicReference<>();
        ExclusionZoneDefinition exclusion = new ExclusionZoneDefinition(machine, ignored -> Collections.singletonList(rect));
        GhostSlotDefinition ghost = new GhostSlotDefinition(screen::equals, (ignored, entry) ->
                entry.getType() == EntryKey.Type.ENERGY ? Collections.emptyList()
                        : Collections.singletonList(new GhostSlotTarget(rect, accepted::set)));
        ClickAreaDefinition fixed = new ClickAreaDefinition(machine, rect,
                Arrays.asList("test:grinding", "test:mixing"), "View recipes");
        RecipeClickArea absolute = new RecipeClickArea(rect, Collections.singletonList("test:other"));
        ClickAreaDefinition dynamic = new ClickAreaDefinition(screen::equals, ignored -> Collections.singletonList(absolute));
        UniversalRecipePlugin plugin = new UniversalRecipePlugin() {
            @Override
            public void registerRecipes(RecipeRegistrar registrar) {}

            @Override
            public void registerExclusionZones(ExclusionZoneRegistrar registrar) { registrar.register(exclusion); }

            @Override
            public void registerGhostSlots(GhostSlotRegistrar registrar) { registrar.register(ghost); }

            @Override
            public void registerClickAreas(ClickAreaRegistrar registrar) {
                registrar.register(fixed);
                registrar.register(dynamic);
            }
        };
        PluginData data = new UniversalPluginRegistry().register(plugin).collect(NO_PROVIDERS);
        assertTrue(data.getFailures().isEmpty());
        assertEquals(Collections.singletonList(exclusion), data.getExclusionZones());
        assertEquals(Collections.singletonList(ghost), data.getGhostSlots());
        assertEquals(Arrays.asList(fixed, dynamic), data.getClickAreas());
        assertEquals(Collections.singletonList(rect), data.getExclusionZones().get(0).getExclusionZones(screen));
        assertTrue(exclusion.getExclusionZones(null).isEmpty());
        assertTrue(exclusion.getExclusionZones("other").isEmpty());
        for (EntryKey entry : Arrays.asList(EntryKey.item("test:item", 1), EntryKey.fluid("test:fluid", 120),
                EntryKey.chemical("test:chemical", 120))) {
            GhostSlotTarget target = data.getGhostSlots().get(0).getGhostSlotTargets(screen, entry).get(0);
            assertEquals(rect, target.getArea());
            target.getAcceptor().accept(entry);
            assertSame(entry, accepted.get());
            assertTrue(ghost.getGhostSlotTargets("other", entry).isEmpty());
        }
        assertTrue(ghost.getGhostSlotTargets(screen, EntryKey.energy("test:energy", 20)).isEmpty());
        RecipeClickArea click = data.getClickAreas().get(0).getRecipeClickAreas(screen, 40, 60).get(0);
        assertEquals(new GuiRect(43, 64, 20, 30), click.getArea());
        assertTrue(click.contains(43, 64));
        assertFalse(click.contains(63, 64));
        assertEquals(Arrays.asList("test:grinding", "test:mixing"), click.getCategoryIds());
        assertEquals("View recipes", click.getTooltip());
        assertThrows(UnsupportedOperationException.class, () -> click.getCategoryIds().clear());
        assertTrue(fixed.getRecipeClickAreas("other", 40, 60).isEmpty());
        assertSame(absolute, data.getClickAreas().get(1).getRecipeClickAreas(screen, 40, 60).get(0));
    }

    @Test
    void sandboxesEveryGuiRegistrationAndRetainsLaterPlugins() {
        IllegalStateException failure = new IllegalStateException("broken ghost registration");
        UniversalRecipePlugin broken = new UniversalRecipePlugin() {
            @Override
            public String getPluginId() { return "test:broken_gui"; }

            @Override
            public void registerRecipes(RecipeRegistrar registrar) {}

            @Override
            public void registerExclusionZones(ExclusionZoneRegistrar registrar) { registrar.register(null); }

            @Override
            public void registerGhostSlots(GhostSlotRegistrar registrar) { throw failure; }

            @Override
            public void registerClickAreas(ClickAreaRegistrar registrar) { registrar.register(null); }
        };
        UniversalRecipePlugin healthy = new UniversalRecipePlugin() {
            @Override
            public void registerRecipes(RecipeRegistrar registrar) {}

            @Override
            public void registerClickAreas(ClickAreaRegistrar registrar) {
                registrar.register(new ClickAreaDefinition(String.class.getName(), new GuiRect(0, 0, 1, 1),
                        Collections.singletonList("test:healthy")));
            }
        };
        PluginData data = new UniversalPluginRegistry().register(broken).register(healthy).collect(NO_PROVIDERS);
        assertTrue(data.getExclusionZones().isEmpty());
        assertTrue(data.getGhostSlots().isEmpty());
        assertEquals(1, data.getClickAreas().size());
        assertEquals(3, data.getFailures().size());
        assertEquals("registerExclusionZones", data.getFailures().get(0).getContext());
        assertInstanceOf(NullPointerException.class, data.getFailures().get(0).getException());
        assertEquals("registerGhostSlots", data.getFailures().get(1).getContext());
        assertEquals("test:broken_gui", data.getFailures().get(1).getSourceName());
        assertSame(failure, data.getFailures().get(1).getException());
        assertEquals("registerClickAreas", data.getFailures().get(2).getContext());
        assertInstanceOf(NullPointerException.class, data.getFailures().get(2).getException());
    }

    @Test
    void nativeRecipesInheritCategoryCatalystsForUsesLookup() {
        EntryKey table = EntryKey.item("minecraft:crafting_table", 1);
        EntryKey furnace = EntryKey.item("minecraft:furnace", 1);
        EntryKey anvil = EntryKey.item("minecraft:anvil", 1);
        RecipeRecord recipe = RecipeBuilder.builder("test:recipe", "minecraft:crafting")
                .catalyst(furnace.withAmount(2)).catalyst(anvil).durationTicks(20).build();
        RecipeRecord unmatched = RecipeBuilder.builder("test:other", "test:other").build();
        UniversalRecipePlugin categories = new UniversalRecipePlugin() {
            @Override
            public void registerCategories(CategoryRegistrar registrar) {
                registrar.register(CategoryDefinition.builder("emi:crafting")
                        .catalyst(table).catalyst(furnace).catalyst(table).build());
            }

            @Override
            public void registerRecipes(RecipeRegistrar registrar) {}
        };
        PluginData data = new UniversalPluginRegistry().register(registrar -> {
            registrar.register(recipe);
            registrar.register(unmatched);
        }).register(categories).collect(NO_PROVIDERS);

        RecipeRecord enriched = data.getRecipes().get(0);
        assertEquals(Arrays.asList(furnace.withAmount(2), anvil, table), enriched.getCatalysts());
        assertEquals(Arrays.asList(furnace.withAmount(2), anvil), recipe.getCatalysts());
        assertSame(recipe.getLayout(), enriched.getLayout());
        assertEquals(20, enriched.getDurationTicks());
        assertSame(unmatched, data.getRecipes().get(1));
        RecipeIndex index = new RecipeIndex(new RecipeDeduplicator().deduplicate(data.getRecipes()));
        assertEquals(1, index.getRecipesForCatalyst(table).size());
        assertEquals("test:recipe", index.getRecipesForCatalyst(table).get(0).getRecipeId());
    }

    private static class MachineScreen {}

    @Test
    void discoversValidProviderAfterBrokenProvider() {
        PluginData data = new UniversalPluginRegistry().collect();
        assertEquals(1, data.getRecipes().size());
        assertEquals("test:service_recipe", data.getRecipes().get(0).getRecipeId());
        assertEquals(1, data.getFailures().size());
        assertEquals("ServiceLoader", data.getFailures().get(0).getContext());
        assertInstanceOf(ServiceConfigurationError.class, data.getFailures().get(0).getException());
        assertEquals(ValidProvider.class.getName(), new ValidProvider().getPluginId());
    }

    public static class BrokenProvider implements UniversalRecipePlugin {
        public BrokenProvider() {
            throw new IllegalStateException("broken constructor");
        }

        @Override
        public void registerRecipes(RecipeRegistrar registrar) {}
    }

    public static class ValidProvider implements UniversalRecipePlugin {
        @Override
        public void registerRecipes(RecipeRegistrar registrar) {
            registrar.register(RecipeBuilder.builder("test:service_recipe", "test:category").build());
        }
    }
}
