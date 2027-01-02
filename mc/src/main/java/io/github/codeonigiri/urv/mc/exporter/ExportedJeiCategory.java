package io.github.codeonigiri.urv.mc.exporter;

import io.github.codeonigiri.urv.ir.DeclarativeWidgetTree.ArrowWidget;
import io.github.codeonigiri.urv.ir.DeclarativeWidgetTree.LabelWidget;
import io.github.codeonigiri.urv.ir.DeclarativeWidgetTree.SlotWidget;
import io.github.codeonigiri.urv.ir.EntryKey;
import io.github.codeonigiri.urv.mc.platform.FluidAmounts;
import io.github.codeonigiri.urv.mc.platform.OutputChance;
import mezz.jei.api.constants.VanillaTypes;
import mezz.jei.api.gui.builder.IIngredientAcceptor;
import mezz.jei.api.gui.builder.IRecipeLayoutBuilder;
import mezz.jei.api.gui.drawable.IDrawable;
import mezz.jei.api.gui.ingredient.IRecipeSlotView;
import mezz.jei.api.gui.ingredient.IRecipeSlotsView;
import mezz.jei.api.helpers.IGuiHelper;
import mezz.jei.api.helpers.IJeiHelpers;
import mezz.jei.api.ingredients.IIngredientTypeWithSubtypes;
import mezz.jei.api.recipe.IFocusGroup;
import mezz.jei.api.recipe.RecipeIngredientRole;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.material.Fluid;

import java.util.HashMap;
import java.util.Map;

public final class ExportedJeiCategory implements IRecipeCategory<ExportedJeiRecipe> {
    private final ExportedRecipes.Category category;
    private final RecipeType<ExportedJeiRecipe> type;
    private final IJeiHelpers helpers;
    private final IGuiHelper gui;
    private final IDrawable background;
    private final IDrawable icon;
    private final Map<Integer, IDrawable> arrows = new HashMap<>();

    ExportedJeiCategory(ExportedRecipes.Category category, IJeiHelpers helpers) {
        this.category = category;
        this.type = new RecipeType<>(category.id(), ExportedJeiRecipe.class);
        this.helpers = helpers;
        this.gui = helpers.getGuiHelper();
        this.background = gui.createBlankDrawable(category.width(), category.height());
        var stack = ExportedRecipes.item(category.definition().getIcon());
        this.icon = stack.isEmpty() ? null : gui.createDrawableIngredient(VanillaTypes.ITEM_STACK, stack);
    }

    @Override public RecipeType<ExportedJeiRecipe> getRecipeType() { return type; }
    @Override public Component getTitle() { return Component.literal(category.definition().getTitle()); }
    @Override public IDrawable getBackground() { return background; }
    @Override public IDrawable getIcon() { return icon; }

    @Override
    public ResourceLocation getRegistryName(ExportedJeiRecipe recipe) {
        return ExportedRecipes.recipeId(recipe.recipe());
    }

    @Override
    public void setRecipe(IRecipeLayoutBuilder builder, ExportedJeiRecipe recipe, IFocusGroup focuses) {
        for (var widget : recipe.layout().getWidgets()) {
            if (!(widget instanceof SlotWidget slot)) continue;
            var target = builder.addSlot(jeiRole(slot.getRole()), slot.getX() + 1, slot.getY() + 1)
                    .setBackground(gui.getSlotDrawable(), -1, -1);
            for (var entry : slot.getAlternatives()) {
                addIngredient(target, entry);
                if (slot.getRole() != SlotWidget.Role.OUTPUT) continue;
                String chance = OutputChance.label(entry, recipe.recipe().getOutputs());
                if (chance != null) {
                    target.addRichTooltipCallback((view, tooltip) -> {
                        if (isDisplayed(view, entry)) tooltip.add(Component.literal(chance));
                    });
                }
            }
        }
        for (var role : SlotWidget.Role.values()) {
            var missing = recipe.invisibleIngredients(role);
            if (missing.isEmpty()) continue;
            var target = builder.addInvisibleIngredients(jeiRole(role));
            for (var entry : missing) addIngredient(target, entry);
        }
    }

    private static RecipeIngredientRole jeiRole(SlotWidget.Role role) {
        return switch (role) {
            case INPUT -> RecipeIngredientRole.INPUT;
            case OUTPUT -> RecipeIngredientRole.OUTPUT;
            case CATALYST -> RecipeIngredientRole.CATALYST;
        };
    }

    private static void addIngredient(IIngredientAcceptor<?> target, EntryKey entry) {
        var stack = ExportedRecipes.item(entry);
        if (!stack.isEmpty()) {
            target.addItemStack(stack);
        } else {
            var fluid = ExportedRecipes.fluid(entry);
            if (fluid != null) target.addFluidStack(fluid, FluidAmounts.toNative(entry));
        }
    }

    private boolean isDisplayed(IRecipeSlotView view, EntryKey entry) {
        if (entry.getType() == EntryKey.Type.ITEM) {
            var stack = ExportedRecipes.item(entry);
            return !stack.isEmpty() && view.getDisplayedItemStack().filter(item -> ItemStack.matches(item, stack)).isPresent();
        }
        Fluid fluid = ExportedRecipes.fluid(entry);
        return fluid != null && isDisplayedFluid(view, helpers.getPlatformFluidHelper().getFluidIngredientType(),
                fluid, FluidAmounts.toNative(entry));
    }

    private <T> boolean isDisplayedFluid(IRecipeSlotView view, IIngredientTypeWithSubtypes<Fluid, T> type,
                                         Fluid fluid, long amount) {
        return view.getDisplayedIngredient(type).filter(stack -> type.getBase(stack) == fluid
                && helpers.getIngredientManager().getIngredientHelper(type).getAmount(stack) == amount).isPresent();
    }

    @Override
    public void draw(ExportedJeiRecipe recipe, IRecipeSlotsView slots, GuiGraphics graphics, double mouseX, double mouseY) {
        for (var widget : recipe.layout().getWidgets()) {
            if (widget instanceof LabelWidget label) {
                graphics.drawString(Minecraft.getInstance().font, label.getText(), label.getX(), label.getY(),
                        0xFF404040, false);
            } else if (widget instanceof ArrowWidget arrow) {
                gui.getRecipeArrow().draw(graphics, arrow.getX(), arrow.getY());
                if (arrow.getDurationTicks() > 0) {
                    arrows.computeIfAbsent(arrow.getDurationTicks(), gui::createAnimatedRecipeArrow)
                            .draw(graphics, arrow.getX(), arrow.getY());
                }
            }
        }
    }
}
