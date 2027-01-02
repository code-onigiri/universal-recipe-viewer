package io.github.codeonigiri.urv.legacy1122.ui;

import io.github.codeonigiri.urv.index.IndexEntry;
import io.github.codeonigiri.urv.index.SearchIndex;
import io.github.codeonigiri.urv.ir.EntryKey;
import io.github.codeonigiri.urv.legacy1122.platform.LegacyClientRuntime;
import io.github.codeonigiri.urv.legacy1122.platform.LegacyPlatformServices;
import io.github.codeonigiri.urv.spi.ExclusionZoneLayout;
import io.github.codeonigiri.urv.spi.GuiRect;
import io.github.codeonigiri.urv.spi.RecipeClickArea;
import io.github.codeonigiri.urv.state.ViewerMode;
import io.github.codeonigiri.urv.state.ViewerState;
import io.github.codeonigiri.urv.tree.CraftingTreePlan;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiTextField;
import net.minecraft.client.gui.inventory.GuiContainer;
import org.lwjgl.input.Keyboard;

import java.util.Collections;
import java.util.List;

import static io.github.codeonigiri.urv.legacy1122.ui.LegacyOverlayGraphics.*;

public final class LegacyUrvOverlay {
    private final LegacyClientRuntime runtime;
    private final ViewerState state;
    private final LegacyPlanCache overlayPlans;
    private final LegacyPlanCache modalPlans;
    private final LegacyOverlayHits hits = new LegacyOverlayHits();
    private GuiContainer screen;
    private GuiRect left;
    private GuiRect right;
    private GuiRect searchBounds;
    private GuiTextField searchField;
    private long lastCursorTick;
    private LegacyRecipeModal modal;
    private List<IndexEntry> indexSnapshot;
    private List<IndexEntry> results = Collections.emptyList();
    private String query;
    private int indexPage;
    private int favoritePage;

    LegacyUrvOverlay(LegacyClientRuntime runtime) {
        this.runtime = runtime;
        state = runtime.getState();
        overlayPlans = new LegacyPlanCache(runtime);
        modalPlans = new LegacyPlanCache(runtime);
    }

    void reset(GuiContainer current) {
        screen = current;
        modal = null;
        searchField = null;
        searchBounds = null;
        left = right = null;
        hits.clear();
    }

    void draw(GuiContainer current, int mouseX, int mouseY) {
        if (screen != current) reset(current);
        if (modal != null && modal.isClosed()) modal = null;
        Minecraft minecraft = Minecraft.getMinecraft();
        LegacyOverlayGraphics graphics = new LegacyOverlayGraphics(minecraft, current.width, current.height);
        hits.begin(mouseX, mouseY);
        GuiRect bounds = new GuiRect(2, 2, current.width - 4, current.height - 4);
        GuiRect container = LegacyPlatformServices.containerBounds(current);
        List<GuiRect> exclusions = runtime.getPlatformServices().getExclusionZones(current);
        left = ExclusionZoneLayout.findPanelBounds(bounds, container, exclusions,
                ExclusionZoneLayout.Side.LEFT, 38, 62).orElse(null);
        right = ExclusionZoneLayout.findPanelBounds(bounds, container, exclusions,
                ExclusionZoneLayout.Side.RIGHT, 38, 57).orElse(null);
        if (left != null) drawFavorites(graphics, limitWidth(left, true));
        if (right != null) drawIndex(graphics, minecraft, limitWidth(right, false));
        else {
            searchField = null;
            searchBounds = null;
        }
        if (modal != null) {
            graphics = new LegacyOverlayGraphics(minecraft, current.width, current.height);
            modal.draw(graphics, current, mouseX, mouseY);
        } else if (!inside(left, mouseX, mouseY) && !inside(right, mouseX, mouseY)) {
            for (RecipeClickArea area : runtime.getPlatformServices().getRecipeClickAreas(current)) {
                if (area.contains(mouseX, mouseY) && area.getTooltip() != null) {
                    graphics.tooltip(area.getTooltip());
                    break;
                }
            }
        }
        graphics.drawTooltip(mouseX, mouseY);
    }

    private void refreshResults() {
        SearchIndex index = runtime.getSearchIndex();
        List<IndexEntry> snapshot = index.search("");
        String nextQuery = state.getSearchQuery();
        if (snapshot == indexSnapshot && nextQuery.equals(query)) return;
        if (!nextQuery.equals(query)) indexPage = 0;
        indexSnapshot = snapshot;
        query = nextQuery;
        results = query.isEmpty() ? snapshot : index.search(query);
    }

