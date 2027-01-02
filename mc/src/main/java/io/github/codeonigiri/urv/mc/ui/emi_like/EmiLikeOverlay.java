package io.github.codeonigiri.urv.mc.ui.emi_like;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.codeonigiri.urv.index.IndexEntry;
import io.github.codeonigiri.urv.ir.EntryKey;
import io.github.codeonigiri.urv.mc.platform.ContainerLayout;
import io.github.codeonigiri.urv.mc.platform.PlatformStackHandle;
import io.github.codeonigiri.urv.mc.platform.UrvClientRuntime;
import io.github.codeonigiri.urv.mc.ui.common.OverlayGraphics;
import io.github.codeonigiri.urv.mc.ui.common.OverlayGraphics.Hit;
import io.github.codeonigiri.urv.mc.ui.common.OverlayGraphics.Rect;
import io.github.codeonigiri.urv.mc.ui.common.PluginGuiBridge;
import io.github.codeonigiri.urv.mc.ui.common.ViewerBridge;
import io.github.codeonigiri.urv.mc.ui.common.ViewerBridgeRegistry;
import io.github.codeonigiri.urv.mc.ui.common.ViewerOverlay;
import io.github.codeonigiri.urv.spi.ExclusionZoneLayout;
import io.github.codeonigiri.urv.spi.GuiRect;
import io.github.codeonigiri.urv.spi.RecipeClickArea;
import io.github.codeonigiri.urv.state.ViewerMode;
import io.github.codeonigiri.urv.state.ViewerState;
import io.github.codeonigiri.urv.state.ViewerState.RecipeVisit;
import io.github.codeonigiri.urv.tree.CraftingTreePlan;
import io.github.codeonigiri.urv.tree.CraftingTreePlanner;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.recipebook.RecipeUpdateListener;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
import net.minecraft.world.inventory.Slot;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.function.IntConsumer;

import static io.github.codeonigiri.urv.mc.ui.common.OverlayGraphics.MUTED;
import static io.github.codeonigiri.urv.mc.ui.common.OverlayGraphics.SLOT;
import static io.github.codeonigiri.urv.mc.ui.common.OverlayGraphics.TEXT;
import static io.github.codeonigiri.urv.mc.ui.common.OverlayGraphics.WHITE;

public final class EmiLikeOverlay implements ViewerOverlay {
    private static final int PANEL_WIDTH = 170;
    private static final int RECIPE_BOOK_SPACE = 149;
    private static final int MARGIN = 6;
    private static final int GRID_BACKING = 0x33000000;
    private static final int INDEX_CHROME = 38;
    private static final int PADDING = 4;

    private final UrvClientRuntime runtime;
    private final ViewerState state;
    private AbstractContainerScreen<?> activeScreen;
    private EditBox searchBox;
    private Rect searchBounds;
    private Rect favoriteBounds;
    private Rect pinnedTreeBounds;
    private Rect indexBounds;
    private List<Hit> hits = List.of();
    private List<IndexEntry> results = List.of();
    private String indexedQuery;
    private CompletableFuture<Void> indexedRebuild;
    private int page;
    private int pages = 1;
    private int favoritePage;
    private int favoritePages = 1;
    private RecipeOverlayView modal;
    private EntryKey pinnedTarget;
    private long pinnedBatch;
    private long pinnedRecipeRevision;
    private CraftingTreePlanner pinnedPlanner;
    private CraftingTreePlan pinnedPlan;
    private PendingDrag pendingDrag;
    private final List<ViewerBridge.GhostDrag> ghostDrags = new ArrayList<>();

    public EmiLikeOverlay(UrvClientRuntime runtime) {
        this.runtime = runtime;
        this.state = runtime.getState();
    }

    @Override
    public boolean isVisible(AbstractContainerScreen<?> screen) {
        Minecraft minecraft = Minecraft.getInstance();
        return minecraft.level != null && minecraft.player != null && state.getMode() == ViewerMode.EMI_LIKE
                && !ViewerBridgeRegistry.isNativeUi();
    }

