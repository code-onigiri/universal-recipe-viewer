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
import java.util.Set;

import static io.github.codeonigiri.urv.mc.ui.common.OverlayGraphics.ACCENT;
import static io.github.codeonigiri.urv.mc.ui.common.OverlayGraphics.MUTED;
import static io.github.codeonigiri.urv.mc.ui.common.OverlayGraphics.PANEL_EDGE;
import static io.github.codeonigiri.urv.mc.ui.common.OverlayGraphics.TEXT;

final class RecipeOverlayView {
    private static final Map<String, String> CATEGORIES = Map.of(
            "crafting", "Crafting", "smelting", "Smelting", "blasting", "Blasting", "smoking", "Smoking",
            "campfire", "Campfire", "stonecutting", "Stonecutting", "smithing", "Smithing");

    private final UrvClientRuntime runtime;
    private final ViewerState state;
    private final RecipeVisit visit;
    private final Runnable close;
    private final Runnable back;
    private final Runnable forward;
    private final Map<String, List<RecipeRecord>> categories = new LinkedHashMap<>();
    private RecipeIndex index;
    private String category;
    private int recipe;
    private boolean tree;
    private long batch;
    private int treeScroll;
    private int visibleTreeRows;
    private CraftingTreePlan plan;
    private List<TreeRow> treeRows = List.of();
    private DelegateCanvas canvas;
    private final Map<Integer, DelegateCanvas> pressedCanvases = new HashMap<>();
    private DelegateCanvas.Layout lastLayout;
    private Rect lastCanvasBounds;

    RecipeOverlayView(UrvClientRuntime runtime, RecipeVisit visit, boolean tree,
                      Runnable close, Runnable back, Runnable forward) {
        this.runtime = runtime;
        this.state = runtime.getState();
        this.visit = visit;
        this.tree = tree;
        this.close = close;
        this.back = back;
        this.forward = forward;
        this.batch = visit.getTarget().equals(state.getPinnedTarget()) ? state.getBatchSize() : 1;
    }

    EntryKey target() {
        return visit.getTarget();
    }

