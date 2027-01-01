package io.github.codeonigiri.urv.tree;

import io.github.codeonigiri.urv.dedup.SourcePriority;
import io.github.codeonigiri.urv.index.RecipeIndex;
import io.github.codeonigiri.urv.ir.EntryKey;
import io.github.codeonigiri.urv.ir.IngredientNode;
import io.github.codeonigiri.urv.ir.RecipeRecord;
import io.github.codeonigiri.urv.state.ViewerState;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

public final class CraftingTreePlanner {
    private final RecipeIndex index;
    private final ViewerState state;
    private final SourcePriority priority;

    public CraftingTreePlanner(RecipeIndex index, ViewerState state) {
        this(index, state, SourcePriority.DEFAULT);
    }

    public CraftingTreePlanner(RecipeIndex index, ViewerState state, SourcePriority priority) {
        this.index = index;
        this.state = state;
        this.priority = Objects.requireNonNull(priority, "priority");
    }

    public CraftingTreePlan plan(EntryKey target, long amount) {
        if (amount <= 0) throw new IllegalArgumentException("amount must be positive");
        Accumulator totals = new Accumulator();
        CraftingTreeNode root = expand(target.identityKey(), amount, new HashSet<>(), totals);
        return new CraftingTreePlan(root, totals.raw, totals.surplus, totals.crafts);
    }

    private CraftingTreeNode expand(EntryKey target, long amount, Set<EntryKey> path, Accumulator totals) {
        if (!path.add(target)) {
            totals.cycle = true;
            return leaf(target, amount, true);
        }
        try {
            String override = state.getDefaultRecipe(target);
            if (override == null && target.getCanonicalTagHash() != null) {
                override = state.getDefaultRecipe(target.baseIdentityKey());
            }
            List<RecipeRecord> exactCandidates = new ArrayList<>();
            List<RecipeRecord> baseCandidates = new ArrayList<>();
            for (RecipeRecord recipe : index.getRecipesForOutput(target)) {
                if (recipe.getInputs().isEmpty()) continue;
                if (outputAmount(recipe, target, false) > 0) {
                    exactCandidates.add(recipe);
                } else if (target.getCanonicalTagHash() != null && outputAmount(recipe, target, true) > 0) {
                    baseCandidates.add(recipe);
                }
            }
            exactCandidates.sort(priority::compare);
            baseCandidates.sort(priority::compare);
            List<RecipeRecord> candidates = exactCandidates;
            candidates.addAll(baseCandidates);
            if (candidates.isEmpty()) {
                add(totals.raw, target, amount);
                return leaf(target, amount, false);
            }
            if (override != null) {
                for (RecipeRecord recipe : candidates) {
                    if (override.equals(recipe.getRecipeId())) return craft(target, amount, recipe, path, totals);
                }
            }
            if (candidates.size() == 1) return craft(target, amount, candidates.get(0), path, totals);

            CraftingTreeNode fallback = null;
            Accumulator fallbackTotals = null;
            for (RecipeRecord recipe : candidates) {
                Accumulator trial = new Accumulator();
                trial.include(totals);
                trial.cycle = false;
                CraftingTreeNode node = craft(target, amount, recipe, path, trial);
                if (!trial.cycle) {
                    totals.include(trial);
                    return node;
                }
                if (fallback == null) {
                    fallback = node;
                    fallbackTotals = trial;
                }
            }
            totals.include(fallbackTotals);
            return fallback;
        } finally {
            path.remove(target);
        }
    }

    private CraftingTreeNode craft(EntryKey target, long amount, RecipeRecord recipe,
                                   Set<EntryKey> path, Accumulator totals) {
        long exactAmount = outputAmount(recipe, target, false);
        boolean baseMatch = exactAmount == 0;
        long outputPerCraft = baseMatch ? outputAmount(recipe, target, true) : exactAmount;
        long crafts = 1 + (amount - 1) / outputPerCraft;
        totals.crafts = Math.addExact(totals.crafts, crafts);

        Map<EntryKey, Long> inputs = new LinkedHashMap<>();
        for (IngredientNode input : recipe.getInputs()) {
            for (EntryKey alternative : input.getAlternatives()) {
                if (alternative.getAmount() > 0) {
                    add(inputs, alternative.identityKey(), Math.multiplyExact(alternative.getAmount(), crafts));
                    break;
                }
            }
        }
        List<CraftingTreeNode> children = new ArrayList<>();
        inputs.forEach((key, needed) -> {
            long remaining = totals.useSurplus(key, needed);
            if (remaining > 0) children.add(expand(key, remaining, path, totals));
        });

        Map<EntryKey, Long> surplus = new LinkedHashMap<>();
        long remaining = amount;
        for (EntryKey output : recipe.getOutputs()) {
            if (output.getAmount() > 0 && output.getChance() >= 1) {
                long produced = Math.multiplyExact(output.getAmount(), crafts);
                if (remaining > 0 && matchesOutput(output, target, baseMatch)) {
                    long consumed = Math.min(remaining, produced);
                    produced -= consumed;
                    remaining -= consumed;
                }
                if (produced > 0) add(surplus, output.identityKey(), produced);
            }
        }
        surplus.forEach((key, extra) -> add(totals.surplus, key, extra));
        return new CraftingTreeNode(target, amount, recipe, crafts, children, false, surplus);
    }

    private static long outputAmount(RecipeRecord recipe, EntryKey target, boolean baseMatch) {
        long total = 0;
        for (EntryKey output : recipe.getOutputs()) {
            if (output.getAmount() > 0 && output.getChance() >= 1 && matchesOutput(output, target, baseMatch)) {
                total = Math.addExact(total, output.getAmount());
            }
        }
        return total;
    }

    private static boolean matchesOutput(EntryKey output, EntryKey target, boolean baseMatch) {
        return baseMatch ? target.baseIdentityKey().equals(output.baseIdentityKey()) : target.equals(output.identityKey());
    }

    private static CraftingTreeNode leaf(EntryKey target, long amount, boolean cycle) {
        return new CraftingTreeNode(target, amount, null, 0, Collections.emptyList(), cycle, Collections.emptyMap());
    }

    private static void add(Map<EntryKey, Long> amounts, EntryKey key, long amount) {
        amounts.merge(key, amount, Math::addExact);
    }

    private static final class Accumulator {
        private final Map<EntryKey, Long> raw = new LinkedHashMap<>();
        private final Map<EntryKey, Long> surplus = new LinkedHashMap<>();
        private long crafts;
        private boolean cycle;

        private long useSurplus(EntryKey key, long needed) {
            long available = surplus.getOrDefault(key, 0L);
            if (available <= needed) surplus.remove(key);
            else surplus.put(key, available - needed);
            return needed - Math.min(needed, available);
        }

        private void include(Accumulator other) {
            raw.clear();
            raw.putAll(other.raw);
            surplus.clear();
            surplus.putAll(other.surplus);
            crafts = other.crafts;
            cycle |= other.cycle;
        }
    }
}