    @Override
    public void render(AbstractContainerScreen<?> screen, GuiGraphics graphics, int mouseX, int mouseY) {
        if (activeScreen != screen) {
            cancelDrag();
            activeScreen = screen;
            closeModal();
            searchBox = null;
        }
        runtime.refresh(Minecraft.getInstance());
        refreshResults();
        ContainerLayout container = ContainerLayout.get(screen);
        int leftLimit = container.left();
        if (screen instanceof RecipeUpdateListener listener && listener.getRecipeBookComponent().isVisible()) {
            leftLimit -= RECIPE_BOOK_SPACE;
        }
        List<GuiRect> exclusions = PluginGuiBridge.exclusions(runtime.getPluginData(), screen);
        for (var bridge : ViewerBridgeRegistry.active().values()) {
            for (Rect2i area : bridge.exclusions(screen)) {
                exclusions.add(new GuiRect(area.getX(), area.getY(), area.getWidth(), area.getHeight()));
            }
        }
        int leftWidth = Math.min(PANEL_WIDTH, leftLimit - MARGIN * 2);
        int indexX = container.left() + container.width() + MARGIN;
        int indexWidth = Math.min(PANEL_WIDTH, screen.width - indexX - MARGIN);
        int availableHeight = screen.height - MARGIN * 2;
        Rect favorites = freePanel(MARGIN, leftWidth, availableHeight, 91, exclusions);
        Rect index = freePanel(indexX, indexWidth, availableHeight, SLOT + INDEX_CHROME, exclusions);

        OverlayGraphics ui = new OverlayGraphics(graphics, mouseX, mouseY);
        pinnedTreeBounds = null;
        if (favorites != null) drawFavorites(ui, favorites);
        else favoriteBounds = null;
        if (index != null) drawIndex(ui, index);
        else {
            indexBounds = null;
            searchBounds = null;
            searchBox = null;
        }
        graphics.pose().pushPose();
        try {
            Rect workspaceButton = new Rect((screen.width - 68) / 2, 4, 68, 16);
            if (modal != null) {
                graphics.pose().translate(0, 0, 450);
                ui = new OverlayGraphics(graphics, mouseX, mouseY);
                modal.render(ui, screen, workspaceButton.y() + workspaceButton.height());
            }
            ui.button(workspaceButton, "Workspace", false, () -> {
                if (searchBox != null) searchBox.setFocused(false);
                state.setMode(ViewerMode.WORKSPACE);
            });
            hits = ui.hits;
            updateDrag(screen, mouseX, mouseY);
            if (ghostDrags.isEmpty()) {
                if (modal == null && pendingDrag == null && !overPanels(mouseX, mouseY) && hitAt(mouseX, mouseY) == null) {
                    List<Component> tooltip = clickAreaTooltip(screen, container, mouseX, mouseY);
                    if (!tooltip.isEmpty()) ui.tooltip(tooltip);
                }
                ui.tooltip();
            } else drawDrag(ui);
        } finally {
            graphics.pose().popPose();
        }
    }

    private static Rect freePanel(int x, int width, int height, int minHeight, List<GuiRect> exclusions) {
        return ExclusionZoneLayout.largestFreeRectangle(new GuiRect(x, MARGIN, width, height),
                exclusions, SLOT + PADDING * 2, minHeight)
                .map(area -> new Rect(area.getX(), area.getY(), area.getWidth(), area.getHeight())).orElse(null);
    }

    private List<Component> clickAreaTooltip(AbstractContainerScreen<?> screen, ContainerLayout container, int x, int y) {
        List<RecipeClickArea> areas = PluginGuiBridge.clickAreas(runtime.getPluginData(), screen, container.left(), container.top());
        RecipeClickArea area = RecipeOverlayView.findClickArea(runtime.getRecipeIndex(), areas, x, y);
        if (area != null) {
            return List.of(Component.literal(area.getTooltip() == null ? "Show Recipes" : area.getTooltip()));
        }
        for (var bridge : ViewerBridgeRegistry.active().values()) {
            List<Component> tooltip = bridge.clickAreaTooltip(screen, x, y);
            if (!tooltip.isEmpty()) return tooltip;
        }
        return List.of();
    }

    private boolean openClickArea(AbstractContainerScreen<?> screen, double x, double y) {
        ContainerLayout container = ContainerLayout.get(screen);
        List<RecipeClickArea> areas = PluginGuiBridge.clickAreas(runtime.getPluginData(), screen, container.left(), container.top());
        if (openClickArea(areas, x, y)) return true;
        for (var bridge : ViewerBridgeRegistry.active().values()) {
            if (openClickArea(bridge.clickAreas(screen, x, y), x, y)) return true;
        }
        return false;
    }

