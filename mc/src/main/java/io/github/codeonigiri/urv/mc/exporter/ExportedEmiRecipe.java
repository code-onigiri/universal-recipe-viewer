package io.github.codeonigiri.urv.mc.exporter;

import dev.emi.emi.api.recipe.EmiRecipe;
import dev.emi.emi.api.recipe.EmiRecipeCategory;
import dev.emi.emi.api.render.EmiTexture;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.stack.EmiStack;
import dev.emi.emi.api.widget.WidgetHolder;
import io.github.codeonigiri.urv.ir.DeclarativeWidgetTree;
import io.github.codeonigiri.urv.ir.DeclarativeWidgetTree.ArrowWidget;
import io.github.codeonigiri.urv.ir.DeclarativeWidgetTree.LabelWidget;
import io.github.codeonigiri.urv.ir.DeclarativeWidgetTree.SlotWidget;
import io.github.codeonigiri.urv.ir.EntryKey;
import io.github.codeonigiri.urv.ir.RecipeRecord;
import io.github.codeonigiri.urv.mc.platform.FluidAmounts;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

import java.util.List;

public final class ExportedEmiRecipe implements EmiRecipe {
    private final EmiRecipeCategory category;
    private final ResourceLocation id;
    private final RecipeRecord recipe;
    private final DeclarativeWidgetTree layout;
    private final List<EmiIngredient> inputs;
    private final List<EmiIngredient> catalysts;
    private final List<EmiStack> outputs;

    ExportedEmiRecipe(EmiRecipeCategory category, RecipeRecord recipe) {
        this.category = category;
        this.id = ExportedRecipes.recipeId(recipe);
        this.recipe = recipe;
        this.layout = ExportedRecipes.layout(recipe);
        this.inputs = recipe.getInputs().stream().map(input -> ingredient(input.getAlternatives())).toList();
        this.catalysts = recipe.getCatalysts().stream().map(ExportedEmiRecipe::stack).filter(stack -> !stack.isEmpty())
                .map(EmiIngredient.class::cast).toList();
        this.outputs = recipe.getOutputs().stream().map(ExportedEmiRecipe::stack).filter(stack -> !stack.isEmpty()).toList();
    }

    @Override public EmiRecipeCategory getCategory() { return category; }
    @Override public ResourceLocation getId() { return id; }
    @Override public List<EmiIngredient> getInputs() { return inputs; }
    @Override public List<EmiIngredient> getCatalysts() { return catalysts; }
    @Override public List<EmiStack> getOutputs() { return outputs; }
    @Override public int getDisplayWidth() { return layout.getWidth(); }
    @Override public int getDisplayHeight() { return layout.getHeight(); }
    RecipeRecord recipe() { return recipe; }

    @Override
    public void addWidgets(WidgetHolder widgets) {
        for (var widget : layout.getWidgets()) {
            if (widget instanceof SlotWidget slot) {
                var view = widgets.addSlot(ingredient(slot.getAlternatives()), slot.getX(), slot.getY());
                if (slot.getRole() == SlotWidget.Role.OUTPUT) view.recipeContext(this);
            } else if (widget instanceof LabelWidget label) {
                widgets.addText(Component.literal(label.getText()), label.getX(), label.getY(), 0x404040, false);
            } else if (widget instanceof ArrowWidget arrow) {
                if (arrow.getDurationTicks() > 0) {
                    int milliseconds = (int) Math.min(Integer.MAX_VALUE, arrow.getDurationTicks() * 50L);
                    widgets.addFillingArrow(arrow.getX(), arrow.getY(), milliseconds);
                } else {
                    widgets.addTexture(EmiTexture.EMPTY_ARROW, arrow.getX(), arrow.getY());
                }
            }
        }
    }

    static EmiStack stack(EntryKey entry) {
        var item = ExportedRecipes.item(entry);
        if (!item.isEmpty()) return EmiStack.of(item, entry.getAmount()).setChance((float) entry.getChance());
        var fluid = ExportedRecipes.fluid(entry);
        return fluid == null ? EmiStack.EMPTY
                : EmiStack.of(fluid, FluidAmounts.toNative(entry)).setChance((float) entry.getChance());
    }

    private static EmiIngredient ingredient(List<EntryKey> alternatives) {
        return EmiIngredient.of(alternatives.stream().map(ExportedEmiRecipe::stack)
                .filter(stack -> !stack.isEmpty()).toList());
    }
}
