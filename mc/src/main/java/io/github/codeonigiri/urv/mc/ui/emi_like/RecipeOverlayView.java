package io.github.codeonigiri.urv.mc.ui.emi_like;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.codeonigiri.urv.dedup.CategoryNormalizer;
import io.github.codeonigiri.urv.index.RecipeIndex;
import io.github.codeonigiri.urv.ir.DeclarativeWidgetTree;
import io.github.codeonigiri.urv.ir.DeclarativeWidgetTree.ArrowWidget;
import io.github.codeonigiri.urv.ir.DeclarativeWidgetTree.LabelWidget;
import io.github.codeonigiri.urv.ir.DeclarativeWidgetTree.SlotWidget;
import io.github.codeonigiri.urv.ir.DeclarativeWidgetTree.Widget;
import io.github.codeonigiri.urv.ir.EntryKey;
import io.github.codeonigiri.urv.ir.RecipeRecord;
import io.github.codeonigiri.urv.mc.platform.OutputChance;
import io.github.codeonigiri.urv.mc.platform.PlatformNetwork;
import io.github.codeonigiri.urv.mc.platform.RecipeTransferExecutor;
import io.github.codeonigiri.urv.mc.platform.UrvClientRuntime;
import io.github.codeonigiri.urv.mc.ui.common.DelegateCanvas;
import io.github.codeonigiri.urv.mc.ui.common.OverlayGraphics;
import io.github.codeonigiri.urv.mc.ui.common.OverlayGraphics.Rect;
import io.github.codeonigiri.urv.spi.RecipeClickArea;
import io.github.codeonigiri.urv.state.ViewerState;
import io.github.codeonigiri.urv.state.ViewerState.RecipeVisit;
import io.github.codeonigiri.urv.tree.CraftingTreeNode;
import io.github.codeonigiri.urv.tree.CraftingTreePlan;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import static io.github.codeonigiri.urv.mc.ui.common.OverlayGraphics.BACKDROP;
import static io.github.codeonigiri.urv.mc.ui.common.OverlayGraphics.MUTED;
import static io.github.codeonigiri.urv.mc.ui.common.OverlayGraphics.RECESS;
import static io.github.codeonigiri.urv.mc.ui.common.OverlayGraphics.SLOT;
import static io.github.codeonigiri.urv.mc.ui.common.OverlayGraphics.TEXT;

final class RecipeOverlayView {
    private static final Map<String, String> CATEGORIES = Map.of(
            "crafting", "Crafting", "smelting", "Smelting", "blasting", "Blasting", "smoking", "Smoking",
            "campfire", "Campfire", "stonecutting", "Stonecutting", "smithing", "Smithing",
            "brewing", "Brewing", "tag", "Tag");
    private static final Map<String, String> CATEGORY_ICONS = Map.of(
            "crafting", "crafting_table", "smelting", "furnace", "blasting", "blast_furnace", "smoking", "smoker",
            "campfire", "campfire", "stonecutting", "stonecutter", "smithing", "smithing_table",
            "brewing", "brewing_stand", "tag", "name_tag");
    private static final EntryKey TREE_ICON = EntryKey.item("minecraft:oak_sapling", 1);
    private static final int TAB_SIZE = 24;
    private static final int TAB_STEP = TAB_SIZE + 2;
    private static final int HEADER_HEIGHT = 38;
    private static final int PANEL_PADDING = 6;
    private static final int BUTTON_SIZE = 14;
    private static final int ACTION_HEIGHT = BUTTON_SIZE + 2;
    private static final int ROW_GAP = 5;