    private boolean openClickArea(List<RecipeClickArea> areas, double x, double y) {
        RecipeClickArea area = RecipeOverlayView.findClickArea(runtime.getRecipeIndex(), areas, x, y);
        if (area == null) return false;
        cancelDrag();
        hits = List.of();
        modal = new RecipeOverlayView(runtime, area.getCategoryIds(), this::closeModal);
        return true;
    }

    private void refreshResults() {
        CompletableFuture<Void> rebuild = runtime.getItemRebuild();
        String query = state.getSearchQuery();
        if (!query.equals(indexedQuery) || (rebuild != indexedRebuild && rebuild.isDone())) {
            results = runtime.getSearchIndex().search(query);
            indexedQuery = query;
            if (rebuild.isDone()) indexedRebuild = rebuild;
        }
    }

    private void drawIndex(OverlayGraphics ui, Rect area) {
        int x = area.x();
        int y = area.y();
        int width = area.width();
        int columns = Math.max(1, (width - PADDING * 2) / SLOT);
        int rows = Math.max(1, (area.height() - INDEX_CHROME) / SLOT);
        int capacity = columns * rows;
        pages = pageCount(results.size(), capacity);
        page = Math.min(page, pages - 1);
        int panelHeight = rows * SLOT + INDEX_CHROME;
        indexBounds = new Rect(x, y, width, panelHeight);
        ui.fill(indexBounds, GRID_BACKING);
        drawPagination(ui, x, y + 2, width, page, pages, this::changePage);
        int gridX = x + (width - columns * SLOT) / 2;
        int offset = page * capacity;
        for (int i = 0; i < capacity && offset + i < results.size(); i++) {
            EntryKey key = results.get(offset + i).getKey();
            int slotX = gridX + i % columns * SLOT;
            int slotY = y + 18 + i / columns * SLOT;
            ui.gridSlot(slotX, slotY, key);
            if (state.containsFavorite(key)) ui.fill(new Rect(slotX, slotY, 2, 2), 0xFFFFD34E);
        }
        if (results.isEmpty()) {
            ui.center(indexedRebuild == runtime.getItemRebuild() ? "No matches" : "Indexing…",
                    new Rect(x, y + 18, width, Math.min(rows * SLOT, 28)), WHITE);
        }
        Rect bounds = new Rect(x + 4, y + 20 + rows * SLOT, width - 8, 15);
        if (searchBox == null || !bounds.equals(searchBounds)) {
            boolean focused = searchBox != null && searchBox.isFocused();
            searchBox = new EditBox(ui.minecraft.font, bounds.x(), bounds.y(), bounds.width(), bounds.height(),
                    Component.literal("Search item index"));
            searchBox.setMaxLength(256);
            searchBox.setHint(Component.literal("Search…"));
            searchBox.setValue(state.getSearchQuery());
            searchBox.setFocused(focused);
            searchBox.setResponder(query -> {
                state.setSearchQuery(query);
                page = 0;
            });
            searchBounds = bounds;
        }
        searchBox.render(ui.graphics, ui.mouseX, ui.mouseY, 0);
    }

    private void drawFavorites(OverlayGraphics ui, Rect area) {
        int x = area.x();
        int y = area.y();
        int width = area.width();
        int columns = Math.max(1, (width - PADDING * 2) / SLOT);
        int capacity = columns * 3;
        List<EntryKey> favorites = state.getFavorites();
        favoritePages = pageCount(favorites.size(), capacity);
        favoritePage = Math.min(favoritePage, favoritePages - 1);
        favoriteBounds = new Rect(x, y, width, 91);
        ui.fill(favoriteBounds, GRID_BACKING);
        if (favoritePages > 1) drawPagination(ui, x, y + 2, width, favoritePage, favoritePages, this::changeFavoritePage);
        else ui.center("Favorites", new Rect(x, y + 2, width, 13), WHITE);
        int start = favoritePage * capacity;
        int gridX = x + (width - columns * SLOT) / 2;
        for (int i = 0; i < capacity && start + i < favorites.size(); i++) {
            ui.gridSlot(gridX + i % columns * SLOT, y + 18 + i / columns * SLOT, favorites.get(start + i));
        }
        if (favorites.isEmpty()) {
            ui.center("Hover + A", new Rect(x, y + 25, width, 21), WHITE);
        }
        if (area.height() > 143) drawPinnedTree(ui, x, y + 96, width, area.height() - 96);
    }

