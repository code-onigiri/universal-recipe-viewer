package io.github.codeonigiri.urv.state;

import io.github.codeonigiri.urv.ir.EntryKey;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

public final class ViewerState {
    private String searchQuery = "";
    private final Set<EntryKey> favorites = new LinkedHashSet<>();
    private final Set<String> comparisonRecipes = new LinkedHashSet<>();
    private final List<RecipeVisit> history = new ArrayList<>();
    private int historyPosition = -1;
    private final Map<EntryKey, String> defaultRecipes = new HashMap<>();
    private long defaultRecipeRevision;
    private EntryKey pinnedTarget;
    private long batchSize = 1;
    private ViewerMode mode = ViewerMode.EMI_LIKE;

    public String getSearchQuery() { return searchQuery; }
    public void setSearchQuery(String query) { searchQuery = Objects.requireNonNull(query, "query"); }

    public List<EntryKey> getFavorites() { return Collections.unmodifiableList(new ArrayList<>(favorites)); }
    public boolean addFavorite(EntryKey key) { return favorites.add(key.identityKey()); }
    public boolean removeFavorite(EntryKey key) { return favorites.remove(key.identityKey()); }
    public boolean containsFavorite(EntryKey key) { return favorites.contains(key.identityKey()); }
    public boolean toggleFavorite(EntryKey key) { return !removeFavorite(key) && addFavorite(key); }

    public List<String> getComparisonRecipes() {
        return Collections.unmodifiableList(new ArrayList<>(comparisonRecipes));
    }

    public boolean pinComparisonRecipe(String recipeId) {
        return comparisonRecipes.add(Objects.requireNonNull(recipeId, "recipeId"));
    }

    public boolean unpinComparisonRecipe(String recipeId) { return comparisonRecipes.remove(recipeId); }
    public boolean toggleComparisonRecipe(String recipeId) {
        return !unpinComparisonRecipe(recipeId) && pinComparisonRecipe(recipeId);
    }
    public boolean isComparisonRecipePinned(String recipeId) { return comparisonRecipes.contains(recipeId); }
    public void clearComparisonRecipes() { comparisonRecipes.clear(); }

    public RecipeVisit pushHistory(EntryKey key, boolean uses) {
        RecipeVisit current = getCurrentVisit();
        EntryKey identity = key.identityKey();
        if (current != null && current.target.equals(identity) && current.uses == uses) return current;
        history.subList(historyPosition + 1, history.size()).clear();
        RecipeVisit visit = new RecipeVisit(identity, uses);
        history.add(visit);
        historyPosition = history.size() - 1;
        return visit;
    }

    public RecipeVisit getCurrentVisit() {
        return historyPosition < 0 ? null : history.get(historyPosition);
    }

    public RecipeVisit back() {
        if (historyPosition <= 0) return null;
        return history.get(--historyPosition);
    }

    public RecipeVisit forward() {
        if (historyPosition + 1 >= history.size()) return null;
        return history.get(++historyPosition);
    }

    public void setDefaultRecipe(EntryKey key, String recipeId) {
        String previous = recipeId == null ? defaultRecipes.remove(key.identityKey())
                : defaultRecipes.put(key.identityKey(), recipeId);
        if (!Objects.equals(previous, recipeId)) defaultRecipeRevision++;
    }

    public String getDefaultRecipe(EntryKey key) { return defaultRecipes.get(key.identityKey()); }
    public long getDefaultRecipeRevision() { return defaultRecipeRevision; }

    public EntryKey getPinnedTarget() { return pinnedTarget; }
    public long getBatchSize() { return batchSize; }

    public void pinTree(EntryKey target, long batchSize) {
        setBatchSize(batchSize);
        pinnedTarget = target.identityKey();
    }

    public void unpinTree() { pinnedTarget = null; }

    public void setBatchSize(long batchSize) {
        if (batchSize <= 0) throw new IllegalArgumentException("batchSize must be positive");
        this.batchSize = batchSize;
    }

    public ViewerMode getMode() { return mode; }
    public void setMode(ViewerMode mode) { this.mode = Objects.requireNonNull(mode, "mode"); }

    public static final class RecipeVisit {
        private final EntryKey target;
        private final boolean uses;

        private RecipeVisit(EntryKey target, boolean uses) {
            this.target = target;
            this.uses = uses;
        }

        public EntryKey getTarget() { return target; }
        public boolean isUses() { return uses; }
    }
}
