package io.github.codeonigiri.urv.api.export;

import io.github.codeonigiri.urv.api.declarative.CategoryDefinition;
import io.github.codeonigiri.urv.api.declarative.PluginData;
import io.github.codeonigiri.urv.api.declarative.RecipeBuilder;
import io.github.codeonigiri.urv.api.declarative.TransferDefinition;
import io.github.codeonigiri.urv.api.declarative.UniversalPluginRegistry;
import io.github.codeonigiri.urv.api.UniversalRecipePlugin;
import io.github.codeonigiri.urv.api.declarative.CategoryRegistrar;
import io.github.codeonigiri.urv.api.declarative.RecipeRegistrar;
import io.github.codeonigiri.urv.api.declarative.TransferRegistrar;
import io.github.codeonigiri.urv.ir.RecipeRecord;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RecipeExporterTest {
    private static final ClassLoader NO_PROVIDERS = new ClassLoader(null) {};

    @Test
    void exportsCategoriesBeforeRecipesAndTransfers() {
        CategoryDefinition category = CategoryDefinition.builder("test:category").build();
        RecipeRecord recipe = RecipeBuilder.builder("test:recipe", "test:category").build();
        TransferDefinition transfer = TransferDefinition.builder("test:category", "test:menu").build();
        PluginData data = new UniversalPluginRegistry().register(new UniversalRecipePlugin() {
            @Override
            public void registerCategories(CategoryRegistrar registrar) {
                registrar.register(category);
            }

            @Override
            public void registerRecipes(RecipeRegistrar registrar) {
                registrar.register(recipe);
            }

            @Override
            public void registerTransfers(TransferRegistrar registrar) {
                registrar.register(transfer);
            }
        }).collect(NO_PROVIDERS);

        List<Object> exported = new ArrayList<>();
        new RecipeExporter() {
            @Override
            public void exportCategory(CategoryDefinition definition) {
                exported.add(definition);
            }

            @Override
            public void export(RecipeRecord record) {
                exported.add(record);
            }

            @Override
            public void exportTransfer(TransferDefinition definition) {
                exported.add(definition);
            }
        }.export(data);
        assertEquals(Arrays.asList(category, recipe, transfer), exported);
    }

    @Test
    void supportsRecipeOnlyExportersAndPropagatesTheirErrors() {
        UniversalPluginRegistry registry = new UniversalPluginRegistry();
        List<RecipeRecord> exported = new ArrayList<>();
        RecipeExporter exporter = exported::add;
        exporter.export(registry.collect(NO_PROVIDERS));
        assertTrue(exported.isEmpty());

        RecipeRecord recipe = RecipeBuilder.builder("test:recipe", "test:category").build();
        PluginData data = registry.register(registrar -> registrar.register(recipe)).collect(NO_PROVIDERS);
        exporter.export(data);
        assertSame(recipe, exported.get(0));

        IllegalStateException failure = new IllegalStateException("export failed");
        RecipeExporter broken = record -> { throw failure; };
        assertSame(failure, assertThrows(IllegalStateException.class, () -> broken.export(data)));
    }
}
