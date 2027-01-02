package io.github.codeonigiri.urv.state;

import io.github.codeonigiri.urv.ir.EntryKey;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;

public final class ViewerStateSnapshot {
    private static final ViewerStateSnapshot EMPTY = new ViewerStateSnapshot(Collections.emptyList(), null, 1,
            Collections.emptyMap(), Collections.emptyList(), ViewerMode.EMI_LIKE, false, 0, 0, 1);

    private final List<EntryKey> favorites;
    private final EntryKey pinnedTarget;
    private final long batchSize;
    private final Map<EntryKey, String> defaultRecipes;
    private final List<String> comparisonRecipes;
    private final ViewerMode mode;
    private final boolean workspaceComparing;
    private final double flowchartPanX;
    private final double flowchartPanY;
    private final double flowchartZoom;

    public ViewerStateSnapshot(Collection<EntryKey> favorites, EntryKey pinnedTarget, long batchSize,
                               Map<EntryKey, String> defaultRecipes, Collection<String> comparisonRecipes,
                               ViewerMode mode, boolean workspaceComparing,
                               double flowchartPanX, double flowchartPanY, double flowchartZoom) {
        this.favorites = immutableList(favorites);
        this.pinnedTarget = pinnedTarget;
        if (batchSize <= 0) throw new IllegalArgumentException("batchSize must be positive");
        this.batchSize = batchSize;
        Map<EntryKey, String> defaults = new LinkedHashMap<>(defaultRecipes);
        defaults.forEach((key, recipe) -> {
            Objects.requireNonNull(key, "default recipe entry");
            Objects.requireNonNull(recipe, "default recipe ID");
        });
        this.defaultRecipes = Collections.unmodifiableMap(defaults);
        this.comparisonRecipes = immutableList(comparisonRecipes);
        this.mode = Objects.requireNonNull(mode, "mode");
        this.workspaceComparing = workspaceComparing;
        if (!Double.isFinite(flowchartPanX) || !Double.isFinite(flowchartPanY)
                || !Double.isFinite(flowchartZoom) || flowchartZoom <= 0) {
            throw new IllegalArgumentException("Invalid flowchart viewport");
        }
        this.flowchartPanX = flowchartPanX;
        this.flowchartPanY = flowchartPanY;
        this.flowchartZoom = flowchartZoom;
    }

    public static ViewerStateSnapshot empty() { return EMPTY; }
    public List<EntryKey> getFavorites() { return favorites; }
    public EntryKey getPinnedTarget() { return pinnedTarget; }
    public long getBatchSize() { return batchSize; }
    public Map<EntryKey, String> getDefaultRecipes() { return defaultRecipes; }
    public List<String> getComparisonRecipes() { return comparisonRecipes; }
    public ViewerMode getMode() { return mode; }
    public boolean isWorkspaceComparing() { return workspaceComparing; }
    public double getFlowchartPanX() { return flowchartPanX; }
    public double getFlowchartPanY() { return flowchartPanY; }
    public double getFlowchartZoom() { return flowchartZoom; }

    private static <T> List<T> immutableList(Collection<T> values) {
        List<T> copy = new ArrayList<>(values);
        for (T value : copy) Objects.requireNonNull(value, "value");
        return Collections.unmodifiableList(copy);
    }
}
