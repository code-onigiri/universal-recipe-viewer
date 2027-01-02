package io.github.codeonigiri.urv.legacy1710.ui;

import io.github.codeonigiri.urv.dedup.CategoryNormalizer;
import io.github.codeonigiri.urv.index.RecipeIndex;
import io.github.codeonigiri.urv.ir.DeclarativeWidgetTree;
import io.github.codeonigiri.urv.ir.DeclarativeWidgetTree.ArrowWidget;
import io.github.codeonigiri.urv.ir.DeclarativeWidgetTree.LabelWidget;
import io.github.codeonigiri.urv.ir.DeclarativeWidgetTree.SlotWidget;
import io.github.codeonigiri.urv.ir.DeclarativeWidgetTree.Widget;
import io.github.codeonigiri.urv.ir.EntryKey;
import io.github.codeonigiri.urv.ir.RecipeRecord;
import io.github.codeonigiri.urv.legacy1710.bridge.nei.LegacyNeiBridgeState;
import io.github.codeonigiri.urv.legacy1710.platform.LegacyClientRuntime;
import io.github.codeonigiri.urv.legacy1710.platform.LegacyRecipeLayouts;
import io.github.codeonigiri.urv.spi.GuiRect;
import io.github.codeonigiri.urv.state.ViewerMode;
import io.github.codeonigiri.urv.state.ViewerState;
import io.github.codeonigiri.urv.tree.CraftingTreeNode;
import io.github.codeonigiri.urv.tree.CraftingTreePlan;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.inventory.GuiContainer;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import static io.github.codeonigiri.urv.legacy1710.ui.LegacyOverlayGraphics.*;

final class LegacyRecipeModal {
    private enum Tab { RECIPES, TREE, COMPARE, FLOWCHART }

    private final LegacyClientRuntime runtime;
    private final ViewerState state;
    private final LegacyPlanCache plans;
    private final EntryKey target;
    private final boolean uses;
    private final List<String> categoryFilter;
    private final Map<String, List<RecipeRecord>> recipes = new LinkedHashMap<>();
    private final Map<String, RecipeRecord> recipesById = new LinkedHashMap<>();
    private final LegacyOverlayHits hits = new LegacyOverlayHits();
    private RecipeIndex index;
    private Tab tab = Tab.RECIPES;
    private int page;
    private int category;
    private int comparePage;
    private int workspaceOffset;
    private int maxWorkspaceOffset;
    private boolean closed;

    LegacyRecipeModal(LegacyClientRuntime runtime, EntryKey target, boolean uses,
                      List<String> categoryFilter, LegacyPlanCache plans) {
        this.runtime = runtime;
        this.state = runtime.getState();
        this.target = target;
        this.uses = uses;
        this.categoryFilter = categoryFilter;
        this.plans = plans;
    }

    LegacyOverlayHits.Hit hit(int x, int y) { return hits.at(x, y); }

    static List<RecipeRecord> findRecipes(RecipeIndex index, EntryKey target, boolean uses, List<String> categories) {
        Set<RecipeRecord> recipes = new LinkedHashSet<>();
        if (target != null) {
            recipes.addAll(uses ? index.getUsesForInput(target) : index.getRecipesForOutput(target));
            if (uses) recipes.addAll(index.getRecipesForCatalyst(target));
        } else {
            for (String category : categories) {
                recipes.addAll(index.getRecipesByCategory(category));
                String normalized = CategoryNormalizer.normalize(category);
                if (!normalized.equals(category)) recipes.addAll(index.getRecipesByCategory(normalized));
            }
        }
        return new ArrayList<>(recipes);
    }

    private void refresh() {
        RecipeIndex next = runtime.getRecipeIndex();
        if (index == next) return;
        index = next;
        recipes.clear();
        recipesById.clear();
        for (RecipeRecord record : findRecipes(index, target, uses, categoryFilter)) {
            recipes.computeIfAbsent(record.getCategoryId(), ignored -> new ArrayList<>()).add(record);
            if (record.getRecipeId() != null) recipesById.put(record.getRecipeId(), record);
        }
        for (String id : index.getCategoryIds()) {
            for (RecipeRecord record : index.getRecipesByCategory(id)) {
                if (record.getRecipeId() != null) recipesById.putIfAbsent(record.getRecipeId(), record);
            }
        }
    }

