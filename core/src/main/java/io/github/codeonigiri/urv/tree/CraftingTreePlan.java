package io.github.codeonigiri.urv.tree;

import io.github.codeonigiri.urv.ir.EntryKey;

import java.util.Collections;
import java.util.Map;

public final class CraftingTreePlan {
    private final CraftingTreeNode root;
    private final Map<EntryKey, Long> rawIngredients;
    private final Map<EntryKey, Long> surplusByproducts;
    private final long totalCrafts;

    CraftingTreePlan(CraftingTreeNode root, Map<EntryKey, Long> rawIngredients,
                     Map<EntryKey, Long> surplusByproducts, long totalCrafts) {
        this.root = root;
        this.rawIngredients = Collections.unmodifiableMap(rawIngredients);
        this.surplusByproducts = Collections.unmodifiableMap(surplusByproducts);
        this.totalCrafts = totalCrafts;
    }

    public CraftingTreeNode getRoot() { return root; }
    public Map<EntryKey, Long> getRawIngredients() { return rawIngredients; }
    public Map<EntryKey, Long> getSurplusByproducts() { return surplusByproducts; }
    public long getTotalCrafts() { return totalCrafts; }
}