    private final UrvClientRuntime runtime;
    private final ViewerState state;
    private final RecipeVisit visit;
    private final List<String> requestedCategories;
    private final Runnable close;
    private final Runnable back;
    private final Runnable forward;
    private final Map<String, List<RecipeRecord>> categories = new LinkedHashMap<>();
    private final Map<String, List<EntryKey>> catalysts = new LinkedHashMap<>();
    private List<String> categoryIds = List.of();
    private RecipeIndex index;
    private String category;
    private int page;
    private int catalystPage;
    private boolean tree;
    private long batch;
    private int treeScroll;
    private int visibleTreeRows;
    private CraftingTreePlan plan;
    private List<TreeRow> treeRows = List.of();
    private List<RecipeRow> recipeRows = List.of();
    private List<RecipePage> pages = List.of();
    private String measuredCategory;
    private int measuredHeight;
    private int recipeWidth;
    private int recipeHeight;
    private List<VisibleCanvas> canvases = List.of();
    private final Map<Integer, DelegateCanvas> pressedCanvases = new HashMap<>();

    RecipeOverlayView(UrvClientRuntime runtime, RecipeVisit visit, boolean tree,
                      Runnable close, Runnable back, Runnable forward) {
        this(runtime, visit, List.of(), tree, close, back, forward);
    }

    RecipeOverlayView(UrvClientRuntime runtime, List<String> categoryIds, Runnable close) {
        this(runtime, null, List.copyOf(categoryIds), false, close, close, close);
    }

    private RecipeOverlayView(UrvClientRuntime runtime, RecipeVisit visit, List<String> requestedCategories,
                              boolean tree, Runnable close, Runnable back, Runnable forward) {
        this.runtime = runtime;
        this.state = runtime.getState();
        this.visit = visit;
        this.requestedCategories = requestedCategories;
        this.tree = tree;
        this.close = close;
        this.back = back;
        this.forward = forward;
        this.batch = visit != null && visit.getTarget().equals(state.getPinnedTarget()) ? state.getBatchSize() : 1;
    }

    EntryKey target() {
        return visit == null ? null : visit.getTarget();
    }

    void render(OverlayGraphics ui, AbstractContainerScreen<?> screen, int topInset) {
        syncRecipes();
        int width = screen.width;
        int height = screen.height;
        ui.fill(new Rect(0, 0, width, height), BACKDROP);
        int availableHeight = availablePanelHeight(height, topInset);
        int bodyHeight = availableHeight - HEADER_HEIGHT - PANEL_PADDING;
        if (width < 48 + 2 * TAB_STEP || bodyHeight < ACTION_HEIGHT + 1) {
            canvases = List.of();
            return;
        }
        List<EntryKey> activeCatalysts = tree || category == null ? List.of() : catalysts.get(category);
        if (!tree) measureRecipes(bodyHeight);
        int panelWidth = Math.min(width - 48, tree ? 220 : Math.max(176, recipeWidth + 24));
        int panelHeight = tree ? Math.min(availableHeight, 204)
                : Math.min(availableHeight, Math.max(HEADER_HEIGHT + PANEL_PADDING + Math.max(42, recipeHeight),
                HEADER_HEIGHT + PANEL_PADDING + SLOT * activeCatalysts.size() + 8));
        Rect box = new Rect((width - panelWidth) / 2, panelTop(height, panelHeight, topInset),
                panelWidth, panelHeight);
        ui.panel(box);
        renderTabs(ui, box);
        int right = box.x() + box.width() + 2;
        action(ui, right, box.y() + 6, "×", false, true, "Close (Esc)", close);
        if (visit != null) {
            action(ui, right, box.y() + 22, "<", false, true, "Back (Backspace)", back);
            action(ui, right, box.y() + 38, ">", false, true, "Forward", forward);
        }

        int x = box.x() + PANEL_PADDING;
        int y = box.y() + PANEL_PADDING;
        int contentWidth = box.width() - 2 * PANEL_PADDING;
        int bottom = box.y() + box.height() - PANEL_PADDING;
        boolean categoryNavigation = categoryIds.size() > 1 || tree && !categoryIds.isEmpty();
        navigationRow(ui, x, y, contentWidth, tree ? "Crafting Tree" : category == null
                        ? visit != null && visit.isUses() ? "Uses" : "Recipes" : categoryTitle(category),
                categoryNavigation, () -> moveCategory(-1), () -> moveCategory(1));
        if (tree) {
            canvases = List.of();
            renderTree(ui, x, y + 18, contentWidth, bottom);
            return;
        }
        if (pages.isEmpty()) {
            canvases = List.of();
            ui.center(visit != null && visit.isUses() ? "No known uses" : "No known recipes",
                    new Rect(x, y + 18, contentWidth, bottom - y - 18), MUTED);
            return;
        }
        navigationRow(ui, x, y + 16, contentWidth, (page + 1) + " / " + pages.size(),
                pages.size() > 1, () -> movePage(-1), () -> movePage(1));
        if (!activeCatalysts.isEmpty()) renderCatalysts(ui, box, activeCatalysts);
        renderPage(ui, screen, x, box.y() + HEADER_HEIGHT, contentWidth, !activeCatalysts.isEmpty());
    }

