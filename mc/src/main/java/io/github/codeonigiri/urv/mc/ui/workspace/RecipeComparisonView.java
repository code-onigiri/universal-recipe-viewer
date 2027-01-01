package io.github.codeonigiri.urv.mc.ui.workspace;

import io.github.codeonigiri.urv.index.RecipeIndex;
import io.github.codeonigiri.urv.ir.EntryKey;
import io.github.codeonigiri.urv.ir.RecipeRecord;
import io.github.codeonigiri.urv.mc.platform.UrvClientRuntime;
import io.github.codeonigiri.urv.mc.ui.common.OverlayGraphics;
import io.github.codeonigiri.urv.mc.ui.common.OverlayGraphics.Rect;
import io.github.codeonigiri.urv.state.ViewerState;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

import static io.github.codeonigiri.urv.mc.ui.common.OverlayGraphics.ACCENT;
import static io.github.codeonigiri.urv.mc.ui.common.OverlayGraphics.MUTED;
import static io.github.codeonigiri.urv.mc.ui.common.OverlayGraphics.TEXT;
import static io.github.codeonigiri.urv.mc.ui.workspace.RecipeDetails.LINE;

final class RecipeComparisonView {
    private final UrvClientRuntime runtime;
    private final ViewerState state;
    private RecipeIndex index;
    private final Map<String, RecipeRecord> byId = new LinkedHashMap<>();
    private EntryKey target;
    private int candidate;
    private int first;
    private String activeRecipe;
    private int scroll;
    private int count;
    private Rect tabs;
    private Rect columns;

    RecipeComparisonView(UrvClientRuntime runtime) {
        this.runtime = runtime;
        state = runtime.getState();
    }

    void render(OverlayGraphics ui, Rect bounds, EntryKey target) {
        syncIndex();
        if (!Objects.equals(this.target, target)) {
            this.target = target;
            candidate = 0;
        }
        renderAdd(ui, bounds, target);
        List<String> pinned = state.getComparisonRecipes();
        int x = bounds.x();
        int y = bounds.y() + 21;
        int width = bounds.width();
        if (pinned.isEmpty()) {
            first = 0;
            activeRecipe = null;
            scroll = 0;
            count = 0;
            tabs = null;
            columns = null;
            ui.text("No recipes pinned. Use Pin here, in the flowchart inspector, or in EMI mode.",
                    x + 4, y + 10, width - 8, MUTED);
            return;
        }

        count = Math.min(pinned.size(), width >= 465 ? 3 : width >= 220 ? 2 : 1);
        first = Math.max(0, Math.min(first, pinned.size() - count));
        int active = pinned.indexOf(activeRecipe);
        if (active < first || active >= first + count) activeRecipe = pinned.get(first);
        tabs = new Rect(x, y, width, 17);
        columns = new Rect(x, y + 20, width, bounds.height() - 41);
        boolean paged = pinned.size() > count;
        int margin = paged ? 18 : 0;
        int colWidth = (width - margin * 2) / count;
        if (paged) {
            ui.button(new Rect(x, y, 15, 17), "<", false, first > 0, () -> moveColumns(-1));
            ui.button(new Rect(x + width - 15, y, 15, 17), ">", false, first + count < pinned.size(),
                    () -> moveColumns(1));
        }

        var sections = new ArrayList<List<List<RecipeDetails.Row>>>();
        for (int i = 0; i < count; i++) {
            String id = pinned.get(first + i);
            RecipeRecord recipe = byId.get(id);
            int left = x + margin + i * colWidth;
            var tab = new Rect(left, y, colWidth - 18, 17);
            String label = recipe != null && !recipe.getOutputs().isEmpty()
                    ? ui.name(recipe.getOutputs().get(0)) : id;
            int selected = first + i;
            ui.button(tab, label, id.equals(activeRecipe), () -> {
                activeRecipe = id;
                first = Math.min(selected, pinned.size() - count);
                scroll = 0;
            });
            if (tab.contains(ui.mouseX, ui.mouseY)) ui.tooltip(List.of(Component.literal(id)));
            ui.button(new Rect(left + colWidth - 17, y, 14, 17), "×", false, () -> {
                state.unpinComparisonRecipe(id);
                scroll = 0;
            });
            ui.panel(new Rect(left, columns.y(), colWidth - 3, columns.height()));
            sections.add(recipe == null ? List.of(List.of(new RecipeDetails.Row(id, TEXT),
                    new RecipeDetails.Row("Recipe no longer available", MUTED))) : RecipeDetails.sections(ui, recipe));
        }
        renderSections(ui, sections, x + margin, colWidth);
    }

