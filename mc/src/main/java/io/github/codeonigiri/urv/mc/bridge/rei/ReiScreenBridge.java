package io.github.codeonigiri.urv.mc.bridge.rei;

import io.github.codeonigiri.urv.index.IndexEntry;
import io.github.codeonigiri.urv.ir.EntryKey;
import io.github.codeonigiri.urv.ir.RecipeRecord;
import io.github.codeonigiri.urv.mc.ui.common.DelegateCanvas;
import io.github.codeonigiri.urv.mc.ui.common.ViewerBridge;
import io.github.codeonigiri.urv.spi.GuiRect;
import io.github.codeonigiri.urv.spi.RecipeClickArea;
import me.shedaniel.math.Point;
import me.shedaniel.math.Rectangle;
import me.shedaniel.rei.api.client.gui.drag.DraggedAcceptorResult;
import me.shedaniel.rei.api.client.gui.drag.DraggableStack;
import me.shedaniel.rei.api.client.gui.drag.DraggingContext;
import me.shedaniel.rei.api.client.gui.drag.component.DraggableComponent;
import me.shedaniel.rei.api.client.gui.drag.component.DraggableComponentVisitor;
import me.shedaniel.rei.api.client.registry.screen.ClickArea;
import me.shedaniel.rei.api.client.registry.screen.ScreenRegistry;
import me.shedaniel.rei.api.client.registry.transfer.TransferHandler;
import me.shedaniel.rei.api.client.registry.transfer.TransferHandlerRegistry;
import me.shedaniel.rei.api.common.display.Display;
import me.shedaniel.rei.api.common.entry.EntryStack;
import me.shedaniel.rei.api.common.plugins.PluginManager;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;

final class ReiScreenBridge implements ViewerBridge {
    private final ReiIngredients ingredients = new ReiIngredients();
    private final ReiRecipeSource recipes = new ReiRecipeSource(ingredients);
    private volatile Object version = new Object();
    private static final Set<Class<?>> failedHandlers = new HashSet<>();

    void reloaded() { version = new Object(); }

    private static boolean ready() { return !PluginManager.areAnyReloading(); }

    @Override public Object contentVersion() { return ready() ? version : null; }
    @Override public Iterable<RecipeRecord> getRecipes() { return ready() ? recipes.getRecipes() : List.of(); }
    @Override public List<IndexEntry> getItems() { return ready() ? ingredients.collect() : List.of(); }

    @Override
    public List<RecipeClickArea> clickAreas(AbstractContainerScreen<?> screen, double x, double y) {
        GuiRect point = new GuiRect((int) Math.floor(x), (int) Math.floor(y), 1, 1);
        List<String> categories = new ArrayList<>();
        for (var result : clickResults(screen, x, y)) {
            result.getCategories().forEach(id -> categories.add(id.getIdentifier().toString()));
        }
        return categories.isEmpty() ? List.of() : List.of(new RecipeClickArea(point, categories));
    }

    @Override
    public List<Component> clickAreaTooltip(AbstractContainerScreen<?> screen, double x, double y) {
        for (var result : clickResults(screen, x, y)) {
            if (result.getCategories().findAny().isEmpty()) continue;
            Component[] tooltip = result.getTooltips();
            return tooltip == null || tooltip.length == 0
                    ? List.of(Component.literal("Show Recipes")) : Arrays.asList(tooltip);
        }
        return List.of();
    }

    @SuppressWarnings("unchecked")
    private static <T extends AbstractContainerScreen<?>> List<ClickArea.Result> clickResults(T screen, double x, double y) {
        if (!ready()) return List.of();
        try {
            Point point = new Point((int) Math.floor(x), (int) Math.floor(y));
            return ScreenRegistry.getInstance().evaluateClickArea((Class<T>) screen.getClass(),
                    new ClickArea.ClickAreaContext<T>() {
                        @Override public T getScreen() { return screen; }
                        @Override public Point getMousePosition() { return point; }
                    });
        } catch (RuntimeException | LinkageError error) {
            ReiRecipeSource.LOGGER.warn("Could not query REI recipe click areas", error);
            return List.of();
        }
    }

    @Override
    public boolean drawIngredient(GuiGraphics graphics, EntryKey key, int x, int y) {
        if (!ready()) return false;
        try {
            var stack = ingredients.find(key);
            if (stack.isEmpty()) return false;
            stack.render(graphics, new Rectangle(x, y, 16, 16), -1, -1, 0);
            return true;
        } catch (Throwable error) {
            ReiRecipeSource.LOGGER.warn("Could not draw REI ingredient {}", key, error);
            return false;
        }
    }

    @Override
    public List<Rect2i> exclusions(AbstractContainerScreen<?> screen) {
        if (!ready()) return List.of();
        try {
            return ScreenRegistry.getInstance().exclusionZones().getExclusionZones(screen).stream()
                    .filter(area -> area.width > 0 && area.height > 0)
                    .map(area -> new Rect2i(area.x, area.y, area.width, area.height)).toList();
        } catch (Throwable error) {
            ReiRecipeSource.LOGGER.warn("Could not query REI GUI exclusions", error);
            return List.of();
        }
    }