    static int availablePanelHeight(int screenHeight, int topInset) {
        return screenHeight - minimumPanelTop(topInset) - PANEL_PADDING;
    }

    static int panelTop(int screenHeight, int panelHeight, int topInset) {
        return Math.max(minimumPanelTop(topInset), (screenHeight - panelHeight + TAB_SIZE) / 2);
    }

    private static int minimumPanelTop(int topInset) {
        return topInset + TAB_SIZE + PANEL_PADDING;
    }

    private void renderTabs(OverlayGraphics ui, Rect box) {
        int visible = Math.min(categoryIds.size(), Math.max(0, (box.width() - 8 - TAB_SIZE) / TAB_STEP));
        int first = visible == 0 ? 0
                : Math.min(Math.max(0, categoryIds.indexOf(category)) / visible * visible, categoryIds.size() - visible);
        int x = box.x() + 4;
        int y = box.y() - TAB_SIZE;
        for (int i = first; i < first + visible; i++) {
            String id = categoryIds.get(i);
            ui.recipeTab(new Rect(x, y, TAB_SIZE, TAB_SIZE), categoryIcon(id), categoryTitle(id),
                    !tree && id.equals(category), () -> selectCategory(id));
            x += TAB_STEP;
        }
        if (visit != null) ui.recipeTab(new Rect(x, y, TAB_SIZE, TAB_SIZE), TREE_ICON, "Crafting Tree", tree, () -> {
            tree = true;
            rebuildTree();
        });
    }

    private EntryKey categoryIcon(String id) {
        for (EntryKey key : catalysts.get(id)) {
            if (key.getType() == EntryKey.Type.ITEM) return key;
        }
        return vanillaCategoryIcon(id);
    }

    static EntryKey vanillaCategoryIcon(String id) {
        int separator = Math.max(id.lastIndexOf('/'), id.lastIndexOf(':'));
        String vanilla = CATEGORY_ICONS.get(id.substring(separator + 1));
        return vanilla == null ? null : EntryKey.item("minecraft:" + vanilla, 1);
    }

    private void renderCatalysts(OverlayGraphics ui, Rect box, List<EntryKey> entries) {
        int y = box.y() + HEADER_HEIGHT;
        int height = box.height() - HEADER_HEIGHT - PANEL_PADDING;
        boolean paged = entries.size() > (height - 8) / SLOT;
        int count = Math.max(1, (height - (paged ? 22 : 8)) / SLOT);
        int total = (entries.size() - 1) / count + 1;
        catalystPage = Math.min(catalystPage, total - 1);
        int start = catalystPage * count;
        int end = Math.min(start + count, entries.size());
        int x = box.x() - 22;
        ui.recipeSidebar(new Rect(x, y, 28, (end - start) * SLOT + (paged ? 22 : 8)));
        for (int i = start; i < end; i++) ui.slot(x + 3, y + 4 + (i - start) * SLOT, entries.get(i));
        if (paged) {
            int footer = y + 5 + (end - start) * SLOT;
            ui.button(new Rect(x + 2, footer, 10, 13), "<", false,
                    () -> catalystPage = wrappedPage(catalystPage, -1, total));
            ui.button(new Rect(x + 13, footer, 10, 13), ">", false,
                    () -> catalystPage = wrappedPage(catalystPage, 1, total));
        }
    }