    private void renderAdd(OverlayGraphics ui, Rect bounds, EntryKey target) {
        var candidates = new LinkedHashMap<String, RecipeRecord>();
        if (target != null) {
            for (RecipeRecord recipe : index.getRecipesForOutput(target)) {
                if (recipe.getRecipeId() != null) candidates.putIfAbsent(recipe.getRecipeId(), recipe);
            }
        }
        int x = bounds.x();
        int y = bounds.y();
        int width = bounds.width();
        if (candidates.isEmpty()) {
            ui.text(target == null ? "Choose an item to find recipes to pin." : "No recipes with IDs for this target.",
                    x + 4, y + 4, width - 8, MUTED);
            return;
        }
        var options = new ArrayList<>(candidates.values());
        candidate = Math.max(0, Math.min(candidate, options.size() - 1));
        RecipeRecord option = options.get(candidate);
        var label = new Rect(x + 18, y, width - 106, 16);
        String description = (candidate + 1) + "/" + options.size() + "  " + option.getCategoryId() + "  " + option.getRecipeId();
        ui.center(description, label, TEXT);
        if (label.contains(ui.mouseX, ui.mouseY)) ui.tooltip(List.of(Component.literal(description)));
        ui.button(new Rect(x, y, 15, 16), "<", false, candidate > 0, () -> candidate--);
        ui.button(new Rect(x + width - 86, y, 15, 16), ">", false, candidate + 1 < options.size(), () -> candidate++);
        boolean pinned = state.isComparisonRecipePinned(option.getRecipeId());
        ui.button(new Rect(x + width - 67, y, 65, 16), pinned ? "Pinned" : "Pin recipe", pinned, !pinned, () -> {
            state.pinComparisonRecipe(option.getRecipeId());
            activeRecipe = option.getRecipeId();
            first = Math.max(0, state.getComparisonRecipes().size() - Math.max(1, count));
            scroll = 0;
        });
    }

    private void renderSections(OverlayGraphics ui, List<List<List<RecipeDetails.Row>>> recipes,
                                int x, int colWidth) {
        int sectionCount = recipes.stream().mapToInt(List::size).max().orElse(0);
        int[] heights = new int[sectionCount];
        int total = 0;
        for (int section = 0; section < sectionCount; section++) {
            for (var recipe : recipes) {
                if (section < recipe.size()) heights[section] = Math.max(heights[section], recipe.get(section).size());
            }
            total += heights[section] + 1;
        }
        int visible = Math.max(0, (columns.height() - 9) / LINE);
        scroll = Math.max(0, Math.min(scroll, total - 1 - visible));
        for (int i = 0; i < recipes.size(); i++) {
            var sections = recipes.get(i);
            int row = 0;
            for (int section = 0; section < sections.size(); section++) {
                var rows = sections.get(section);
                for (int j = 0; j < rows.size(); j++) {
                    int line = row + j - scroll;
                    if (line >= 0 && line < visible) {
                        rows.get(j).render(ui, x + i * colWidth + 5, columns.y() + 5 + line * LINE, colWidth - 13);
                    }
                }
                row += heights[section] + 1;
            }
        }
    }

    private void syncIndex() {
        RecipeIndex current = runtime.getRecipeIndex();
        if (current == index) return;
        index = current;
        byId.clear();
        for (String category : index.getCategoryIds()) {
            for (RecipeRecord recipe : index.getRecipesByCategory(category)) {
                if (recipe.getRecipeId() != null) byId.putIfAbsent(recipe.getRecipeId(), recipe);
            }
        }
    }

    private void moveColumns(int direction) {
        first = Math.max(0, Math.min(first + direction, state.getComparisonRecipes().size() - count));
        scroll = 0;
    }

    void scroll(double x, double y, double delta) {
        if (tabs == null || delta == 0) return;
        int direction = delta > 0 ? -1 : 1;
        if (tabs.contains(x, y) || Screen.hasShiftDown() && columns.contains(x, y)) moveColumns(direction);
        else if (columns.contains(x, y)) scroll = Math.max(0, scroll + direction);
    }
}