    private static void drawPagination(OverlayGraphics ui, int x, int y, int width, int page, int pages,
                                       IntConsumer change) {
        ui.button(new Rect(x + 2, y, 11, 13), "<", false, page > 0, () -> change.accept(-1));
        ui.center((page + 1) + " / " + pages, new Rect(x + 13, y, width - 26, 13), WHITE);
        ui.button(new Rect(x + width - 13, y, 11, 13), ">", false, page + 1 < pages, () -> change.accept(1));
    }

    private void drawPinnedTree(OverlayGraphics ui, int x, int y, int width, int height) {
        int panelHeight = Math.min(height, 128);
        pinnedTreeBounds = new Rect(x, y, width, panelHeight);
        ui.panel(pinnedTreeBounds);
        ui.center("Crafting tree", new Rect(x, y + 2, width, 14), TEXT);
        EntryKey target = state.getPinnedTarget();
        if (target == null) {
            ui.center("Nothing pinned", new Rect(x, y + 19, width, 16), MUTED);
            return;
        }
        CraftingTreePlanner planner = runtime.getPlanner();
        long batch = state.getBatchSize();
        long revision = state.getDefaultRecipeRevision();
        if (!Objects.equals(pinnedTarget, target) || pinnedBatch != batch || pinnedPlanner != planner
                || pinnedRecipeRevision != revision) {
            pinnedTarget = target;
            pinnedBatch = batch;
            pinnedRecipeRevision = revision;
            pinnedPlanner = planner;
            try {
                pinnedPlan = planner.plan(target, batch);
            } catch (ArithmeticException ignored) {
                pinnedPlan = null;
            }
        }
        ui.slot(x + 4, y + 17, target);
        ui.button(new Rect(x + 24, y + 17, width - 28, 18), "Batch: " + target.withAmount(batch).formatAmount(), true,
                () -> show(state.pushHistory(target, false), true));
        ui.text(pinnedPlan != null && pinnedPlan.hasCycles() ? "Raw · cycles detected" : "Raw ingredients",
                x + 4, y + 40, width - 8, TEXT);
        if (pinnedPlan == null || pinnedPlan.getRawIngredients().isEmpty()) {
            ui.text(pinnedPlan == null ? "Batch too large" : "None", x + 4, y + 52, width - 8, MUTED);
            return;
        }
        int maxRows = Math.max(0, (panelHeight - 52) / 11);
        int row = 0;
        Map<EntryKey, Long> raw = pinnedPlan.getRawIngredients();
        for (Map.Entry<EntryKey, Long> ingredient : raw.entrySet()) {
            if (row >= maxRows) break;
            String text = row + 1 == maxRows && raw.size() > maxRows ? "+" + (raw.size() - row) + " more"
                    : ui.entryLabel(ingredient.getKey(), ingredient.getValue());
            ui.text(text, x + 4, y + 51 + row * 11, width - 8, MUTED);
            row++;
        }
    }