    private static void navigationRow(OverlayGraphics ui, int x, int y, int width, String title, boolean enabled,
                                      Runnable previous, Runnable next) {
        ui.button(new Rect(x, y, BUTTON_SIZE, BUTTON_SIZE), "<", false, enabled, previous);
        ui.center(title, new Rect(x + 16, y, width - 32, BUTTON_SIZE), TEXT);
        ui.button(new Rect(x + width - BUTTON_SIZE, y, BUTTON_SIZE, BUTTON_SIZE), ">", false, enabled, next);
    }

    private void selectCategory(String id) {
        if (!tree && id.equals(category)) return;
        category = id;
        page = 0;
        catalystPage = 0;
        tree = false;
    }

    private void moveCategory(int change) {
        if (!categoryIds.isEmpty()) {
            int index = categoryIds.indexOf(category);
            selectCategory(categoryIds.get(tree ? Math.max(0, index) : Math.floorMod(index + change, categoryIds.size())));
        }
    }

    private String categoryTitle(String id) {
        var definition = runtime.getCategory(id);
        if (definition != null) return definition.getTitle();
        String title = CATEGORIES.get(id);
        if (title != null) return title;
        return categories.get(id).get(0).getLayout() instanceof DelegateCanvas.Layout delegate
                ? delegate.title() : id;
    }

    private void syncRecipes() {
        RecipeIndex current = runtime.getRecipeIndex();
        if (index == current) return;
        index = current;
        categories.clear();
        catalysts.clear();
        Set<RecipeRecord> related = new LinkedHashSet<>();
        if (visit == null) {
            categories.putAll(findCategories(index, requestedCategories));
        } else if (visit.isUses()) {
            related.addAll(index.getUsesForInput(target()));
            related.addAll(index.getRecipesForCatalyst(target()));
        } else {
            related.addAll(index.getRecipesForOutput(target()));
        }
        for (RecipeRecord record : related) {
            String categoryId = CategoryNormalizer.normalize(record.getCategoryId());
            categories.computeIfAbsent(categoryId, ignored -> new ArrayList<>()).add(record);
        }
        categories.forEach((id, records) -> {
            Set<EntryKey> entries = new LinkedHashSet<>();
            for (RecipeRecord record : records) {
                for (EntryKey key : record.getCatalysts()) entries.add(key.identityKey());
            }
            catalysts.put(id, List.copyOf(entries));
        });
        categoryIds = List.copyOf(categories.keySet());
        if (category == null || !categoryIds.contains(category)) category = categoryIds.isEmpty() ? null : categoryIds.get(0);
        measuredHeight = -1;
        page = 0;
        catalystPage = 0;
        if (tree) rebuildTree();
    }

    static Map<String, List<RecipeRecord>> findCategories(RecipeIndex index, List<String> requested) {
        Map<String, List<RecipeRecord>> found = new LinkedHashMap<>();
        Set<String> indexed = index.getCategoryIds();
        for (String id : requested) {
            String normalized = CategoryNormalizer.normalize(id);
            if (found.containsKey(normalized)) continue;
            List<RecipeRecord> records = new ArrayList<>();
            for (String category : indexed) {
                if (normalized.equals(CategoryNormalizer.normalize(category))) records.addAll(index.getRecipesByCategory(category));
            }
            if (!records.isEmpty()) found.put(normalized, List.copyOf(new LinkedHashSet<>(records)));
        }
        return found;
    }

    static RecipeClickArea findClickArea(RecipeIndex index, List<RecipeClickArea> areas, double x, double y) {
        for (RecipeClickArea area : areas) {
            if (area.contains(x, y) && !findCategories(index, area.getCategoryIds()).isEmpty()) return area;
        }
        return null;
    }