    static DelegateCanvas.Transfer transfer(Display display, AbstractContainerScreen<?> screen, boolean max) {
        if (!ready()) return null;
        var result = evaluate(display, screen, max, false);
        if (result == null) return null;
        Component tooltip = result.getError() == null
                ? Component.literal(result.isSuccessful() ? (max ? "Transfer as many as possible" : "Transfer recipe")
                        : "Cannot transfer recipe") : result.getError();
        return new DelegateCanvas.Transfer(result.isSuccessful(), List.of(tooltip), () -> {
            if (!ready()) return false;
            var applied = evaluate(display, screen, max, true);
            return applied != null && applied.isSuccessful();
        });
    }

    private static TransferHandler.Result evaluate(Display display, AbstractContainerScreen<?> screen,
                                                   boolean max, boolean execute) {
        var context = TransferHandler.Context.create(execute, max, screen, display);
        TransferHandler.Result last = null;
        for (TransferHandler handler : TransferHandlerRegistry.getInstance()) {
            try {
                var applicability = handler.checkApplicable(context);
                if (!applicability.isApplicable()) continue;
                var result = applicability.isSuccessful() ? handler.handle(context) : applicability.getError();
                if (result.isApplicable()) last = result;
                if (result.isSuccessful() || result.isBlocking()) return result;
            } catch (Throwable error) {
                if (failedHandlers.add(handler.getClass())) {
                    ReiRecipeSource.LOGGER.warn("REI transfer handler failed: {}", handler.getClass().getName(), error);
                }
                if (execute) return null;
            }
        }
        return last;
    }

    @Override
    public GhostDrag startDrag(AbstractContainerScreen<?> screen, EntryKey key) {
        if (!ready()) return null;
        try {
            var stack = ingredients.find(key);
            if (stack.isEmpty()) return null;
            List<DraggableComponentVisitor<Screen>> visitors = new ArrayList<>();
            for (var visitor : ScreenRegistry.getInstance().getDraggableComponentVisitors()) {
                try {
                    if (visitor.isHandingScreen(screen)) visitors.add(visitor);
                } catch (Throwable error) {
                    ReiRecipeSource.LOGGER.warn("Could not query REI drag visitor {}", visitor.getClass().getName(), error);
                }
            }
            return visitors.isEmpty() ? null : new ReiGhostDrag(screen, stack, visitors);
        } catch (Throwable error) {
            ReiRecipeSource.LOGGER.warn("Could not begin REI ghost ingredient drag", error);
            return null;
        }
    }

    private static final class ReiGhostDrag implements GhostDrag, DraggingContext<Screen>, DraggableStack {
        private final Screen screen;
        private final EntryStack<?> stack;
        private final List<DraggableComponentVisitor<Screen>> visitors;
        private Point position;

        ReiGhostDrag(Screen screen, EntryStack<?> stack, List<DraggableComponentVisitor<Screen>> visitors) {
            this.screen = screen;
            this.stack = stack;
            this.visitors = visitors;
        }

        @Override public Screen getScreen() { return screen; }
        @Override public EntryStack<?> getStack() { return stack; }
        @Override public DraggableStack getCurrentStack() { return this; }
        @Override public DraggableComponent<?> getDragged() { return this; }
        @Override public Point getCurrentPosition() { return position; }
        @Override public Rectangle getCurrentBounds() { return getOriginBounds(position); }
        @Override public void renderBack(DraggableComponent<?> component, Point start, Supplier<Point> end) { }
        @Override public void renderBack(DraggableComponent<?> component, Rectangle start, Supplier<Rectangle> end) { }
        @Override public void drag() { }
        @Override public void cancel() { }
        @Override public List<Rect2i> areas() { return List.of(); }

        @Override
        public void renderTargets(GuiGraphics graphics, int x, int y) {
            if (!ready()) return;
            position = new Point(x, y);
            for (var visitor : visitors) {
                try (var bounds = visitor.getDraggableAcceptingBounds(this, this)) {
                    bounds.forEach(provider -> provider.bounds().forAllBoxes((x1, y1, z1, x2, y2, z2) ->
                            graphics.fill((int) x1, (int) y1, (int) x2, (int) y2, 0x60A0E0A0)));
                } catch (Throwable error) {
                    ReiRecipeSource.LOGGER.warn("Could not render REI ghost ingredient targets", error);
                }
            }
        }

        @Override
        public boolean finish(double x, double y) {
            if (!ready()) return false;
            position = new Point((int) x, (int) y);
            for (var visitor : visitors) {
                try {
                    if (visitor.acceptDragged(this, this) != DraggedAcceptorResult.PASS) return true;
                } catch (Throwable error) {
                    ReiRecipeSource.LOGGER.warn("Could not drop REI ghost ingredient", error);
                }
            }
            return false;
        }
    }
}
