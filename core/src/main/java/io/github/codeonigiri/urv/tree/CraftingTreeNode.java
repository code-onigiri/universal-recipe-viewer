package io.github.codeonigiri.urv.tree;

import io.github.codeonigiri.urv.ir.EntryKey;
import io.github.codeonigiri.urv.ir.RecipeRecord;

import java.util.Collections;
import java.util.List;
import java.util.Map;

public final class CraftingTreeNode {
    private final EntryKey target;
    private final long neededAmount;
    private final RecipeRecord recipe;
    private final long craftCount;
    private final List<CraftingTreeNode> children;
    private final boolean cycleDetected;
    private final Map<EntryKey, Long> surplusOutputs;
    private final Map<EntryKey, Double> expectedByproducts;
    private final boolean probabilistic;
    private final double expectedOutputPerCraft;
    private final double expectedOutputChance;

    CraftingTreeNode(EntryKey target, long neededAmount, RecipeRecord recipe, long craftCount,
                     List<CraftingTreeNode> children, boolean cycleDetected, Map<EntryKey, Long> surplusOutputs,
                     Map<EntryKey, Double> expectedByproducts, boolean probabilistic,
                     double expectedOutputPerCraft, double expectedOutputChance) {
        this.target = target;
        this.neededAmount = neededAmount;
        this.recipe = recipe;
        this.craftCount = craftCount;
        this.children = Collections.unmodifiableList(children);
        this.cycleDetected = cycleDetected;
        this.surplusOutputs = Collections.unmodifiableMap(surplusOutputs);
        this.expectedByproducts = Collections.unmodifiableMap(expectedByproducts);
        this.probabilistic = probabilistic;
        this.expectedOutputPerCraft = expectedOutputPerCraft;
        this.expectedOutputChance = expectedOutputChance;
    }

    public EntryKey getTarget() { return target; }
    public long getNeededAmount() { return neededAmount; }
    public RecipeRecord getRecipe() { return recipe; }
    public long getCraftCount() { return craftCount; }
    public List<CraftingTreeNode> getChildren() { return children; }
    public boolean isCycleDetected() { return cycleDetected; }
    public Map<EntryKey, Long> getSurplusOutputs() { return surplusOutputs; }
    public Map<EntryKey, Double> getExpectedByproducts() { return expectedByproducts; }
    public boolean isProbabilistic() { return probabilistic; }
    public double getExpectedOutputPerCraft() { return expectedOutputPerCraft; }

    /** Yield-weighted chance for matching outputs, not the probability of meeting the batch target. */
    public double getExpectedOutputChance() { return expectedOutputChance; }
}