    private void measureRecipes(int height) {
        if (Objects.equals(category, measuredCategory) && height == measuredHeight) return;
        measuredCategory = category;
        measuredHeight = height;
        recipeRows = category == null ? List.of() : categories.get(category).stream().map(RecipeRow::new).toList();
        recipeWidth = recipeRows.stream().mapToInt(RecipeRow::width).max().orElse(0);
        var heights = recipeRows.stream().map(row -> Math.max(SLOT, row.height()) + ACTION_HEIGHT).toList();
        pages = paginate(heights, height);
        recipeHeight = pages.stream().mapToInt(RecipePage::height).max().orElse(0);
        page = Math.min(page, Math.max(0, pages.size() - 1));
    }

    static List<RecipePage> paginate(List<Integer> heights, int availableHeight) {
        if (availableHeight <= 0) return List.of();
        List<RecipePage> pages = new ArrayList<>();
        int start = 0;
        int height = 0;
        for (int i = 0; i < heights.size(); i++) {
            int rowHeight = Math.min(availableHeight, heights.get(i));
            if (i > start && height + ROW_GAP + rowHeight > availableHeight) {
                pages.add(new RecipePage(start, i, height));
                start = i;
                height = 0;
            }
            height += rowHeight + (i == start ? 0 : ROW_GAP);
        }
        if (start < heights.size()) pages.add(new RecipePage(start, heights.size(), height));
        return pages;
    }

    private void renderPage(OverlayGraphics ui, AbstractContainerScreen<?> screen, int x, int y, int width,
                            boolean separateCatalysts) {
        RecipePage current = pages.get(page);
        List<VisibleCanvas> visible = new ArrayList<>();
        for (int i = current.start(); i < current.end(); i++) {
            if (i > current.start()) {
                ui.recessed(new Rect(x, y + 1, width, 2));
                y += ROW_GAP;
            }
            RecipeRow row = recipeRows.get(i);
            int contentHeight = Math.min(measuredHeight - ACTION_HEIGHT, Math.max(SLOT, row.height()));
            var bounds = new Rect(x, y, width, contentHeight);
            if (row.declarative() != null) {
                renderDeclarative(ui, bounds, row.declarative(), row.record().getOutputs(), separateCatalysts);
            } else if (row.delegate() != null) {
                var canvas = visibleCanvas(row.delegate(), bounds);
                visible.add(canvas);
                canvas.canvas().render(ui.graphics, ui.mouseX, ui.mouseY);
            }
            renderActions(ui, screen, row.record(), row.delegate(), x + width, y + contentHeight + 1);
            y += contentHeight + ACTION_HEIGHT;
        }
        canvases = visible;
    }

    private VisibleCanvas visibleCanvas(DelegateCanvas.Layout layout, Rect bounds) {
        for (VisibleCanvas previous : canvases) {
            if (previous.layout() == layout && previous.bounds().equals(bounds)) return previous;
        }
        return new VisibleCanvas(layout, bounds,
                new DelegateCanvas(layout, new Rect2i(bounds.x(), bounds.y(), bounds.width(), bounds.height())));
    }

