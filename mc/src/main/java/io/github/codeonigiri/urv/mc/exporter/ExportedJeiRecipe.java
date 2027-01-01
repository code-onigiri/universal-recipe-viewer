package io.github.codeonigiri.urv.mc.exporter;

import io.github.codeonigiri.urv.ir.DeclarativeWidgetTree;
import io.github.codeonigiri.urv.ir.RecipeRecord;

public record ExportedJeiRecipe(RecipeRecord recipe, DeclarativeWidgetTree layout) {
    ExportedJeiRecipe(RecipeRecord recipe) {
        this(recipe, ExportedRecipes.layout(recipe));
    }
}
