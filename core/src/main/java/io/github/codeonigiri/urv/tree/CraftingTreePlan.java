package io.github.codeonigiri.urv.tree;

import io.github.codeonigiri.urv.ir.EntryKey;

import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class CraftingTreePlan {
    private final CraftingTreeNode root;
    private final Map<EntryKey, Long> rawIngredients;
    private final Map<EntryKey, Long> surplusByproducts;
    private final long totalCrafts;
    private final Map<EntryKey, Double> expectedByproducts;
    private final Map<EntryKey, Long> reusedSurplus;
    private final List<List<EntryKey>> detectedCycles;
    private final Map<EntryKey, Long> totalProduced;
    private final Map<EntryKey, Long> totalConsumed;
    private final Map<EntryKey, Long> netBalance;
    private final Map<EntryKey, Double> expectedChanceProduction;

    CraftingTreePlan(CraftingTreeNode root, Map<EntryKey, Long> rawIngredients,
                     Map<EntryKey, Long> surplusByproducts, long totalCrafts, Map<EntryKey, Double> expectedByproducts,
                     Map<EntryKey, Long> reusedSurplus, List<List<EntryKey>> detectedCycles,
                     Map<EntryKey, Long> totalProduced, Map<EntryKey, Long> totalConsumed,
                     Map<EntryKey, Double> expectedChanceProduction) {
        this.root = root;
        this.rawIngredients = Collections.unmodifiableMap(rawIngredients);
        this.surplusByproducts = Collections.unmodifiableMap(surplusByproducts);
        this.totalCrafts = totalCrafts;
        this.expectedByproducts = Collections.unmodifiableMap(expectedByproducts);
        this.reusedSurplus = Collections.unmodifiableMap(reusedSurplus);
        this.detectedCycles = Collections.unmodifiableList(detectedCycles);
        this.totalProduced = Collections.unmodifiableMap(totalProduced);
        this.totalConsumed = Collections.unmodifiableMap(totalConsumed);
        this.expectedChanceProduction = Collections.unmodifiableMap(expectedChanceProduction);
        Map<EntryKey, Long> balance = new LinkedHashMap<>(totalProduced);
        totalConsumed.forEach((key, amount) -> balance.merge(key, -amount, Math::addExact));
        this.netBalance = Collections.unmodifiableMap(balance);
    }

    public CraftingTreeNode getRoot() { return root; }
    public Map<EntryKey, Long> getRawIngredients() { return rawIngredients; }
    public Map<EntryKey, Long> getSurplusByproducts() { return surplusByproducts; }
    public long getTotalCrafts() { return totalCrafts; }
    public Map<EntryKey, Double> getExpectedByproducts() { return expectedByproducts; }
    public Map<EntryKey, Long> getReusedSurplus() { return reusedSurplus; }

    /** Each path is closed: its final entry repeats the first one. */
    public List<List<EntryKey>> getDetectedCycles() { return detectedCycles; }
    public boolean hasCycles() { return !detectedCycles.isEmpty(); }
    public Map<EntryKey, Long> getTotalProduced() { return totalProduced; }
    public Map<EntryKey, Long> getTotalConsumed() { return totalConsumed; }

    /** Guaranteed production minus demand, including the final output and excluding chance yields. */
    public Map<EntryKey, Long> getNetBalance() { return netBalance; }

    /** Expected production from chance outputs, including yield allocated to the requested target. */
    public Map<EntryKey, Double> getExpectedChanceProduction() { return expectedChanceProduction; }
}