    private void renderActions(OverlayGraphics ui, AbstractContainerScreen<?> screen, RecipeRecord record,
                               DelegateCanvas.Layout delegate, int right, int y) {
        int transferX = right - BUTTON_SIZE;
        boolean max = Screen.hasShiftDown();
        var status = RecipeTransferExecutor.preview(screen.getMenu(), ui.minecraft.player, record, max);
        if (status != RecipeTransferExecutor.Status.UNSUPPORTED) {
            boolean connected = PlatformNetwork.canSendTransfer();
            boolean ready = connected && status == RecipeTransferExecutor.Status.READY;
            String tooltip = !connected ? "Recipe transfers are unavailable on this server"
                    : ready ? "Fill recipe slots (Shift: maximum)" : "Missing ingredients or no room to clear the inputs";
            action(ui, transferX, y, "+", false, ready, tooltip, () -> {
                boolean shift = Screen.hasShiftDown();
                if (RecipeTransferExecutor.preview(screen.getMenu(), ui.minecraft.player, record, shift)
                        == RecipeTransferExecutor.Status.READY
                        && PlatformNetwork.sendTransfer(record.getCategoryId(), record.getRecipeId(), shift)) close.run();
            });
        } else if (delegate != null) {
            var transfer = delegate.transfer(screen, max);
            if (transfer != null) {
                Rect transferBox = new Rect(transferX, y, BUTTON_SIZE, BUTTON_SIZE);
                ui.button(transferBox, "+", false, transfer.allowed(), () -> {
                    var current = delegate.transfer(screen, Screen.hasShiftDown());
                    if (current != null && current.allowed() && current.apply().getAsBoolean()) {
                        close.run();
                    }
                });
                if (transferBox.contains(ui.mouseX, ui.mouseY)) ui.tooltip(transfer.tooltip());
            }
        }
        String id = record.getRecipeId();
        if (id != null) {
            boolean pinned = state.isComparisonRecipePinned(id);
            action(ui, transferX - BUTTON_SIZE - 2, y, "P", pinned, true,
                    pinned ? "Remove from Workspace comparison" : "Pin to Workspace comparison",
                    () -> state.toggleComparisonRecipe(id));
            if (visit != null && !visit.isUses()) {
                boolean isDefault = id.equals(state.getDefaultRecipe(target()));
                action(ui, transferX - 2 * (BUTTON_SIZE + 2), y, "D", isDefault, true,
                        isDefault ? "Clear default recipe" : "Set as default recipe",
                        () -> state.setDefaultRecipe(target(), isDefault ? null : id));
            }
        }
    }

    private static void action(OverlayGraphics ui, int x, int y, String label, boolean active, boolean enabled,
                               String tooltip, Runnable onClick) {
        var button = new Rect(x, y, BUTTON_SIZE, BUTTON_SIZE);
        ui.button(button, label, active, enabled, onClick);
        if (button.contains(ui.mouseX, ui.mouseY)) ui.tooltip(List.of(Component.literal(tooltip)));
    }

    private void renderDeclarative(OverlayGraphics ui, Rect bounds, DeclarativeWidgetTree layout,
                                   List<EntryKey> outputs, boolean separateCatalysts) {
        int left = bounds.x() + Math.max(0, (bounds.width() - layout.getWidth()) / 2);
        int top = bounds.y() + Math.max(0, (bounds.height() - layout.getHeight()) / 2);
        long ticks = System.currentTimeMillis() / 50;
        for (Widget widget : layout.getWidgets()) {
            int wx = left + widget.getX();
            int wy = top + widget.getY();
            if (!bounds.contains(wx, wy)) continue;
            if (widget instanceof SlotWidget slot) {
                if ((separateCatalysts && slot.getRole() == SlotWidget.Role.CATALYST)
                        || !bounds.contains(wx + SLOT - 1, wy + SLOT - 1)) continue;
                List<EntryKey> alternatives = slot.getAlternatives();
                EntryKey key = alternatives.isEmpty() ? null : alternatives.get((int) (ticks / 30 % alternatives.size()));
                String chance = slot.getRole() == SlotWidget.Role.OUTPUT ? OutputChance.label(key, outputs) : null;
                ui.slot(wx, wy, key, chance);
            } else if (widget instanceof ArrowWidget arrow) {
                if (bounds.contains(wx + 21, wy + 14)) drawArrow(ui, wx, wy, arrow.getDurationTicks(), ticks);
            } else if (widget instanceof LabelWidget label && bounds.contains(wx, wy + ui.minecraft.font.lineHeight - 1)) {
                ui.text(label.getText(), wx, wy,
                        Math.min(left + layout.getWidth(), bounds.x() + bounds.width()) - wx, TEXT);
            }
        }
    }

    EntryKey hovered(double x, double y) {
        DelegateCanvas canvas = canvasAt(x, y);
        return canvas == null ? null : canvas.hovered(x, y);
    }

    boolean delegateInput(double x, double y, InputConstants.Key key, int modifiers) {
        DelegateCanvas canvas = canvasAt(x, y);
        return canvas != null && canvas.input(x, y, key, modifiers);
    }

