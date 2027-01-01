package io.github.codeonigiri.urv.mc.bridge.emi;

import dev.emi.emi.api.EmiApi;
import dev.emi.emi.api.EmiExclusionArea;
import dev.emi.emi.api.recipe.EmiRecipe;
import dev.emi.emi.api.recipe.EmiRecipeManager;
import dev.emi.emi.api.recipe.handler.EmiCraftContext;
import dev.emi.emi.api.stack.EmiIngredient;
import dev.emi.emi.api.widget.Bounds;
import dev.emi.emi.registry.EmiDragDropHandlers;
import dev.emi.emi.registry.EmiExclusionAreas;
import dev.emi.emi.registry.EmiRecipeFiller;
import dev.emi.emi.runtime.EmiReloadManager;
import io.github.codeonigiri.urv.index.IndexEntry;
import io.github.codeonigiri.urv.ir.EntryKey;
import io.github.codeonigiri.urv.ir.RecipeRecord;
import io.github.codeonigiri.urv.mc.ui.common.DelegateCanvas;
import io.github.codeonigiri.urv.mc.ui.common.ViewerBridge;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.AbstractContainerMenu;

import java.util.ArrayList;
import java.util.List;

final class EmiScreenBridge implements ViewerBridge {
    private final EmiIngredients ingredients = new EmiIngredients();
    private final EmiRecipeSource recipes = new EmiRecipeSource(ingredients, EmiScreenBridge::readyManager);

    private static EmiRecipeManager readyManager() {
        return EmiReloadManager.isLoaded() ? EmiApi.getRecipeManager() : null;
    }

    @Override public Object contentVersion() { return readyManager(); }
    @Override public Iterable<RecipeRecord> getRecipes() { return recipes.getRecipes(); }
    @Override public List<IndexEntry> getItems() { return readyManager() == null ? List.of() : ingredients.collect(); }

    @Override
    public boolean drawIngredient(GuiGraphics graphics, EntryKey key, int x, int y) {
        if (!EmiReloadManager.isLoaded()) return false;
        try {
            var stack = ingredients.find(key);
            if (stack.isEmpty()) return false;
            stack.render(graphics, x, y, 0);
            return true;
        } catch (Throwable error) {
            EmiRecipeSource.LOGGER.warn("Could not draw EMI ingredient {}", key, error);
            return false;
        }
    }

    @Override
    public List<Rect2i> exclusions(AbstractContainerScreen<?> screen) {
        if (!EmiReloadManager.isLoaded()) return List.of();
        List<Rect2i> result = new ArrayList<>();
        var specific = EmiExclusionAreas.fromClass.get(screen.getClass());
        if (specific != null) for (var area : specific) addExclusions(area, screen, result);
        for (var area : EmiExclusionAreas.generic) addExclusions(area, screen, result);
        return result;
    }

    @SuppressWarnings("unchecked")
    private static void addExclusions(EmiExclusionArea<?> area, AbstractContainerScreen<?> screen, List<Rect2i> result) {
        try {
            ((EmiExclusionArea<AbstractContainerScreen<?>>) area).addExclusionArea(screen, (Bounds bounds) -> {
                if (!bounds.empty() && bounds.right() > bounds.x() && bounds.bottom() > bounds.y()) {
                    result.add(new Rect2i(bounds.x(), bounds.y(), bounds.width(), bounds.height()));
                }
            });
        } catch (Throwable error) {
            EmiRecipeSource.LOGGER.warn("Could not query EMI GUI exclusions from {}", area.getClass().getName(), error);
        }
    }

    @Override
    public GhostDrag startDrag(AbstractContainerScreen<?> screen, EntryKey key) {
        if (!EmiReloadManager.isLoaded()) return null;
        if (!EmiDragDropHandlers.fromClass.containsKey(screen.getClass()) && EmiDragDropHandlers.generic.isEmpty()) {
            return null;
        }
        try {
            var stack = ingredients.find(key);
            return stack.isEmpty() ? null : new EmiGhostDrag(screen, stack);
        } catch (Throwable error) {
            EmiRecipeSource.LOGGER.warn("Could not begin EMI ghost ingredient drag", error);
            return null;
        }
    }

    static <T extends AbstractContainerMenu> DelegateCanvas.Transfer transfer(EmiRecipe recipe,
            AbstractContainerScreen<T> screen, boolean maxTransfer) {
        if (!EmiReloadManager.isLoaded()) return null;
        var handler = EmiRecipeFiller.getFirstValidHandler(recipe, screen);
        if (handler == null || !handler.supportsRecipe(recipe)) return null;
        int amount = maxTransfer ? Integer.MAX_VALUE : 1;
        var type = EmiCraftContext.Type.FILL_BUTTON;
        var destination = EmiCraftContext.Destination.NONE;
        var context = new EmiCraftContext<>(screen, handler.getInventory(screen), type, destination, 1);
        boolean allowed = handler.canCraft(recipe, context);
        var tooltip = allowed
                ? Component.literal(maxTransfer ? "Transfer as many as possible" : "Transfer recipe")
                : Component.translatable("emi.not_enough_ingredients");
        return new DelegateCanvas.Transfer(allowed, List.of(tooltip),
                () -> EmiRecipeFiller.performFill(recipe, screen, type, destination, amount));
    }

    private record EmiGhostDrag(AbstractContainerScreen<?> screen, EmiIngredient stack) implements GhostDrag {
        @Override public List<Rect2i> areas() { return List.of(); }

        @Override
        public void renderTargets(GuiGraphics graphics, int x, int y) {
            try {
                if (EmiReloadManager.isLoaded()) EmiDragDropHandlers.render(screen, stack, graphics, x, y, 0);
            } catch (Throwable error) {
                EmiRecipeSource.LOGGER.warn("Could not render EMI ghost ingredient targets", error);
            }
        }

        @Override
        public boolean finish(double x, double y) {
            try {
                return EmiReloadManager.isLoaded() && EmiDragDropHandlers.dropStack(screen, stack, (int) x, (int) y);
            } catch (Throwable error) {
                EmiRecipeSource.LOGGER.warn("Could not drop EMI ghost ingredient", error);
                return false;
            }
        }

        @Override public void cancel() { }
    }
}
