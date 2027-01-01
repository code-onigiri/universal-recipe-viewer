package io.github.codeonigiri.urv.mc.exporter;

import io.github.codeonigiri.urv.api.UniversalRecipePlugin;
import io.github.codeonigiri.urv.api.declarative.CategoryDefinition;
import io.github.codeonigiri.urv.api.declarative.CategoryRegistrar;
import io.github.codeonigiri.urv.api.declarative.LayoutBuilder;
import io.github.codeonigiri.urv.api.declarative.RecipeBuilder;
import io.github.codeonigiri.urv.api.declarative.RecipeRegistrar;
import io.github.codeonigiri.urv.api.declarative.UniversalPluginRegistry;
import io.github.codeonigiri.urv.ir.DeclarativeWidgetTree;
import io.github.codeonigiri.urv.ir.DeclarativeWidgetTree.SlotWidget.Role;
import io.github.codeonigiri.urv.ir.EntryKey;
import io.github.codeonigiri.urv.ir.RecipeRecord;
import io.github.codeonigiri.urv.mc.platform.OutputChance;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ExportedRecipesTest {
    private static final ClassLoader NO_SERVICES = new ClassLoader(null) {};

    @Test
    void registersOnlyIngredientsOmittedFromTheirJeiLayoutRole() {
        EntryKey iron = EntryKey.item("minecraft:iron_ingot", 1);
        EntryKey gold = EntryKey.item("minecraft:gold_ingot", 1);
        EntryKey diamond = EntryKey.item("minecraft:diamond", 1);
        EntryKey furnace = EntryKey.item("minecraft:furnace", 1);
        var recipe = RecipeBuilder.builder("test:recipe", "test:category")
                .input(iron).input(gold).output(diamond).catalyst(furnace).catalyst(furnace)
                .layout(new LayoutBuilder(80, 30)
                        .slot(0, 0, Role.INPUT, iron.withAmount(2))
                        .slot(20, 0, Role.OUTPUT, gold))
                .build();
        var exported = new ExportedJeiRecipe(recipe);
        assertEquals(List.of(gold), exported.invisibleIngredients(Role.INPUT));
        assertEquals(List.of(diamond), exported.invisibleIngredients(Role.OUTPUT));
        assertEquals(List.of(furnace), exported.invisibleIngredients(Role.CATALYST));

        var complete = new ExportedJeiRecipe(RecipeBuilder.builder("test:complete", "test:category")
                .input(iron).output(diamond).build());
        for (var role : Role.values()) assertTrue(complete.invisibleIngredients(role).isEmpty());
    }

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
        assertEquals(List.of(recipe.getRecipeId()), category.recipes().stream().map(RecipeRecord::getRecipeId).toList());
        assertEquals(List.of(anvil, table), category.recipes().get(0).getCatalysts());
        var layout = (DeclarativeWidgetTree) recipe.getLayout();
        assertSame(layout, ExportedRecipes.layout(recipe));
        assertEquals(layout.getWidth(), category.width());
        assertEquals(layout.getHeight(), category.height());
        assertEquals("test:recipe", ExportedRecipes.recipeId(recipe).toString());
    }

    @Test
    void showsOutputChanceForVisibleAndDeclaredEntries() {
        EntryKey item = EntryKey.item("minecraft:gold_ingot", 1);
        var record = RecipeBuilder.builder("test:chance", "test:category").output(item, 0.25).build();
        assertEquals("Chance: 25%", OutputChance.label(record.getOutputs().get(0), List.of()));
        assertEquals("Chance: 25%", OutputChance.label(item, record.getOutputs()));
        assertNull(OutputChance.label(item.withAmount(2), record.getOutputs()));
        assertNull(OutputChance.label(item, List.of(item, record.getOutputs().get(0))));
        assertNull(OutputChance.label(item, List.of()));
        assertNull(OutputChance.label(null, record.getOutputs()));
        EntryKey invalid = new EntryKey(item.getType(), item.getId(), null, 1, Double.NaN);
        assertNull(OutputChance.label(invalid, List.of()));
        var fractional = RecipeBuilder.builder("test:fractional", "test:category").output(item, 0.0005).build();
        assertEquals("Chance: 0.05%", OutputChance.label(item, fractional.getOutputs()));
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