    void draw(LegacyOverlayGraphics graphics, GuiContainer screen, int mouseX, int mouseY) {
        refresh();
        hits.begin(mouseX, mouseY);
        int w = Math.min(266, screen.width - 12), h = Math.min(194, screen.height - 12);
        fill(0, 0, screen.width, screen.height, 0x80000000);
        if (w < 110 || h < 94) return;
        int x = (screen.width - w) / 2, y = (screen.height - h) / 2;
        panel(new GuiRect(x, y, w, h));
        graphics.center(target == null ? "Recipes" : (uses ? "Uses: " : "Recipes: ") + graphics.name(target),
                new GuiRect(x + 5, y + 3, w - 31, 15), TEXT);
        hits.button(graphics, new GuiRect(x + w - 20, y + 4, 15, 14), "X", false, true, () -> closed = true);
        int tabWidth = (w - 10) / 4;
        String[] labels = {"Recipes", "Tree", "Compare", "Flowchart"};
        for (Tab option : Tab.values()) {
            hits.button(graphics, new GuiRect(x + 5 + option.ordinal() * tabWidth, y + 21, tabWidth, 16),
                    labels[option.ordinal()], tab == option, true, () -> select(option));
        }
        GuiRect body = new GuiRect(x + 6, y + 40, w - 12, h - 46);
        switch (tab) {
            case RECIPES: drawRecipes(graphics, screen, body); break;
            case COMPARE: drawCompare(graphics, body); break;
            default: drawPlan(graphics, body); break;
        }
    }

    boolean isClosed() { return closed; }

    private void select(Tab option) {
        tab = option;
        workspaceOffset = 0;
        maxWorkspaceOffset = 0;
        state.setMode(option == Tab.RECIPES ? ViewerMode.EMI_LIKE : ViewerMode.WORKSPACE);
        state.setWorkspaceComparing(option == Tab.COMPARE);
    }

    private void drawRecipes(LegacyOverlayGraphics g, GuiContainer screen, GuiRect box) {
        if (recipes.isEmpty()) {
            g.center("No recipes found", box, TEXT);
            return;
        }
        int x = box.getX(), y = box.getY(), w = box.getWidth(), h = box.getHeight();
        List<String> categories = new ArrayList<>(recipes.keySet());
        category = clamp(category, categories.size() - 1);
        int visible = Math.max(1, (w - 28) / 65);
        int start = category / visible * visible;
        int tabWidth = (w - 28) / visible;
        hits.button(g, new GuiRect(x, y, 13, 15), "<", false, start > 0, () -> changeCategory(start - 1));
        hits.button(g, new GuiRect(x + w - 13, y, 13, 15), ">", false, start + visible < categories.size(),
                () -> changeCategory(start + visible));
        for (int i = start; i < Math.min(start + visible, categories.size()); i++) {
            final int selected = i;
            String name = categoryName(categories.get(i));
            hits.button(g, new GuiRect(x + 14 + (i - start) * tabWidth, y, tabWidth, 15),
                    name, i == category, true, () -> changeCategory(selected));
        }
        List<RecipeRecord> records = recipes.get(categories.get(category));
        page = clamp(page, records.size() - 1);
        RecipeRecord recipe = records.get(page);
        int footer = y + h - 15;
        drawLayout(g, recipe, new GuiRect(x, y + 18, w, h - 35));
        hits.button(g, new GuiRect(x, footer, 14, 15), "<", false, page > 0, () -> page--);
        hits.button(g, new GuiRect(x + 16, footer, 14, 15), ">", false, page + 1 < records.size(), () -> page++);
        g.text((page + 1) + " / " + records.size(), x + 33, footer + 4, w - 93, TEXT);
        String id = recipe.getRecipeId();
        if (id != null) {
            boolean pinned = state.isComparisonRecipePinned(id);
            hits.button(g, new GuiRect(x + w - 64, footer, 46, 15), pinned ? "Unpin" : "Compare", pinned,
                    true, () -> state.toggleComparisonRecipe(id));
        }
        LegacyNeiBridgeState.NativeBridge bridge = LegacyNeiBridgeState.getScreenBridge();
        boolean transfer = recipe.getTransferKey() != null
                && bridge.transfer(screen, Minecraft.getMinecraft().thePlayer, recipe, false, false);
        hits.button(g, new GuiRect(x + w - 15, footer, 15, 15), "+", false, transfer, () -> {
            if (bridge.transfer(screen, Minecraft.getMinecraft().thePlayer, recipe, GuiScreen.isShiftKeyDown(), true)) {
                closed = true;
            }
        });
    }

