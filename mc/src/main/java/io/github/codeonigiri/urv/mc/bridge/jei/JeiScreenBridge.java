package io.github.codeonigiri.urv.mc.bridge.jei;

import io.github.codeonigiri.urv.index.IndexEntry;
import io.github.codeonigiri.urv.ir.EntryKey;
import io.github.codeonigiri.urv.ir.RecipeRecord;
import io.github.codeonigiri.urv.mc.ui.common.ViewerBridge;
import mezz.jei.api.gui.handlers.IGhostIngredientHandler;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.Rect2i;

import java.util.ArrayList;
import java.util.List;

final class JeiScreenBridge implements ViewerBridge {
    private final IJeiRuntime runtime;
    private final JeiIngredients ingredients;
    private final JeiRecipeSource recipes;

    JeiScreenBridge(IJeiRuntime runtime) {
        this.runtime = runtime;
        ingredients = new JeiIngredients(runtime);
        recipes = new JeiRecipeSource(runtime, ingredients);
    }

    @Override public Iterable<RecipeRecord> getRecipes() { return recipes.getRecipes(); }
    @Override public List<IndexEntry> getItems() { return ingredients.collect(); }

    @Override
    public List<Rect2i> exclusions(AbstractContainerScreen<?> screen) {
        try (var exclusions = runtime.getScreenHelper().getGuiExclusionAreas(screen)) {
            return exclusions.toList();
        } catch (Throwable error) {
            JeiRecipeSource.LOGGER.warn("Could not query JEI GUI exclusions", error);
            return List.of();
        }
    }

    @Override
    public boolean drawIngredient(GuiGraphics graphics, EntryKey key, int x, int y) {
        try {
            var typed = ingredients.find(key).orElse(null);
            if (typed == null) return false;
            drawTyped(graphics, typed, x, y);
            return true;
        } catch (Throwable error) {
            JeiRecipeSource.LOGGER.warn("Could not draw JEI ingredient {}", key, error);
            return false;
        }
    }

    private <T> void drawTyped(GuiGraphics graphics, ITypedIngredient<T> typed, int x, int y) {
        runtime.getIngredientManager().getIngredientRenderer(typed.getType()).render(graphics, typed.getIngredient(), x, y);
    }

    @Override
    public GhostDrag startDrag(AbstractContainerScreen<?> screen, EntryKey key) {
        try {
            var typed = ingredients.find(key).orElse(null);
            if (typed == null) return null;
            return startTypedDrag(screen, typed);
        } catch (Throwable error) {
            JeiRecipeSource.LOGGER.warn("Could not begin JEI ghost ingredient drag", error);
            return null;
        }
    }

    private <T> GhostDrag startTypedDrag(AbstractContainerScreen<?> screen, ITypedIngredient<T> typed) {
        var targets = new ArrayList<DropTarget>();
        var completions = new ArrayList<Runnable>();
        var handlers = runtime.getScreenHelper().<AbstractContainerScreen<?>>getGhostIngredientHandlers(screen);
        for (var handler : handlers) {
            try {
                var available = handler.getTargetsTyped(screen, typed, true);
                if (available.isEmpty()) continue;
                completions.add(handler::onComplete);
                for (IGhostIngredientHandler.Target<T> target : available) {
                    targets.add(new DropTarget(target.getArea(), () -> target.accept(typed.getIngredient())));
                }
            } catch (Throwable error) {
                JeiRecipeSource.LOGGER.warn("Could not query JEI ghost ingredient targets", error);
            }
        }
        if (targets.isEmpty() && completions.isEmpty()) return null;
        return new GhostDrag() {
            @Override public List<Rect2i> areas() { return targets.stream().map(DropTarget::area).toList(); }

            @Override
            public boolean finish(double x, double y) {
                try {
                    for (DropTarget target : targets) {
                        Rect2i area = target.area();
                        if (x >= area.getX() && y >= area.getY()
                                && x < area.getX() + area.getWidth() && y < area.getY() + area.getHeight()) {
                            target.drop().run();
                            return true;
                        }
                    }
                } catch (Throwable error) {
                    JeiRecipeSource.LOGGER.warn("Could not drop JEI ghost ingredient", error);
                } finally {
                    cancel();
                }
                return false;
            }

            @Override
            public void cancel() {
                for (Runnable completion : completions) {
                    try {
                        completion.run();
                    } catch (Throwable error) {
                        JeiRecipeSource.LOGGER.warn("Could not complete JEI ghost ingredient drag", error);
                    }
                }
            }
        };
    }

    private record DropTarget(Rect2i area, Runnable drop) { }
}