    void delegateMousePressed(double x, double y, int button, int modifiers) {
        DelegateCanvas canvas = canvasAt(x, y);
        if (canvas != null && canvas.mousePressed(x, y, button, modifiers)) pressedCanvases.put(button, canvas);
    }

    boolean delegateMouseDragged(double x, double y, int button, double dx, double dy) {
        DelegateCanvas pressed = pressedCanvases.get(button);
        return pressed != null && pressed.mouseDragged(x, y, button, dx, dy);
    }

    void delegateMouseReleased(double x, double y, int button, int modifiers) {
        DelegateCanvas pressed = pressedCanvases.remove(button);
        if (pressed != null) pressed.mouseReleased(x, y, button, modifiers);
    }

    void cancelDrag() {
        pressedCanvases.clear();
    }

    boolean delegateScroll(double x, double y, double delta) {
        DelegateCanvas canvas = canvasAt(x, y);
        return canvas != null && canvas.scroll(x, y, delta);
    }

    private DelegateCanvas canvasAt(double x, double y) {
        for (VisibleCanvas visible : canvases) {
            if (visible.bounds().contains(x, y)) return visible.canvas();
        }
        return null;
    }

    private static void drawArrow(OverlayGraphics ui, int x, int y, int duration, long ticks) {
        int progress = duration > 0 ? (int) (22 * (ticks % duration) / duration) : 22;
        for (int row = 0; row < 15; row++) {
            int distance = Math.abs(row - 7);
            int left = distance > 3 ? 14 : 0;
            int right = 22 - distance;
            ui.fill(new Rect(x + left, y + row, right - left, 1), TEXT);
            int inside = distance >= 3 ? 15 : 1;
            int end = right - 1;
            if (inside >= end) continue;
            ui.fill(new Rect(x + inside, y + row, end - inside, 1), RECESS);
            int filled = Math.min(end, progress) - inside;
            if (filled > 0) ui.fill(new Rect(x + inside, y + row, filled, 1), 0xFFF2F2F2);
        }
    }

    static int wrappedPage(int page, int change, int count) {
        return count > 0 ? Math.floorMod(page + change, count) : 0;
    }

    private void movePage(int change) {
        page = wrappedPage(page, change, pages.size());
    }

    private void renderTree(OverlayGraphics ui, int x, int y, int width, int bottom) {
        boolean pinned = target().equals(state.getPinnedTarget());
        if (pinned && batch != state.getBatchSize()) {
            batch = state.getBatchSize();
            rebuildTree();
        }
        ui.button(new Rect(x, y, 17, 16), "−", false, () -> changeBatch(-1));
        ui.center("Batch: " + target().withAmount(batch).formatAmount(), new Rect(x + 19, y, 70, 16), TEXT);
        ui.button(new Rect(x + 91, y, 17, 16), "+", false, () -> changeBatch(1));
        ui.button(new Rect(x + width - 52, y, 52, 16), pinned ? "Unpin" : "Pin", pinned, () -> {
            if (pinned) state.unpinTree();
            else state.pinTree(target(), batch);
        });
        Rect list = new Rect(x, y + 19, width, bottom - y - 32);
        ui.recessed(list);
        if (plan == null) {
            ui.text("Batch is too large to calculate.", x + 4, y + 23, width - 8, TEXT);
            return;
        }
        int rowsY = list.y() + 2;
        visibleTreeRows = Math.max(0, (list.height() - 2) / 19);
        treeScroll = Math.min(treeScroll, Math.max(0, treeRows.size() - visibleTreeRows));
        for (int line = 0; line < visibleTreeRows && treeScroll + line < treeRows.size(); line++) {
            TreeRow row = treeRows.get(treeScroll + line);
            int lineY = rowsY + line * 19;
            int indent = 3 + Math.min(row.depth(), 8) * 8;
            if (row.key() == null) {
                ui.text(row.label(), x + 4, lineY + 5, width - 8, TEXT);
                continue;
            }
            ui.slot(x + indent, lineY, row.key());
            String name = row.amount() instanceof Double expected ? ui.expectedLabel(row.key(), expected)
                    : ui.entryLabel(row.key(), row.amount().longValue());
            ui.text(name + row.label(),
                    x + indent + 21, lineY + 5, width - indent - 23, row.color());
        }
        ui.text(plan.getTotalCrafts() + " crafts" + (plan.hasCycles() ? "  ·  Cycles detected" : "")
                        + (treeRows.size() > visibleTreeRows ? "  ·  Scroll for more" : ""),
                x + 2, bottom - 10, width - 4, MUTED);
    }

