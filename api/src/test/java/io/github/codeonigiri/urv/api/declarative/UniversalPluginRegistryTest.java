package io.github.codeonigiri.urv.api.declarative;

import io.github.codeonigiri.urv.api.UniversalRecipePlugin;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.ServiceConfigurationError;

import static org.junit.jupiter.api.Assertions.assertEquals;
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
        assertTrue(snapshot.getRecipes().isEmpty());
        assertTrue(snapshot.getTransfers().isEmpty());
        assertTrue(snapshot.getFailures().isEmpty());
        assertThrows(UnsupportedOperationException.class, () -> snapshot.getCategories().add(null));
        assertThrows(UnsupportedOperationException.class, () -> snapshot.getRecipes().add(null));
        assertThrows(UnsupportedOperationException.class, () -> snapshot.getTransfers().add(null));
        assertThrows(UnsupportedOperationException.class, () -> snapshot.getFailures().add(null));
        assertThrows(NullPointerException.class, () -> registry.register(null));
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
