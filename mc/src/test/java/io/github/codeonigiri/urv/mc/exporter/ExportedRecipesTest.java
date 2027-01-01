package io.github.codeonigiri.urv.mc.exporter;

import io.github.codeonigiri.urv.api.UniversalRecipePlugin;
import io.github.codeonigiri.urv.api.declarative.CategoryDefinition;
import io.github.codeonigiri.urv.api.declarative.CategoryRegistrar;
import io.github.codeonigiri.urv.api.declarative.RecipeBuilder;
import io.github.codeonigiri.urv.api.declarative.RecipeRegistrar;
import io.github.codeonigiri.urv.api.declarative.UniversalPluginRegistry;
import io.github.codeonigiri.urv.ir.DeclarativeWidgetTree;
import io.github.codeonigiri.urv.ir.EntryKey;
import io.github.codeonigiri.urv.ir.RecipeRecord;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ExportedRecipesTest {
    private static final ClassLoader NO_SERVICES = new ClassLoader(null) {};

    @Test
    void groupsEquivalentCategoriesAndKeepsTitlesCatalystsAndLayout() {
        EntryKey table = EntryKey.item("minecraft:crafting_table", 1);
        EntryKey anvil = EntryKey.item("minecraft:anvil", 1);
        RecipeRecord recipe = RecipeBuilder.builder("test:recipe", "minecraft:crafting")
                .input(table).output(anvil).catalyst(anvil).build();
        UniversalRecipePlugin plugin = new UniversalRecipePlugin() {
            @Override
            public void registerCategories(CategoryRegistrar registrar) {
                registrar.register(CategoryDefinition.builder("emi:crafting").title("Custom Title")
                        .size(1, 1).catalyst(table).build());
            }

            @Override
            public void registerRecipes(RecipeRegistrar registrar) {
                registrar.register(recipe);
            }
        };

        var categories = ExportedRecipes.categories(new UniversalPluginRegistry().register(plugin).collect(NO_SERVICES));
        assertEquals(1, categories.size());
        var category = categories.get(0);
        assertEquals("universal_recipe_viewer:exported/crafting", category.id().toString());
        assertEquals("Custom Title", category.definition().getTitle());
        assertEquals(List.of(table, anvil), category.catalysts());
        assertEquals(List.of(recipe), category.recipes());
        var layout = (DeclarativeWidgetTree) recipe.getLayout();
        assertSame(layout, ExportedRecipes.layout(recipe));
        assertEquals(layout.getWidth(), category.width());
        assertEquals(layout.getHeight(), category.height());
        assertEquals("test:recipe", ExportedRecipes.recipeId(recipe).toString());
    }

    @Test
    void handlesEmptyAndInvalidDefinitionsAndRecipesWithoutCategories() {
        var registry = new UniversalPluginRegistry();
        assertTrue(ExportedRecipes.categories(registry.collect(NO_SERVICES)).isEmpty());
        RecipeRecord valid = RecipeBuilder.builder(null, "test:implicit").build();
        RecipeRecord invalid = RecipeBuilder.builder("invalid recipe id", "invalid category").build();
        var categories = ExportedRecipes.categories(registry.register(registrar -> {
            registrar.register(invalid);
            registrar.register(valid);
        }).collect(NO_SERVICES));
        assertEquals(1, categories.size());
        assertEquals("test:implicit", categories.get(0).id().toString());
        assertEquals(List.of(valid), categories.get(0).recipes());
        assertNull(ExportedRecipes.recipeId(valid));
        assertNull(ExportedRecipes.recipeId(invalid));
    }
}