    private void rebuildTree() {
        try {
            plan = runtime.getPlanner().plan(target(), batch);
        } catch (ArithmeticException ignored) {
            plan = null;
            treeRows = List.of();
            return;
        }
        List<TreeRow> rows = new ArrayList<>();
        Deque<NodeDepth> remaining = new ArrayDeque<>();
        remaining.push(new NodeDepth(plan.getRoot(), 0));
        while (!remaining.isEmpty()) {
            NodeDepth current = remaining.pop();
            CraftingTreeNode node = current.node();
            String suffix = node.isCycleDetected() ? " (cycle)" : node.getRecipe() == null ? " (raw)"
                    : node.isProbabilistic() ? " (expected)" : "";
            int color = node.isCycleDetected() ? 0xFFB02020 : TEXT;
            rows.add(new TreeRow(node.getTarget(), node.getNeededAmount(), current.depth(), suffix, color));
            List<CraftingTreeNode> children = node.getChildren();
            for (int i = children.size() - 1; i >= 0; i--) {
                remaining.push(new NodeDepth(children.get(i), current.depth() + 1));
            }
        }
        addSummary(rows, "Raw ingredients", plan.getRawIngredients());
        addSummary(rows, "Surplus outputs", plan.getSurplusByproducts());
        addSummary(rows, "Reused surplus", plan.getReusedSurplus());
        addSummary(rows, "Expected byproducts", plan.getExpectedByproducts());
        addSummary(rows, "Net balance (guaranteed)", plan.getNetBalance());
        treeRows = rows;
    }

    private static void addSummary(List<TreeRow> rows, String heading, Map<EntryKey, ? extends Number> items) {
        if (items.isEmpty()) return;
        rows.add(new TreeRow(null, 0, 0, heading, TEXT));
        items.forEach((key, amount) -> rows.add(new TreeRow(key, amount, 0, "", TEXT)));
    }

    private void changeBatch(int change) {
        long next = Math.max(1, Math.min(9999, batch + change));
        if (next == batch) return;
        batch = next;
        if (target().equals(state.getPinnedTarget())) state.setBatchSize(batch);
        rebuildTree();
    }

    boolean scroll(double delta) {
        if (delta != 0) {
            int direction = delta > 0 ? -1 : 1;
            if (tree) treeScroll = Math.max(0, Math.min(treeRows.size() - visibleTreeRows, treeScroll + direction));
            else movePage(direction);
        }
        return true;
    }

    private record RecipeRow(RecipeRecord record, DelegateCanvas.Layout delegate, DeclarativeWidgetTree declarative) {
        private RecipeRow(RecipeRecord record) {
            this(record, record.getLayout() instanceof DelegateCanvas.Layout layout ? layout : null);
        }

        private RecipeRow(RecipeRecord record, DelegateCanvas.Layout delegate) {
            this(record, delegate, record.getLayout() instanceof DeclarativeWidgetTree widgets ? widgets
                    : delegate == null ? null : delegate.declarative());
        }

        int width() { return declarative != null ? declarative.getWidth() : delegate != null ? delegate.width() : 0; }
        int height() { return declarative != null ? declarative.getHeight() : delegate != null ? delegate.height() : 0; }
    }

    record RecipePage(int start, int end, int height) { }
    private record VisibleCanvas(DelegateCanvas.Layout layout, Rect bounds, DelegateCanvas canvas) { }
    private record NodeDepth(CraftingTreeNode node, int depth) { }
    private record TreeRow(EntryKey key, Number amount, int depth, String label, int color) { }
}
