package io.github.codeonigiri.urv.state;

import io.github.codeonigiri.urv.ir.EntryKey;

import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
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
    private final Map<EntryKey, String> defaultRecipes = new LinkedHashMap<>();
    private long defaultRecipeRevision;
    private long stateRevision;
    private EntryKey pinnedTarget;
    private long batchSize = 1;
    private ViewerMode mode = ViewerMode.EMI_LIKE;
    private boolean workspaceComparing;
    private double flowchartPanX;
    private double flowchartPanY;
    private double flowchartZoom = 1.0;

    public String getSearchQuery() { return searchQuery; }
    public void setSearchQuery(String query) { searchQuery = Objects.requireNonNull(query, "query"); }

    public List<EntryKey> getFavorites() { return Collections.unmodifiableList(new ArrayList<>(favorites)); }
    public boolean addFavorite(EntryKey key) { return recordChange(favorites.add(key.identityKey())); }
    public boolean removeFavorite(EntryKey key) { return recordChange(favorites.remove(key.identityKey())); }
    public boolean containsFavorite(EntryKey key) { return favorites.contains(key.identityKey()); }
    public boolean toggleFavorite(EntryKey key) { return !removeFavorite(key) && addFavorite(key); }

    public List<String> getComparisonRecipes() {
        return Collections.unmodifiableList(new ArrayList<>(comparisonRecipes));
    }

    public boolean pinComparisonRecipe(String recipeId) {
        return recordChange(comparisonRecipes.add(Objects.requireNonNull(recipeId, "recipeId")));
    }

    public boolean unpinComparisonRecipe(String recipeId) { return recordChange(comparisonRecipes.remove(recipeId)); }
    public boolean toggleComparisonRecipe(String recipeId) {
        return !unpinComparisonRecipe(recipeId) && pinComparisonRecipe(recipeId);
    }
    public boolean isComparisonRecipePinned(String recipeId) { return comparisonRecipes.contains(recipeId); }
    public void clearComparisonRecipes() {
        if (recordChange(!comparisonRecipes.isEmpty())) comparisonRecipes.clear();
    }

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

    public void clearHistory() {
        history.clear();
        historyPosition = -1;
    }

    public void setDefaultRecipe(EntryKey key, String recipeId) {
        String previous = recipeId == null ? defaultRecipes.remove(key.identityKey())
                : defaultRecipes.put(key.identityKey(), recipeId);
        if (recordChange(!Objects.equals(previous, recipeId))) defaultRecipeRevision++;
    }

    public String getDefaultRecipe(EntryKey key) { return defaultRecipes.get(key.identityKey()); }
    public Map<EntryKey, String> getDefaultRecipes() {
        return Collections.unmodifiableMap(new LinkedHashMap<>(defaultRecipes));
    }
    public long getDefaultRecipeRevision() { return defaultRecipeRevision; }

    public EntryKey getPinnedTarget() { return pinnedTarget; }
    public long getBatchSize() { return batchSize; }

    public void pinTree(EntryKey target, long batchSize) {
        EntryKey identity = target.identityKey();
        checkBatchSize(batchSize);
        if (recordChange(!identity.equals(pinnedTarget) || this.batchSize != batchSize)) {
            pinnedTarget = identity;
            this.batchSize = batchSize;
        }
    }

    public void unpinTree() {
        if (recordChange(pinnedTarget != null)) pinnedTarget = null;
    }

    public void setBatchSize(long batchSize) {
        checkBatchSize(batchSize);
        if (recordChange(this.batchSize != batchSize)) this.batchSize = batchSize;
    }

    private static void checkBatchSize(long batchSize) {
        if (batchSize <= 0) throw new IllegalArgumentException("batchSize must be positive");
    }

    public ViewerMode getMode() { return mode; }
    public void setMode(ViewerMode mode) {
        Objects.requireNonNull(mode, "mode");
        if (recordChange(this.mode != mode)) this.mode = mode;
    }

    public boolean isWorkspaceComparing() { return workspaceComparing; }
    public void setWorkspaceComparing(boolean workspaceComparing) {
        if (recordChange(this.workspaceComparing != workspaceComparing)) this.workspaceComparing = workspaceComparing;
    }

    public double getFlowchartPanX() { return flowchartPanX; }
    public double getFlowchartPanY() { return flowchartPanY; }
    public void setFlowchartPan(double x, double y) {
        if (!Double.isFinite(x) || !Double.isFinite(y)) throw new IllegalArgumentException("Pan must be finite");
        if (recordChange(Double.compare(flowchartPanX, x) != 0 || Double.compare(flowchartPanY, y) != 0)) {
            flowchartPanX = x;
            flowchartPanY = y;
        }
    }

    public double getFlowchartZoom() { return flowchartZoom; }
    public void setFlowchartZoom(double zoom) {
        if (!Double.isFinite(zoom) || zoom <= 0) throw new IllegalArgumentException("Zoom must be finite and positive");
        if (recordChange(Double.compare(flowchartZoom, zoom) != 0)) flowchartZoom = zoom;
    }

    public long getStateRevision() { return stateRevision; }

    public ViewerStateSnapshot snapshot() {
        return new ViewerStateSnapshot(favorites, pinnedTarget, batchSize, defaultRecipes, comparisonRecipes, mode,
                workspaceComparing, flowchartPanX, flowchartPanY, flowchartZoom);
    }

    public void restore(ViewerStateSnapshot snapshot) {
        ViewerStateSnapshot restored = snapshot == null ? ViewerStateSnapshot.empty() : snapshot;
        Set<EntryKey> nextFavorites = new LinkedHashSet<>();
        for (EntryKey key : restored.getFavorites()) nextFavorites.add(key.identityKey());
        Map<EntryKey, String> nextDefaults = new LinkedHashMap<>();
        restored.getDefaultRecipes().forEach((key, recipe) -> nextDefaults.put(key.identityKey(), recipe));
        Set<String> nextComparisons = new LinkedHashSet<>(restored.getComparisonRecipes());
        EntryKey target = restored.getPinnedTarget() == null ? null : restored.getPinnedTarget().identityKey();
        boolean defaultsChanged = !defaultRecipes.equals(nextDefaults);
        if (recordChange(defaultsChanged || !getFavorites().equals(new ArrayList<>(nextFavorites))
                || !getComparisonRecipes().equals(new ArrayList<>(nextComparisons))
                || !Objects.equals(pinnedTarget, target) || batchSize != restored.getBatchSize()
                || mode != restored.getMode() || workspaceComparing != restored.isWorkspaceComparing()
                || Double.compare(flowchartPanX, restored.getFlowchartPanX()) != 0
                || Double.compare(flowchartPanY, restored.getFlowchartPanY()) != 0
                || Double.compare(flowchartZoom, restored.getFlowchartZoom()) != 0)) {
            favorites.clear();
            favorites.addAll(nextFavorites);
            defaultRecipes.clear();
            defaultRecipes.putAll(nextDefaults);
            comparisonRecipes.clear();
            comparisonRecipes.addAll(nextComparisons);
            pinnedTarget = target;
            batchSize = restored.getBatchSize();
            mode = restored.getMode();
            workspaceComparing = restored.isWorkspaceComparing();
            flowchartPanX = restored.getFlowchartPanX();
            flowchartPanY = restored.getFlowchartPanY();
            flowchartZoom = restored.getFlowchartZoom();
            if (defaultsChanged) defaultRecipeRevision++;
        }
    }

    private boolean recordChange(boolean changed) {
        if (changed) stateRevision++;
        return changed;
    }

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
