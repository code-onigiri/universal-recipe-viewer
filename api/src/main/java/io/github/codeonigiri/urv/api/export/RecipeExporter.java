package io.github.codeonigiri.urv.api.export;

import io.github.codeonigiri.urv.api.declarative.CategoryDefinition;
import io.github.codeonigiri.urv.api.declarative.PluginData;
import io.github.codeonigiri.urv.api.declarative.TransferDefinition;
import io.github.codeonigiri.urv.ir.RecipeRecord;

public interface RecipeExporter {
    void export(RecipeRecord recipe);

    default void exportCategory(CategoryDefinition category) {
    }

    default void exportTransfer(TransferDefinition transfer) {
    }

    default void export(PluginData data) {
        data.getCategories().forEach(this::exportCategory);
        data.getRecipes().forEach(this::export);
        data.getTransfers().forEach(this::exportTransfer);
    }
}
