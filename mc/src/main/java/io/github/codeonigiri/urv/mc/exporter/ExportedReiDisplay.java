package io.github.codeonigiri.urv.mc.exporter;

import io.github.codeonigiri.urv.ir.DeclarativeWidgetTree;
import io.github.codeonigiri.urv.ir.EntryKey;
import io.github.codeonigiri.urv.ir.RecipeRecord;
import io.github.codeonigiri.urv.mc.platform.FluidAmounts;
import me.shedaniel.rei.api.common.category.CategoryIdentifier;
import me.shedaniel.rei.api.common.display.Display;
import me.shedaniel.rei.api.common.entry.EntryIngredient;
import me.shedaniel.rei.api.common.entry.EntryStack;
import me.shedaniel.rei.api.common.util.EntryStacks;
import net.minecraft.resources.ResourceLocation;

import java.util.List;
import java.util.Optional;

public final class ExportedReiDisplay implements Display {
    private final CategoryIdentifier<ExportedReiDisplay> category;
    private final ResourceLocation id;
    private final RecipeRecord recipe;
    private final DeclarativeWidgetTree layout;
    private final List<EntryIngredient> inputs;
    private final List<EntryIngredient> outputs;

    ExportedReiDisplay(CategoryIdentifier<ExportedReiDisplay> category, RecipeRecord recipe) {
        this.category = category;
        this.recipe = recipe;
        this.id = ExportedRecipes.recipeId(recipe);
        this.layout = ExportedRecipes.layout(recipe);
        this.inputs = recipe.getInputs().stream().map(input -> ingredient(input.getAlternatives())).toList();
        this.outputs = recipe.getOutputs().stream().map(entry -> ingredient(List.of(entry))).toList();
    }

    @Override public CategoryIdentifier<ExportedReiDisplay> getCategoryIdentifier() { return category; }
    @Override public Optional<ResourceLocation> getDisplayLocation() { return Optional.ofNullable(id); }
    @Override public List<EntryIngredient> getInputEntries() { return inputs; }
    @Override public List<EntryIngredient> getOutputEntries() { return outputs; }

    DeclarativeWidgetTree layout() { return layout; }
    RecipeRecord recipe() { return recipe; }

    static EntryIngredient ingredient(List<EntryKey> entries) {
        var builder = EntryIngredient.builder();
        for (var entry : entries) {
            var stack = stack(entry);
            if (!stack.isEmpty()) builder.add(stack);
        }
        return builder.build();
    }

    static EntryStack<?> stack(EntryKey entry) {
        var item = ExportedRecipes.item(entry);
        if (!item.isEmpty()) return EntryStacks.of(item);
        var fluid = ExportedRecipes.fluid(entry);
        return fluid == null ? EntryStack.empty() : EntryStacks.of(fluid, FluidAmounts.toNative(entry));
    }
}