    private void changeCategory(int selected) { category = selected; page = 0; }

    private static String categoryName(String id) {
        String name = id.substring(id.indexOf(':') + 1).replace('_', ' ');
        return name.isEmpty() ? id : Character.toUpperCase(name.charAt(0)) + name.substring(1);
    }

    private void drawLayout(LegacyOverlayGraphics g, RecipeRecord recipe, GuiRect box) {
        if (box.isEmpty()) return;
        DeclarativeWidgetTree layout;
        if (recipe.getLayout() instanceof DeclarativeWidgetTree) {
            layout = (DeclarativeWidgetTree) recipe.getLayout();
        } else {
            List<List<EntryKey>> inputs = new ArrayList<>();
            recipe.getInputs().forEach(node -> inputs.add(node.getAlternatives()));
            int columns = Math.max(1, Math.min(3, inputs.size()));
            layout = LegacyRecipeLayouts.grid(inputs, columns, (inputs.size() + columns - 1) / columns,
                    recipe.getOutputs(), recipe.getDurationTicks());
        }
        int x = box.getX() + Math.max(1, (box.getWidth() - layout.getWidth()) / 2);
        int y = box.getY() + Math.max(1, (box.getHeight() - layout.getHeight()) / 2);
        long frame = System.currentTimeMillis() / 1200;
        g.clip(box, () -> {
            for (Widget widget : layout.getWidgets()) {
                int wx = x + widget.getX(), wy = y + widget.getY();
                if (widget instanceof SlotWidget) {
                    List<EntryKey> alternatives = ((SlotWidget) widget).getAlternatives();
                    EntryKey key = alternatives.isEmpty() ? null : alternatives.get((int) (frame % alternatives.size()));
                    hits.slot(g, new GuiRect(wx, wy, SLOT, SLOT), key, false, box);
                } else if (widget instanceof ArrowWidget) {
                    int ticks = ((ArrowWidget) widget).getDurationTicks();
                    fill(wx, wy + 7, 16, 4, DARK);
                    for (int row = 0; row < 12; row++) {
                        fill(wx + 15, wy + 3 + row, Math.min(row + 1, 12 - row), 1, DARK);
                    }
                    if (ticks > 0) fill(wx, wy + 8, (int) (System.currentTimeMillis() % (50L * ticks) * 15 / (50L * ticks)),
                            2, WHITE);
                } else if (widget instanceof LabelWidget) {
                    g.text(((LabelWidget) widget).getText(), wx, wy, box.getX() + box.getWidth() - wx, TEXT);
                }
            }
        });
    }

    private void drawCompare(LegacyOverlayGraphics g, GuiRect box) {
        List<String> ids = state.getComparisonRecipes();
        if (ids.isEmpty()) {
            g.center("Pin recipes from the Recipes tab", box, TEXT);
            return;
        }
        int columns = box.getWidth() >= 216 ? 2 : 1;
        int pages = 1 + (ids.size() - 1) / columns;
        comparePage = clamp(comparePage, pages - 1);
        int x = box.getX(), y = box.getY(), w = box.getWidth(), h = box.getHeight();
        hits.button(g, new GuiRect(x, y, 14, 15), "<", false, comparePage > 0, () -> comparePage--);
        hits.button(g, new GuiRect(x + w - 14, y, 14, 15), ">", false, comparePage + 1 < pages, () -> comparePage++);
        g.center("Pinned recipes " + (comparePage + 1) + " / " + pages, new GuiRect(x + 16, y, w - 32, 15), TEXT);
        int columnWidth = w / columns;
        for (int col = 0; col < columns && comparePage * columns + col < ids.size(); col++) {
            String id = ids.get(comparePage * columns + col);
            int left = x + col * columnWidth;
            RecipeRecord record = recipesById.get(id);
            g.text(record == null ? id : categoryName(record.getCategoryId()), left + 2, y + 20, columnWidth - 4, TEXT);
            if (record != null) drawLayout(g, record, new GuiRect(left, y + 30, columnWidth - 1, h - 48));
            else g.text("Recipe unavailable", left + 2, y + 32, columnWidth - 4, TEXT);
            hits.button(g, new GuiRect(left + 2, y + h - 15, 44, 15), "Unpin", false, true,
                    () -> state.unpinComparisonRecipe(id));
        }
    }