    private void drawIndex(LegacyOverlayGraphics g, Minecraft minecraft, GuiRect box) {
        right = box;
        panel(box);
        refreshResults();
        int x = box.getX(), y = box.getY(), w = box.getWidth(), h = box.getHeight();
        GuiRect fieldBounds = new GuiRect(x + 4, y + h - 16, w - 8, 12);
        if (!fieldBounds.equals(searchBounds)) {
            boolean focused = searchField != null && searchField.isFocused();
            searchBounds = fieldBounds;
            searchField = new GuiTextField(0, minecraft.fontRenderer, fieldBounds.getX(), fieldBounds.getY(),
                    fieldBounds.getWidth(), fieldBounds.getHeight());
            searchField.setMaxStringLength(256);
            searchField.setFocused(focused);
            searchField.setText(state.getSearchQuery());
        } else if (!searchField.getText().equals(state.getSearchQuery())) {
            searchField.setText(state.getSearchQuery());
        }
        long tick = Minecraft.getSystemTime() / 50;
        if (tick != lastCursorTick) {
            searchField.updateCursorCounter();
            lastCursorTick = tick;
        }
        LegacyOverlayGrid grid = new LegacyOverlayGrid(new GuiRect(x + 4, y + 20, w - 8, h - 39),
                results.size(), indexPage);
        indexPage = grid.page();
        pagination(g, box, grid, () -> indexPage--, () -> indexPage++);
        if (results.isEmpty()) g.text("No results", x + 4, y + 23, w - 8, TEXT);
        for (int i = grid.start(); i < grid.end(); i++) {
            EntryKey key = results.get(i).getKey();
            hits.slot(g, grid.slot(i), key, state.containsFavorite(key), null);
        }
        searchField.drawTextBox();
        if (!searchField.isFocused() && query.isEmpty()) {
            g.text("Search...", fieldBounds.getX() + 4, fieldBounds.getY() + 2, fieldBounds.getWidth() - 7, 0xFFAAAAAA);
        }
    }

    private void drawFavorites(LegacyOverlayGraphics g, GuiRect box) {
        left = box;
        panel(box);
        int x = box.getX(), y = box.getY(), w = box.getWidth(), h = box.getHeight();
        List<EntryKey> favorites = state.getFavorites();
        EntryKey target = state.getPinnedTarget();
        int summaryHeight = target == null ? 15 : w >= 82 ? 56 : 67;
        if (h < summaryHeight + 41) summaryHeight = 15;
        LegacyOverlayGrid grid = new LegacyOverlayGrid(new GuiRect(x + 4, y + 19, w - 8, h - 22 - summaryHeight),
                favorites.size(), favoritePage);
        favoritePage = grid.page();
        pagination(g, box, grid, () -> favoritePage--, () -> favoritePage++);
        if (favorites.isEmpty()) g.text("Favorites", x + 4, y + 22, w - 8, TEXT);
        for (int i = grid.start(); i < grid.end(); i++) hits.slot(g, grid.slot(i), favorites.get(i), true, null);
        int footer = y + h - summaryHeight;
        String mode = state.getMode() == ViewerMode.WORKSPACE ? "Workspace" : "Pinned tree";
        g.text(mode, x + 4, footer + 2, w - 8, TEXT);
        if (summaryHeight == 15) return;
        CraftingTreePlan plan = overlayPlans.get(target, state.getBatchSize());
        hits.slot(g, new GuiRect(x + 4, footer + 13, SLOT, SLOT), target, false, null);
        g.text(g.name(target), x + 24, footer + 14, w - 28, TEXT);
        g.text(plan == null ? "Unavailable" : plan.getTotalCrafts() + " crafts", x + 24, footer + 24, w - 28, TEXT);
        long batch = state.getBatchSize();
        int toolsY = footer + 34;
        hits.button(g, new GuiRect(x + 4, toolsY, 13, 13), "-", false, batch > 1, () -> state.setBatchSize(batch - 1));
        hits.button(g, new GuiRect(x + 18, toolsY, 13, 13), "+", false, batch < Long.MAX_VALUE,
                () -> state.setBatchSize(batch + 1));
        if (w >= 82) {
            g.text("x" + batch, x + 33, toolsY + 3, w - 68, TEXT);
            hits.button(g, new GuiRect(x + w - 32, toolsY, 28, 13), "Clear", false, true, state::unpinTree);
        } else {
            g.text("x" + batch, x + 4, toolsY + 16, w - 34, TEXT);
            hits.button(g, new GuiRect(x + w - 30, toolsY + 14, 26, 13), "Clear", false, true, state::unpinTree);
        }
    }