    void render(OverlayGraphics ui, AbstractContainerScreen<?> screen) {
        syncRecipes();
        int width = screen.width;
        int height = screen.height;
        RecipeRecord selected = tree || category == null ? null : categories.get(category).get(recipe);
        DelegateCanvas.Layout layout = selected != null && selected.getLayout() instanceof DelegateCanvas.Layout delegate
                ? delegate : null;
        DeclarativeWidgetTree nativeLayout = selected != null && selected.getLayout() instanceof DeclarativeWidgetTree widgets
                ? widgets : null;
        int layoutWidth = layout != null ? layout.width() : nativeLayout != null ? nativeLayout.getWidth() : 0;
        int layoutHeight = layout != null ? layout.height() : nativeLayout != null ? nativeLayout.getHeight() : 0;
        ui.fill(new Rect(0, 0, width, height), 0x950E0917);
        int panelWidth = Math.min(width - 12, Math.max(264, layoutWidth + 22));
        Map<String, String> titles = new LinkedHashMap<>();
        int minTabWidth = 62;
        for (String id : categories.keySet()) {
            String title = categoryTitle(id);
            titles.put(id, title);
            minTabWidth = Math.max(minTabWidth, ui.minecraft.font.width(title) + 6);
        }
        int columns = Math.max(1, (panelWidth - 14) / minTabWidth);
        int tabsHeight = (categories.size() / columns + 1) * 18;
        int panelHeight = Math.min(height - 12,
                Math.max(204, layoutHeight + tabsHeight + 84));
        Rect box = new Rect((width - panelWidth) / 2, (height - panelHeight) / 2, panelWidth, panelHeight);
        ui.panel(box);
        ui.fill(new Rect(box.x() + 1, box.y() + 1, box.width() - 2, 2), ACCENT);
        ui.slot(box.x() + 7, box.y() + 8, target(), PANEL_EDGE);
        ui.text((visit.isUses() ? "Uses: " : "Recipes: ") + ui.name(target()),
                box.x() + 31, box.y() + 13, box.width() - 100, TEXT);
        ui.button(new Rect(box.x() + box.width() - 66, box.y() + 9, 16, 16), "<", false, back);
        ui.button(new Rect(box.x() + box.width() - 47, box.y() + 9, 16, 16), ">", false, forward);
        ui.button(new Rect(box.x() + box.width() - 24, box.y() + 9, 16, 16), "×", false, close);

        int x = box.x() + 7;
        int y = box.y() + 31;
        int contentWidth = box.width() - 14;
        int tabWidth = contentWidth / columns;
        int tab = 0;
        for (var entry : titles.entrySet()) {
            String id = entry.getKey();
            Rect tabBox = new Rect(x + tab % columns * tabWidth, y + tab / columns * 18, tabWidth - 2, 16);
            ui.button(tabBox, entry.getValue(), !tree && id.equals(category), () -> {
                category = id;
                recipe = 0;
                tree = false;
            });
            tab++;
        }
        Rect treeTab = new Rect(x + tab % columns * tabWidth, y + tab / columns * 18, tabWidth - 2, 16);
        ui.button(treeTab, "Tree", tree, () -> {
            tree = true;
            rebuildTree();
        });
        int bodyY = y + (tab / columns + 1) * 18 + 4;
        int bottom = box.y() + box.height() - 7;
        if (layout == null) canvas = null;
        if (tree) renderTree(ui, x, bodyY, contentWidth, bottom);
        else renderRecipe(ui, screen, x, bodyY, contentWidth, bottom);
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
        Set<RecipeRecord> related = new LinkedHashSet<>();
        if (visit.isUses()) {
            related.addAll(index.getUsesForInput(target()));
            related.addAll(index.getRecipesForCatalyst(target()));
        } else {
            related.addAll(index.getRecipesForOutput(target()));
        }
        for (RecipeRecord record : related) {
            String categoryId = CategoryNormalizer.normalize(record.getCategoryId());
            categories.computeIfAbsent(categoryId, ignored -> new ArrayList<>()).add(record);
        }
        category = categories.isEmpty() ? null : categories.keySet().iterator().next();
        recipe = 0;
        if (tree) rebuildTree();
    }

