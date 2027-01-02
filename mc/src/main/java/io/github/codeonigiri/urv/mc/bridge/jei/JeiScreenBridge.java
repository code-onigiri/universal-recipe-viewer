package io.github.codeonigiri.urv.mc.bridge.jei;

import io.github.codeonigiri.urv.index.IndexEntry;
import io.github.codeonigiri.urv.ir.EntryKey;
import io.github.codeonigiri.urv.ir.RecipeRecord;
import io.github.codeonigiri.urv.mc.platform.ContainerLayout;
import io.github.codeonigiri.urv.mc.ui.common.ViewerBridge;
import io.github.codeonigiri.urv.spi.GuiRect;
import io.github.codeonigiri.urv.spi.RecipeClickArea;
import mezz.jei.api.gui.builder.ITooltipBuilder;
import mezz.jei.api.gui.handlers.IGhostIngredientHandler;
import mezz.jei.api.ingredients.IIngredientType;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.recipe.IFocus;
import mezz.jei.api.recipe.RecipeType;
import mezz.jei.api.recipe.category.IRecipeCategory;
import mezz.jei.api.runtime.IJeiRuntime;
import mezz.jei.api.runtime.IRecipesGui;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;

import java.lang.reflect.Proxy;
import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;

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
    public List<RecipeClickArea> clickAreas(AbstractContainerScreen<?> screen, double x, double y) {
        ContainerLayout layout = ContainerLayout.get(screen);
        try (var matches = runtime.getScreenHelper().getGuiClickableArea(screen, x - layout.left(), y - layout.top())) {
            List<RecipeClickArea> areas = new ArrayList<>();
            for (var area : matches.toList()) {
                var capture = new CategoryCapture(screen);
                area.onClick(runtime.getJeiHelpers().getFocusFactory(), capture);
                if (capture.categories.isEmpty()) continue;
                Rect2i rect = area.getArea();
                GuiRect absolute = new GuiRect(layout.left() + rect.getX(), layout.top() + rect.getY(),
                        rect.getWidth(), rect.getHeight());
                areas.add(new RecipeClickArea(absolute, List.copyOf(capture.categories)));
            }
            return areas;
        } catch (RuntimeException | LinkageError error) {
            JeiRecipeSource.LOGGER.warn("Could not query JEI recipe click areas", error);
            return List.of();
        }
    }

    @Override
    public List<Component> clickAreaTooltip(AbstractContainerScreen<?> screen, double x, double y) {
        ContainerLayout layout = ContainerLayout.get(screen);
        try (var matches = runtime.getScreenHelper().getGuiClickableArea(screen, x - layout.left(), y - layout.top())) {
            var area = matches.filter(candidate -> candidate.isTooltipEnabled()).findFirst().orElse(null);
            if (area == null) return List.of();
            List<Component> lines = new ArrayList<>();
            // JEI's non-text tooltip overload varies by Minecraft version.
            ITooltipBuilder builder = (ITooltipBuilder) Proxy.newProxyInstance(ITooltipBuilder.class.getClassLoader(),
                    new Class<?>[]{ITooltipBuilder.class}, (proxy, method, args) -> {
                        switch (method.getName()) {
                            case "add" -> addTooltipLine(lines, args[0]);
                            case "addAll" -> ((Collection<?>) args[0]).forEach(line -> addTooltipLine(lines, line));
                            case "clear" -> lines.clear();
                            case "removeAll" -> lines.removeAll((Collection<?>) args[0]);
                            case "toLegacyToComponents" -> { return new ArrayList<>(lines); }
                            default -> {}
                        }
                        return null;
                    });
            area.getTooltip(builder);
            return lines.isEmpty() ? List.of(Component.literal("Show Recipes")) : lines;
        } catch (RuntimeException | LinkageError error) {
            JeiRecipeSource.LOGGER.warn("Could not query JEI recipe click tooltip", error);
            return List.of();
        }
    }

    private static void addTooltipLine(List<Component> lines, Object line) {
        if (line instanceof Component component) lines.add(component);
        else if (line instanceof FormattedText text) lines.add(Component.literal(text.getString()));
    }

    private static final class CategoryCapture implements IRecipesGui {
        private final LinkedHashSet<String> categories = new LinkedHashSet<>();
        private final AbstractContainerScreen<?> screen;

        private CategoryCapture(AbstractContainerScreen<?> screen) {
            this.screen = screen;
        }

        @Override public void show(List<IFocus<?>> focuses) {}

        @Override
        public void showTypes(List<RecipeType<?>> recipeTypes) {
            for (var type : recipeTypes) categories.add(type.getUid().toString());
        }

        @Override
        public <T> void showRecipes(IRecipeCategory<T> category, List<T> recipes, List<IFocus<?>> focuses) {
            categories.add(category.getRecipeType().getUid().toString());
        }

        @Override
        public <T> Optional<T> getIngredientUnderMouse(IIngredientType<T> ingredientType) {
            return Optional.empty();
        }

        //? if >=1.21 {
        @Override
        public Optional<net.minecraft.client.gui.screens.Screen> getParentScreen() {
            return Optional.of(screen);
        }
        //?}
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
