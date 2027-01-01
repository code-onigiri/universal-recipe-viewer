package io.github.codeonigiri.urv.tree;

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
import java.util.Set;

public final class CraftingTreePlanner {
    private final RecipeIndex index;
    private final ViewerState state;

    public CraftingTreePlanner(RecipeIndex index, ViewerState state) {
        this.index = index;
        this.state = state;
    }

    public CraftingTreePlan plan(EntryKey target, long amount) {
        if (amount <= 0) throw new IllegalArgumentException("amount must be positive");
        Accumulator totals = new Accumulator();
        CraftingTreeNode root = expand(target.identityKey(), amount, new HashSet<>(), totals);
        return new CraftingTreePlan(root, totals.raw, totals.surplus, totals.crafts);
    }

    private CraftingTreeNode expand(EntryKey target, long amount, Set<EntryKey> path, Accumulator totals) {
        if (!path.add(target)) return leaf(target, amount, true);
        try {
            RecipeRecord recipe = select(target);
            if (recipe == null) {
                add(totals.raw, target, amount);
                return leaf(target, amount, false);
            }
            long outputAmount = outputAmount(recipe, target);
            long crafts = 1 + (amount - 1) / outputAmount;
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
            inputs.forEach((key, needed) -> children.add(expand(key, needed, path, totals)));

            Map<EntryKey, Long> surplus = new LinkedHashMap<>();
            for (EntryKey output : recipe.getOutputs()) {
                if (output.getAmount() > 0 && output.getChance() >= 1) {
                    add(surplus, output.identityKey(), Math.multiplyExact(output.getAmount(), crafts));
                }
            }
            if (surplus.get(target) == amount) surplus.remove(target);
            else surplus.computeIfPresent(target, (key, produced) -> produced - amount);
            surplus.forEach((key, extra) -> add(totals.surplus, key, extra));
            return new CraftingTreeNode(target, amount, recipe, crafts, children, false, surplus);
        } finally {
            path.remove(target);
        }
    }

    private RecipeRecord select(EntryKey target) {
        String override = state.getDefaultRecipe(target);
        RecipeRecord fallback = null;
        for (RecipeRecord recipe : index.getRecipesForOutput(target)) {
            if (outputAmount(recipe, target) <= 0) continue;
            if (override != null && override.equals(recipe.getRecipeId())) return recipe;
            if (fallback == null) fallback = recipe;
        }
        return fallback;
    }

    private static long outputAmount(RecipeRecord recipe, EntryKey target) {
        long total = 0;
        for (EntryKey output : recipe.getOutputs()) {
            if (output.getAmount() > 0 && output.getChance() >= 1 && target.equals(output.identityKey())) {
                total = Math.addExact(total, output.getAmount());
            }
        }
        return total;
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
    }
}
