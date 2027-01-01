package io.github.codeonigiri.urv.mc.exporter;

import me.shedaniel.rei.api.client.registry.category.CategoryRegistry;
import me.shedaniel.rei.api.client.registry.display.DisplayRegistry;

import java.util.List;

public final class ReiPluginExporter {
    private List<ExportedRecipes.Category> categories = List.of();
    private List<ExportedReiCategory> views = List.of();

    public void registerCategories(CategoryRegistry registry) {
        categories = ExportedRecipes.categories(UrvPluginManager.getPluginData());
        views = categories.stream().map(ExportedReiCategory::new).toList();
        for (int i = 0; i < categories.size(); i++) {
            var view = views.get(i);
            registry.add(view);
            for (var catalyst : categories.get(i).catalysts()) {
                var workstation = ExportedReiDisplay.stack(catalyst);
                if (!workstation.isEmpty()) registry.addWorkstations(view.getCategoryIdentifier(), workstation);
            }
        }
    }

    public void registerDisplays(DisplayRegistry registry) {
        for (int i = 0; i < categories.size(); i++) {
            var id = views.get(i).getCategoryIdentifier();
            for (var recipe : categories.get(i).recipes()) registry.add(new ExportedReiDisplay(id, recipe));
        }
    }
}
