package io.github.codeonigiri.urv.mc.exporter;

import io.github.codeonigiri.urv.ir.DeclarativeWidgetTree;
import io.github.codeonigiri.urv.ir.DeclarativeWidgetTree.SlotWidget;
import io.github.codeonigiri.urv.ir.EntryKey;
import io.github.codeonigiri.urv.ir.RecipeRecord;

import java.util.HashSet;
import java.util.List;

public record ExportedJeiRecipe(RecipeRecord recipe, DeclarativeWidgetTree layout) {
    ExportedJeiRecipe(RecipeRecord recipe) {
        this(recipe, ExportedRecipes.layout(recipe));
    }

    List<EntryKey> invisibleIngredients(SlotWidget.Role role) {
        var declared = switch (role) {
            case INPUT -> recipe.getInputs().stream().flatMap(input -> input.getAlternatives().stream());
            case OUTPUT -> recipe.getOutputs().stream();
            case CATALYST -> recipe.getCatalysts().stream();
        };
        var visible = new HashSet<EntryKey>();
        for (var widget : layout.getWidgets()) {
            if (widget instanceof SlotWidget slot && slot.getRole() == role) {
                for (var entry : slot.getAlternatives()) visible.add(entry.identityKey());
            }
        }
        return declared.filter(entry -> visible.add(entry.identityKey())).toList();
    }
}