    private void pagination(LegacyOverlayGraphics g, GuiRect box, LegacyOverlayGrid grid, Runnable back, Runnable next) {
        int x = box.getX(), y = box.getY() + 4, w = box.getWidth();
        hits.button(g, new GuiRect(x + 4, y, 12, 12), "<", false, grid.page() > 0, back);
        hits.button(g, new GuiRect(x + w - 16, y, 12, 12), ">", false, grid.page() + 1 < grid.pages(), next);
        g.center((grid.page() + 1) + "/" + grid.pages(), new GuiRect(x + 16, y, w - 32, 12), TEXT);
    }

    boolean click(GuiContainer current, int x, int y, int button) {
        if (screen != current) return false;
        if (modal != null) {
            handleHit(modal.hit(x, y), button);
            if (modal.isClosed()) modal = null;
            return true;
        }
        if (searchField != null) {
            if (inside(searchBounds, x, y)) {
                searchField.mouseClicked(x, y, button);
                return true;
            }
            searchField.setFocused(false);
        }
        if (handleHit(hits.at(x, y), button)) return true;
        if (inside(left, x, y) || inside(right, x, y)) return true;
        if (button == 0) {
            for (RecipeClickArea area : runtime.getPlatformServices().getRecipeClickAreas(current)) {
                if (area.contains(x, y)) {
                    modal = new LegacyRecipeModal(runtime, null, false, area.getCategoryIds(), modalPlans);
                    return true;
                }
            }
        }
        return false;
    }

    private boolean handleHit(LegacyOverlayHits.Hit hit, int button) {
        if (hit == null) return false;
        if (hit.action != null && button == 0) hit.action.run();
        if (hit.key != null && (button == 0 || button == 1)) open(hit.key, button == 1);
        return true;
    }

    boolean scroll(GuiContainer current, int x, int y, int wheel) {
        if (screen != current) return false;
        int direction = wheel > 0 ? -1 : 1;
        if (modal != null) modal.scroll(direction);
        else if (inside(left, x, y)) favoritePage = Math.max(0, favoritePage + direction);
        else if (inside(right, x, y)) indexPage = Math.max(0, indexPage + direction);
        else return false;
        return true;
    }

    boolean key(GuiContainer current, int mouseX, int mouseY, int key, char typed, boolean repeated) {
        if (screen != current) return false;
        if (key == Keyboard.KEY_ESCAPE) {
            if (modal != null) {
                modal = null;
                return true;
            }
            if (searchField != null && searchField.isFocused()) {
                searchField.setFocused(false);
                return true;
            }
            return false;
        }
        if (searchField != null && searchField.isFocused()) {
            searchField.textboxKeyTyped(typed, key);
            state.setSearchQuery(searchField.getText());
            return true;
        }
        if (key == Keyboard.KEY_BACK && !repeated) {
            ViewerState.RecipeVisit visit = state.back();
            if (visit == null) return modal != null;
            show(visit.getTarget(), visit.isUses());
            return true;
        }
        if (key == Keyboard.KEY_R || key == Keyboard.KEY_U || key == Keyboard.KEY_A) {
            LegacyOverlayHits.Hit hit = modal == null ? hits.at(mouseX, mouseY) : modal.hit(mouseX, mouseY);
            EntryKey entry = hit == null ? null : hit.key;
            if (entry == null && modal == null && !inside(left, mouseX, mouseY) && !inside(right, mouseX, mouseY)) {
                entry = runtime.getPlatformServices().ingredientUnderMouse(current, mouseX, mouseY);
            }
            if (entry != null) {
                if (!repeated) {
                    if (key == Keyboard.KEY_A) state.toggleFavorite(entry);
                    else open(entry, key == Keyboard.KEY_U);
                }
                return true;
            }
        }
        return modal != null;
    }

    private void open(EntryKey key, boolean uses) {
        state.pushHistory(key, uses);
        show(key, uses);
    }

    private void show(EntryKey key, boolean uses) {
        if (searchField != null) searchField.setFocused(false);
        modal = new LegacyRecipeModal(runtime, key, uses, Collections.emptyList(), modalPlans);
    }

    private static boolean inside(GuiRect box, int x, int y) { return box != null && box.contains(x, y); }

    private static GuiRect limitWidth(GuiRect box, boolean left) {
        int width = Math.min(150, box.getWidth());
        int x = left ? box.getX() + box.getWidth() - width : box.getX();
        return new GuiRect(x, box.getY(), width, box.getHeight());
    }
}