    private void drawPlan(LegacyOverlayGraphics g, GuiRect box) {
        EntryKey key = !uses && target != null ? target : state.getPinnedTarget();
        if (key == null) {
            g.center("Choose an output or pin a tree", box, TEXT);
            return;
        }
        int x = box.getX(), y = box.getY(), w = box.getWidth(), h = box.getHeight();
        long batch = state.getBatchSize();
        hits.button(g, new GuiRect(x, y, 14, 15), "-", false, batch > 1, () -> state.setBatchSize(batch - 1));
        hits.button(g, new GuiRect(x + 16, y, 14, 15), "+", false, batch < Long.MAX_VALUE,
                () -> state.setBatchSize(batch + 1));
        g.text("Batch: " + batch, x + 33, y + 4, w - 81, TEXT);
        boolean pinned = key.identityKey().equals(state.getPinnedTarget());
        hits.button(g, new GuiRect(x + w - 44, y, 44, 15), pinned ? "Unpin" : "Pin", pinned, true, () -> {
            if (pinned) state.unpinTree();
            else state.pinTree(key, batch);
        });
        CraftingTreePlan plan = plans.get(key, batch);
        if (plan == null) {
            g.center("Crafting plan unavailable", box, TEXT);
            return;
        }
        g.text(plan.getTotalCrafts() + " crafts  |  " + plan.getRawIngredients().size() + " raw ingredients",
                x + 2, y + 19, w - 4, TEXT);
        GuiRect canvas = new GuiRect(x + 2, y + 30, w - 4, h - 30);
        List<LegacyPlanCache.Row> rows = plans.rows();
        int pitch = tab == Tab.FLOWCHART ? 23 : 19;
        maxWorkspaceOffset = Math.max(0, rows.size() - Math.max(1, canvas.getHeight() / pitch));
        workspaceOffset = clamp(workspaceOffset, maxWorkspaceOffset);
        g.clip(canvas, () -> {
            for (int i = workspaceOffset; i < rows.size(); i++) {
                int rowY = canvas.getY() + (i - workspaceOffset) * pitch;
                if (rowY >= canvas.getY() + canvas.getHeight()) break;
                LegacyPlanCache.Row row = rows.get(i);
                CraftingTreeNode node = row.node;
                int indent = Math.min(w - 45, row.depth * (tab == Tab.FLOWCHART ? 17 : 10));
                int left = canvas.getX() + indent;
                if (tab == Tab.FLOWCHART) {
                    if (indent > 0) {
                        fill(left - 9, rowY - 5, 1, 16, DARK);
                        fill(left - 9, rowY + 10, 9, 1, DARK);
                    }
                    panel(new GuiRect(left, rowY, w - indent - 6, 21));
                }
                hits.slot(g, new GuiRect(left + 1, rowY + 1, SLOT, SLOT), node.getTarget(), false, canvas);
                g.text(node.getNeededAmount() + " x " + g.name(node.getTarget()) + (node.isCycleDetected() ? " (cycle)" : ""),
                        left + 22, rowY + 6, w - indent - 30, node.isCycleDetected() ? 0xFF9A2525 : TEXT);
            }
        });
    }

    void scroll(int direction) {
        if (tab == Tab.RECIPES && !recipes.isEmpty()) {
            List<List<RecipeRecord>> categories = new ArrayList<>(recipes.values());
            page = clamp(page + direction, categories.get(clamp(category, categories.size() - 1)).size() - 1);
        } else if (tab == Tab.COMPARE) {
            comparePage = Math.max(0, comparePage + direction);
        } else {
            workspaceOffset = clamp(workspaceOffset + direction, maxWorkspaceOffset);
        }
    }

    private static int clamp(int value, int max) { return Math.max(0, Math.min(value, max)); }
}
