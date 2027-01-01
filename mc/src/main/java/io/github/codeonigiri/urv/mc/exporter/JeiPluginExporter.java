package io.github.codeonigiri.urv.mc.exporter;

import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.registration.IRecipeCatalystRegistration;
import mezz.jei.api.registration.IRecipeCategoryRegistration;
import mezz.jei.api.registration.IRecipeRegistration;

import java.util.List;

public final class JeiPluginExporter {
    private List<ExportedJeiCategory> views = List.of();
    private List<ExportedRecipes.Category> categories = List.of();

    public void registerCategories(IRecipeCategoryRegistration registry) {
        categories = ExportedRecipes.categories(UrvPluginManager.getPluginData());
        views = categories.stream().map(category -> new ExportedJeiCategory(category, registry.getJeiHelpers()
                .getGuiHelper())).toList();
        for (var category : views) registry.addRecipeCategories(category);
    }

    public void registerRecipes(IRecipeRegistration registry) {
        for (int i = 0; i < categories.size(); i++) {
            var recipes = categories.get(i).recipes().stream().map(ExportedJeiRecipe::new).toList();
            if (!recipes.isEmpty()) registry.addRecipes(views.get(i).getRecipeType(), recipes);
        }
    }

    public void registerRecipeCatalysts(IRecipeCatalystRegistration registry) {
        for (int i = 0; i < categories.size(); i++) {
            var stacks = categories.get(i).catalysts().stream().map(ExportedRecipes::item)
                    .filter(stack -> !stack.isEmpty()).toList();
            if (!stacks.isEmpty()) registry.addRecipeCatalysts(views.get(i).getRecipeType(), VanillaTypes.ITEM_STACK, stacks);
        }
    }
}