    private void renderRecipe(OverlayGraphics ui, AbstractContainerScreen<?> screen, int x, int y, int width, int bottom) {
        if (category == null) {
            ui.center(visit.isUses() ? "No known uses" : "No known recipes",
                    new Rect(x, y, width, Math.max(0, bottom - y)), MUTED);
            return;
        }
        List<RecipeRecord> records = categories.get(category);
        RecipeRecord record = records.get(recipe);
        var delegate = record.getLayout() instanceof DelegateCanvas.Layout layout ? layout : null;
        var declarative = record.getLayout() instanceof DeclarativeWidgetTree treeLayout ? treeLayout
                : delegate == null ? null : delegate.declarative();
        if (declarative != null) {
            canvas = null;
            renderDeclarative(ui, x, y, width, bottom, declarative, record.getOutputs());
        } else if (delegate != null) {
            var bounds = new Rect(x, y, width, Math.max(0, bottom - y - 34));
            if (canvas == null || delegate != lastLayout || !bounds.equals(lastCanvasBounds)) {
                canvas = new DelegateCanvas(delegate, new Rect2i(bounds.x(), bounds.y(), bounds.width(), bounds.height()));
                lastLayout = delegate;
                lastCanvasBounds = bounds;
            }
            canvas.render(ui.graphics, ui.mouseX, ui.mouseY);
        }
        boolean max = Screen.hasShiftDown();
        var status = RecipeTransferExecutor.preview(screen.getMenu(), ui.minecraft.player, record, max);
        if (status != RecipeTransferExecutor.Status.UNSUPPORTED) {
            boolean connected = PlatformNetwork.canSendTransfer();
            boolean ready = connected && status == RecipeTransferExecutor.Status.READY;
            Rect transferBox = new Rect(x, bottom - 32, 15, 15);
            ui.button(transferBox, "+", false, ready, () -> {
                boolean shift = Screen.hasShiftDown();
                if (RecipeTransferExecutor.preview(screen.getMenu(), ui.minecraft.player, record, shift)
                        == RecipeTransferExecutor.Status.READY
                        && PlatformNetwork.sendTransfer(record.getCategoryId(), record.getRecipeId(), shift)) close.run();
            });
            if (transferBox.contains(ui.mouseX, ui.mouseY)) {
                ui.tooltip(List.of(Component.literal(!connected ? "Recipe transfers are unavailable on this server"
                        : ready ? "Fill recipe slots (Shift: maximum)" : "Missing ingredients or no room to clear the inputs")));
            }
        } else if (delegate != null) {
            var transfer = delegate.transfer(screen, max);
            if (transfer != null) {
                Rect transferBox = new Rect(x, bottom - 32, 15, 15);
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
            var pin = new Rect(x + 20, bottom - 32, 40, 15);
            ui.button(pin, pinned ? "Unpin" : "Pin", pinned, () -> state.toggleComparisonRecipe(id));
            if (pin.contains(ui.mouseX, ui.mouseY)) {
                ui.tooltip(List.of(Component.literal(
                        pinned ? "Remove from Workspace comparison" : "Pin to Workspace comparison")));
            }
        }
        if (id != null && !visit.isUses()) {
            boolean isDefault = id.equals(state.getDefaultRecipe(target()));
            ui.button(new Rect(x + width - 86, bottom - 32, 86, 15), isDefault ? "Clear default" : "Set default",
                    isDefault, () -> state.setDefaultRecipe(target(), isDefault ? null : id));
        }
        ui.button(new Rect(x, bottom - 14, 20, 14), "<", false, () -> moveRecipe(-1));
        ui.center((recipe + 1) + " / " + records.size(), new Rect(x + 22, bottom - 14, width - 44, 14), MUTED);
        ui.button(new Rect(x + width - 20, bottom - 14, 20, 14), ">", false, () -> moveRecipe(1));
    }

    private void renderDeclarative(OverlayGraphics ui, int x, int y, int width, int bottom,
                                   DeclarativeWidgetTree layout, List<EntryKey> outputs) {
        int left = x + (width - layout.getWidth()) / 2;
        int top = y + Math.max(0, (bottom - y - 34 - layout.getHeight()) / 2);
        long ticks = System.currentTimeMillis() / 50;
        for (Widget widget : layout.getWidgets()) {
            int wx = left + widget.getX();
            int wy = top + widget.getY();
            if (widget instanceof SlotWidget slot) {
                List<EntryKey> alternatives = slot.getAlternatives();
                EntryKey key = alternatives.isEmpty() ? null : alternatives.get((int) (ticks / 30 % alternatives.size()));
                int color = switch (slot.getRole()) {
                    case INPUT -> PANEL_EDGE;
                    case OUTPUT -> ACCENT;
                    case CATALYST -> 0xFF637989;
                };
                String chance = slot.getRole() == SlotWidget.Role.OUTPUT ? OutputChance.label(key, outputs) : null;
                ui.slot(wx, wy, key, color, chance);
            } else if (widget instanceof ArrowWidget arrow) {
                drawArrow(ui, wx, wy, arrow.getDurationTicks(), ticks);
            } else if (widget instanceof LabelWidget label) {
                ui.text(label.getText(), wx, wy, Math.min(left + layout.getWidth(), x + width) - wx, TEXT);
            }
        }
    }

    EntryKey hovered(double x, double y) {
        return canvas == null ? null : canvas.hovered(x, y);
    }

    boolean delegateInput(double x, double y, InputConstants.Key key, int modifiers) {
        return canvas != null && canvas.input(x, y, key, modifiers);
    }

    void delegateMousePressed(double x, double y, int button, int modifiers) {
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
        return canvas != null && canvas.scroll(x, y, delta);
    }

    private static void drawArrow(OverlayGraphics ui, int x, int y, int duration, long ticks) {
        ui.fill(new Rect(x, y + 7, 20, 3), PANEL_EDGE);
        int progress = duration > 0 ? (int) (20 * (ticks % duration) / duration) : 20;
        if (progress > 0) ui.fill(new Rect(x, y + 7, progress, 3), ACCENT);
        for (int row = -5; row <= 5; row++) {
            ui.fill(new Rect(x + 18, y + 8 + row, 6 - Math.abs(row), 1), ACCENT);
        }
    }

    private void moveRecipe(int change) {
        if (category == null) return;
        int count = categories.get(category).size();
        recipe = Math.max(0, Math.min(count - 1, recipe + change));
    }

    private void renderTree(OverlayGraphics ui, int x, int y, int width, int bottom) {
        boolean pinned = target().equals(state.getPinnedTarget());
        if (pinned && batch != state.getBatchSize()) {
            batch = state.getBatchSize();
            rebuildTree();
        }
        ui.button(new Rect(x, y, 17, 16), "−", false, () -> changeBatch(-1));
        ui.center("Batch: " + batch, new Rect(x + 19, y, 70, 16), TEXT);
        ui.button(new Rect(x + 91, y, 17, 16), "+", false, () -> changeBatch(1));
        ui.button(new Rect(x + width - 52, y, 52, 16), pinned ? "Unpin" : "Pin", pinned, () -> {
            if (pinned) state.unpinTree();
            else state.pinTree(target(), batch);
        });
        if (plan == null) {
            ui.text("Batch is too large to calculate.", x + 2, y + 23, width - 4, MUTED);
            return;
        }
        int rowsY = y + 20;
        visibleTreeRows = Math.max(0, (bottom - rowsY - 13) / 19);
        treeScroll = Math.min(treeScroll, Math.max(0, treeRows.size() - visibleTreeRows));
        for (int line = 0; line < visibleTreeRows && treeScroll + line < treeRows.size(); line++) {
            TreeRow row = treeRows.get(treeScroll + line);
            int lineY = rowsY + line * 19;
            int indent = Math.min(row.depth(), 8) * 8;
            if (row.key() == null) {
                ui.text(row.label(), x + 2, lineY + 5, width - 4, ACCENT);
                continue;
            }
            ui.slot(x + indent, lineY, row.key(), PANEL_EDGE);
            ui.text(row.amount() + "× " + ui.name(row.key()) + row.label(),
                    x + indent + 21, lineY + 5, width - indent - 23, row.color());
        }
        ui.text(plan.getTotalCrafts() + " crafts" + (treeRows.size() > visibleTreeRows ? "  ·  Scroll for more" : ""),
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
            String suffix = node.isCycleDetected() ? " (cycle)" : node.getRecipe() == null ? " (raw)" : "";
            int color = node.isCycleDetected() ? 0xFFFF9A9A : TEXT;
            rows.add(new TreeRow(node.getTarget(), node.getNeededAmount(), current.depth(), suffix, color));
            List<CraftingTreeNode> children = node.getChildren();
            for (int i = children.size() - 1; i >= 0; i--) {
                remaining.push(new NodeDepth(children.get(i), current.depth() + 1));
            }
        }
        addSummary(rows, "Raw ingredients", plan.getRawIngredients());
        addSummary(rows, "Surplus outputs", plan.getSurplusByproducts());
        treeRows = rows;
    }

    private static void addSummary(List<TreeRow> rows, String heading, Map<EntryKey, Long> items) {
        if (items.isEmpty()) return;
        rows.add(new TreeRow(null, 0, 0, heading, ACCENT));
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
            else moveRecipe(direction);
        }
        return true;
    }

    private record NodeDepth(CraftingTreeNode node, int depth) { }
    private record TreeRow(EntryKey key, long amount, int depth, String label, int color) { }
}
