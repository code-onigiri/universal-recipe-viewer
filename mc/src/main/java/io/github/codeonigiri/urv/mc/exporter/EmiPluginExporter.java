package io.github.codeonigiri.urv.mc.exporter;

import dev.emi.emi.api.EmiRegistry;
import dev.emi.emi.api.recipe.EmiRecipeCategory;
import net.minecraft.network.chat.Component;

public final class EmiPluginExporter {
    public void register(EmiRegistry registry) {
        for (var category : ExportedRecipes.categories(UrvPluginManager.getPluginData())) {
            var icon = ExportedEmiRecipe.stack(category.definition().getIcon());
            var view = new EmiRecipeCategory(category.id(), icon) {
                @Override
                public Component getName() {
                    return Component.literal(category.definition().getTitle());
                }
            };
            registry.addCategory(view);
            for (var catalyst : category.catalysts()) {
                var workstation = ExportedEmiRecipe.stack(catalyst);
                if (!workstation.isEmpty()) registry.addWorkstation(view, workstation);
            }
            for (var recipe : category.recipes()) registry.addRecipe(new ExportedEmiRecipe(view, recipe));
        }
    }
}
