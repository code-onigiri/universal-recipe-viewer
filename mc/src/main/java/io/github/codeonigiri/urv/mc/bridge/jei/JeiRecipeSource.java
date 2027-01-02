package io.github.codeonigiri.urv.mc.bridge.jei;

import io.github.codeonigiri.urv.ir.EntryKey;
import io.github.codeonigiri.urv.ir.IngredientNode;
import io.github.codeonigiri.urv.ir.RecipeRecord;
import io.github.codeonigiri.urv.ir.SimpleIngredientNode;
import io.github.codeonigiri.urv.mc.exporter.ExportedJeiRecipe;
import io.github.codeonigiri.urv.spi.RecipeSourceSpi;
import mezz.jei.api.gui.IRecipeLayoutDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotView;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.recipe.vanilla.IJeiIngredientInfoRecipe;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.resources.ResourceLocation;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

final class JeiRecipeSource implements RecipeSourceSpi {
    static final Logger LOGGER = LoggerFactory.getLogger(JeiRecipeSource.class);
    private final IJeiRuntime runtime;
    private final JeiIngredients ingredients;

    JeiRecipeSource(IJeiRuntime runtime, JeiIngredients ingredients) {
        this.runtime = runtime;
        this.ingredients = ingredients;
    }

    @Override
    public List<RecipeRecord> getRecipes() {
        ingredients.clearRecipeIngredients();
        List<RecipeRecord> records = new ArrayList<>();
        try (var categories = runtime.getRecipeManager().createRecipeCategoryLookup().get()) {
            categories.forEach(category -> collectCategory(category, records));
        } catch (Throwable error) {
            LOGGER.warn("Could not enumerate JEI recipe categories", error);
        }
        return records;
    }

    private <R> void collectCategory(IRecipeCategory<R> category, List<RecipeRecord> records) {
        try {
            var manager = runtime.getRecipeManager();
            var type = category.getRecipeType();
            String categoryId = type.getUid().toString();
            String title = category.getTitle().getString();
            var focus = runtime.getJeiHelpers().getFocusFactory().getEmptyFocusGroup();
            List<EntryKey> catalysts;
            try (var lookup = manager.createRecipeCatalystLookup(type).get()) {
                catalysts = lookup.map(ingredients::recipeKey).toList();
            }
            try (var recipes = manager.createRecipeLookup(type).get()) {
                recipes.forEach(recipe -> {
                    if (recipe instanceof ExportedJeiRecipe) return;
                    try {
                        manager.createRecipeLayoutDrawable(category, recipe, focus).ifPresent(layout ->
                                records.add(toRecord(categoryId, title, layout, catalysts)));
                    } catch (Throwable error) {
                        LOGGER.warn("Could not import a JEI recipe in {}", categoryId, error);
                    }
                });
            }
        } catch (Throwable error) {
            LOGGER.warn("Could not import JEI category {}", category.getClass().getName(), error);
        }
    }

    private <R> RecipeRecord toRecord(String categoryId, String title, IRecipeLayoutDrawable<R> layout,
                                       List<EntryKey> categoryCatalysts) {
        List<IngredientNode> inputs = new ArrayList<>();
        Set<EntryKey> outputs = new LinkedHashSet<>();
        Set<EntryKey> catalysts = new LinkedHashSet<>(categoryCatalysts);
        for (IRecipeSlotView slot : layout.getRecipeSlotsView().getSlotViews()) {
            switch (slot.getRole()) {
                case INPUT -> {
                    List<EntryKey> alternatives = slot.getAllIngredients().map(ingredients::recipeKey).distinct().toList();
                    if (!alternatives.isEmpty()) inputs.add(new SimpleIngredientNode(alternatives));
                }
                case OUTPUT -> slot.getAllIngredients().map(ingredients::recipeKey).forEach(outputs::add);
                case CATALYST -> slot.getAllIngredients().map(ingredients::recipeKey).forEach(catalysts::add);
                default -> { }
            }
        }
        R recipe = layout.getRecipe();
        if (recipe instanceof IJeiIngredientInfoRecipe info) {
            List<EntryKey> entries = info.getIngredients().stream().map(ingredients::recipeKey).toList();
            outputs.addAll(entries);
            catalysts.addAll(entries);
        }
        ResourceLocation id = layout.getRecipeCategory().getRegistryName(recipe);
        return new RecipeRecord(id == null ? null : id.toString(), categoryId, inputs, List.copyOf(outputs),
                List.copyOf(catalysts), RecipeRecord.Source.JEI,
                new JeiDelegateLayout<>(runtime, layout, ingredients, title), categoryId);
    }
}