    @Override
    public boolean mouseClicked(AbstractContainerScreen<?> screen, double x, double y, int button) {
        if (screen != activeScreen) return false;
        if (modal == null && searchBox != null) {
            boolean inSearch = searchBounds.contains(x, y);
            searchBox.setFocused(inSearch && button == GLFW.GLFW_MOUSE_BUTTON_LEFT);
            if (inSearch) {
                searchBox.mouseClicked(x, y, button);
                return true;
            }
        }
        Hit hit = hitAt(x, y);
        if (hit != null) {
            if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT) {
                if (hit.action() != null) hit.action().run();
                else if (modal == null && (!ViewerBridgeRegistry.active().isEmpty()
                        || !runtime.getPluginData().getGhostSlots().isEmpty())
                        && (inPanel(indexBounds, x, y) || inPanel(favoriteBounds, x, y))) {
                    cancelDrag();
                    pendingDrag = new PendingDrag(hit.key(), x, y);
                } else open(hit.key(), false);
            } else if (button == GLFW.GLFW_MOUSE_BUTTON_RIGHT && hit.key() != null) {
                open(hit.key(), true);
            }
            return true;
        }
        if (modal != null) {
            modal.delegateMousePressed(x, y, button, modifiers());
            return true;
        }
        return overPanels(x, y) || button == GLFW.GLFW_MOUSE_BUTTON_LEFT && openClickArea(screen, x, y);
    }

    private boolean overPanels(double x, double y) {
        return inPanel(indexBounds, x, y) || inPanel(favoriteBounds, x, y) || inPanel(pinnedTreeBounds, x, y);
    }

    @Override
    public boolean mouseDragged(AbstractContainerScreen<?> screen, double x, double y, int button, double dx, double dy) {
        if (screen != activeScreen) return false;
        if (button == GLFW.GLFW_MOUSE_BUTTON_LEFT && pendingDrag != null) {
            updateDrag(screen, x, y);
            return true;
        }
        return modal != null && modal.delegateMouseDragged(x, y, button, dx, dy);
    }

    @Override
    public void mouseReleased(AbstractContainerScreen<?> screen, double x, double y, int button) {
        if (screen == activeScreen && modal != null) modal.delegateMouseReleased(x, y, button, modifiers());
        if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT || pendingDrag == null) return;
        if (screen != activeScreen) {
            cancelDrag();
            return;
        }
        updateDrag(screen, x, y);
        PendingDrag pending = pendingDrag;
        pendingDrag = null;
        boolean handled = false;
        for (var drag : ghostDrags) {
            if (handled) drag.cancel();
            else handled = drag.finish(x, y);
        }
        ghostDrags.clear();
        if (!handled && !pending.moved()) open(pending.key(), false);
    }

    @Override
    public void cancelDrag() {
        ghostDrags.forEach(ViewerBridge.GhostDrag::cancel);
        ghostDrags.clear();
        pendingDrag = null;
        if (modal != null) modal.cancelDrag();
    }

    private void updateDrag(AbstractContainerScreen<?> screen, double x, double y) {
        if (pendingDrag == null || pendingDrag.moved()) return;
        if (Math.hypot(x - pendingDrag.x(), y - pendingDrag.y()) < 4) return;
        pendingDrag = new PendingDrag(pendingDrag.key(), pendingDrag.x(), pendingDrag.y(), true);
        for (var bridge : ViewerBridgeRegistry.active().values()) {
            var drag = bridge.startDrag(screen, pendingDrag.key());
            if (drag != null) ghostDrags.add(drag);
        }
        var nativeDrag = PluginGuiBridge.startDrag(runtime.getPluginData(), screen, pendingDrag.key());
        if (nativeDrag != null) ghostDrags.add(nativeDrag);
    }

    private void drawDrag(OverlayGraphics ui) {
        for (var drag : ghostDrags) {
            drag.renderTargets(ui.graphics, ui.mouseX, ui.mouseY);
            for (Rect2i area : drag.areas()) {
                Rect box = new Rect(area.getX(), area.getY(), area.getWidth(), area.getHeight());
                ui.fill(box, box.contains(ui.mouseX, ui.mouseY) ? 0x887DFF94 : 0x447DFF94);
                ui.graphics.renderOutline(box.x(), box.y(), box.width(), box.height(), 0xFF7DFF94);
            }
        }
        ui.graphics.pose().pushPose();
        try {
            ui.graphics.pose().translate(0, 0, 300);
            ui.item(ui.mouseX - 8, ui.mouseY - 8, pendingDrag.key());
        } finally {
            ui.graphics.pose().popPose();
        }
    }

    private record PendingDrag(EntryKey key, double x, double y, boolean moved) {
        private PendingDrag(EntryKey key, double x, double y) {
            this(key, x, y, false);
        }
    }

    private static int modifiers() {
        return (Screen.hasShiftDown() ? GLFW.GLFW_MOD_SHIFT : 0)
                | (Screen.hasControlDown() ? GLFW.GLFW_MOD_CONTROL : 0)
                | (Screen.hasAltDown() ? GLFW.GLFW_MOD_ALT : 0);
    }

    @Override
    public boolean mouseScrolled(AbstractContainerScreen<?> screen, double x, double y, double delta) {
        if (screen != activeScreen) return false;
        if (modal != null) return modal.delegateScroll(x, y, delta) || modal.scroll(delta);
        if (inPanel(indexBounds, x, y)) {
            if (delta != 0) changePage(delta > 0 ? -1 : 1);
            return true;
        }
        if (inPanel(favoriteBounds, x, y)) {
            if (delta != 0) changeFavoritePage(delta > 0 ? -1 : 1);
            return true;
        }
        return false;
    }

    @Override
    public boolean keyPressed(AbstractContainerScreen<?> screen, int key, int scanCode, int modifiers) {
        if (screen != activeScreen) return false;
        if (searchBox != null && searchBox.isFocused()) {
            if (key == GLFW.GLFW_KEY_ESCAPE || key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
                searchBox.setFocused(false);
                return true;
            }
            return searchBox.keyPressed(key, scanCode, modifiers)
                    || (key >= GLFW.GLFW_KEY_SPACE && key <= GLFW.GLFW_KEY_Z);
        }
        if (key == GLFW.GLFW_KEY_ESCAPE && modal != null) {
            closeModal();
            return true;
        }
        if (key == GLFW.GLFW_KEY_ESCAPE && pendingDrag != null) {
            cancelDrag();
            return true;
        }
        if (modal != null && modal.delegateInput(mouseX(screen), mouseY(screen),
                InputConstants.getKey(key, scanCode), modifiers)) return true;
        if (key == GLFW.GLFW_KEY_BACKSPACE) {
            if (modal == null && state.getCurrentVisit() == null) return false;
            goBack();
            return true;
        }
        if (key == GLFW.GLFW_KEY_R || key == GLFW.GLFW_KEY_U || key == GLFW.GLFW_KEY_A) {
            EntryKey hovered = hoveredItem(screen);
            if (hovered != null) {
                if (key == GLFW.GLFW_KEY_A) state.toggleFavorite(hovered);
                else open(hovered, key == GLFW.GLFW_KEY_U);
                return true;
            }
        }
        return modal != null;
    }

    @Override
    public boolean charTyped(AbstractContainerScreen<?> screen, int codePoint, int modifiers) {
        if (screen != activeScreen) return false;
        if (searchBox != null && searchBox.isFocused()) {
            if (Character.isBmpCodePoint(codePoint)) searchBox.charTyped((char) codePoint, modifiers);
            else if (Character.isValidCodePoint(codePoint)) searchBox.insertText(new String(Character.toChars(codePoint)));
            return true;
        }
        return modal != null;
    }

    private EntryKey hoveredItem(AbstractContainerScreen<?> screen) {
        Minecraft minecraft = Minecraft.getInstance();
        double x = mouseX(screen);
        double y = mouseY(screen);
        Hit hit = hitAt(x, y);
        if (hit != null && hit.key() != null) return hit.key();
        if (modal != null) return modal.hovered(x, y);
        Slot slot = ContainerLayout.hoveredSlot(screen);
        return slot == null || !slot.hasItem() ? null : new PlatformStackHandle(slot.getItem()).toConcreteEntryKey(minecraft);
    }

    private static double mouseX(AbstractContainerScreen<?> screen) {
        Minecraft minecraft = Minecraft.getInstance();
        return minecraft.mouseHandler.xpos() * screen.width / minecraft.getWindow().getScreenWidth();
    }

    private static double mouseY(AbstractContainerScreen<?> screen) {
        Minecraft minecraft = Minecraft.getInstance();
        return minecraft.mouseHandler.ypos() * screen.height / minecraft.getWindow().getScreenHeight();
    }

    private Hit hitAt(double x, double y) {
        for (int i = hits.size() - 1; i >= 0; i--) {
            Hit hit = hits.get(i);
            if (hit.box().contains(x, y)) return hit;
        }
        return null;
    }

    private void open(EntryKey target, boolean uses) {
        show(state.pushHistory(target, uses), false);
    }

    private void show(RecipeVisit visit, boolean tree) {
        if (visit == null) return;
        cancelDrag();
        hits = List.of();
        if (searchBox != null) searchBox.setFocused(false);
        modal = new RecipeOverlayView(runtime, visit, tree, this::closeModal, this::goBack, this::goForward);
    }

    private void closeModal() {
        modal = null;
        hits = List.of();
    }

    private void goBack() {
        if (modal != null && modal.target() == null) {
            closeModal();
            return;
        }
        RecipeVisit visit = state.back();
        if (visit != null) show(visit, false);
        else if (modal != null) closeModal();
    }

    private void goForward() {
        show(state.forward(), false);
    }

    private void changePage(int change) {
        page = Math.max(0, Math.min(pages - 1, page + change));
    }

    private void changeFavoritePage(int change) {
        favoritePage = Math.max(0, Math.min(favoritePages - 1, favoritePage + change));
    }

    private static int pageCount(int total, int capacity) {
        return Math.max(1, (total + capacity - 1) / capacity);
    }

    private static boolean inPanel(Rect panel, double x, double y) {
        return panel != null && panel.contains(x, y);
    }
}
