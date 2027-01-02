package io.github.codeonigiri.urv.tree;

import io.github.codeonigiri.urv.dedup.SourcePriority;
import io.github.codeonigiri.urv.index.RecipeIndex;
import io.github.codeonigiri.urv.ir.EntryKey;
import io.github.codeonigiri.urv.ir.IngredientNode;
import io.github.codeonigiri.urv.ir.RecipeRecord;
import io.github.codeonigiri.urv.state.ViewerState;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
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
        EntryKey identity = target.identityKey();
        CraftingTreeNode root = expand(identity, amount, new LinkedHashSet<>(), totals);
        if (root.getRecipe() == null) add(totals.consumed, identity, amount);
        return new CraftingTreePlan(root, totals.raw, totals.surplus, totals.crafts, totals.expectedByproducts,
                totals.reused, totals.cycles, totals.produced, totals.consumed, totals.chanceProduced);
    }

    private CraftingTreeNode expand(EntryKey target, long amount, Set<EntryKey> path, Accumulator totals) {
        if (!path.add(target)) {
            List<EntryKey> cycle = new ArrayList<>(path);
            cycle = new ArrayList<>(cycle.subList(cycle.indexOf(target), cycle.size()));
            cycle.add(target);
            totals.cycles.add(Collections.unmodifiableList(cycle));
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
                if (!recipe.supportsCraftingTree() || recipe.getInputs().isEmpty()) continue;
                if (outputYield(recipe, target, false).expected.signum() > 0) {
                    exactCandidates.add(recipe);
                } else if (outputYield(recipe, target, true).expected.signum() > 0) {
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
                CraftingTreeNode node = craft(target, amount, recipe, path, trial);
                if (trial.cycles.size() == totals.cycles.size()) {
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
        OutputYield yield = outputYield(recipe, target, false);
        boolean baseMatch = yield.expected.signum() == 0;
        if (baseMatch) yield = outputYield(recipe, target, true);
        long crafts = BigDecimal.valueOf(amount).divide(yield.expected, 0, RoundingMode.CEILING).longValueExact();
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
            add(totals.consumed, key, needed);
            long remaining = totals.useSurplus(key, needed);
            if (remaining > 0) children.add(expand(key, remaining, path, totals));
        });

        Map<EntryKey, Long> surplus = new LinkedHashMap<>();
        Map<EntryKey, Double> expectedByproducts = new LinkedHashMap<>();
        long remaining = amount;
        for (EntryKey output : recipe.getOutputs()) {
            if (output.getAmount() > 0 && output.getChance() >= 1) {
                long produced = Math.multiplyExact(output.getAmount(), crafts);
                add(totals.produced, output.identityKey(), produced);
                if (remaining > 0 && matchesOutput(output, target, baseMatch)) {
                    long consumed = Math.min(remaining, produced);
                    produced -= consumed;
                    remaining -= consumed;
                }
                if (produced > 0) add(surplus, output.identityKey(), produced);
            }
        }
        BigDecimal expectedNeeded = BigDecimal.valueOf(remaining);
        for (EntryKey output : recipe.getOutputs()) {
            if (output.getAmount() <= 0 || !(output.getChance() > 0 && output.getChance() < 1)) continue;
            BigDecimal expected = expectedAmount(output).multiply(BigDecimal.valueOf(crafts));
            totals.chanceProduced.merge(output.identityKey(), expected.doubleValue(), Double::sum);
            if (expectedNeeded.signum() > 0 && matchesOutput(output, target, baseMatch)) {
                BigDecimal allocated = expected.min(expectedNeeded);
                expected = expected.subtract(allocated);
                expectedNeeded = expectedNeeded.subtract(allocated);
            }
            if (expected.signum() > 0) {
                expectedByproducts.merge(output.identityKey(), expected.doubleValue(), Double::sum);
            }
        }
        surplus.forEach((key, extra) -> add(totals.surplus, key, extra));
        expectedByproducts.forEach((key, extra) -> totals.expectedByproducts.merge(key, extra, Double::sum));
        return new CraftingTreeNode(target, amount, recipe, crafts, children, false, surplus, expectedByproducts,
                yield.probabilistic, yield.expected.doubleValue(), yield.expected.doubleValue() / yield.nominal.doubleValue());
    }

    private static OutputYield outputYield(RecipeRecord recipe, EntryKey target, boolean baseMatch) {
        OutputYield yield = new OutputYield();
        for (EntryKey output : recipe.getOutputs()) {
            if (output.getAmount() > 0 && output.getChance() > 0 && matchesOutput(output, target, baseMatch)) {
                yield.expected = yield.expected.add(expectedAmount(output));
                yield.nominal = yield.nominal.add(BigDecimal.valueOf(output.getAmount()));
                yield.probabilistic |= output.getChance() < 1;
            }
        }
        return yield;
    }

    private static BigDecimal expectedAmount(EntryKey output) {
        return BigDecimal.valueOf(output.getAmount()).multiply(BigDecimal.valueOf(Math.min(1, output.getChance())));
    }

    private static final class OutputYield {
        private BigDecimal expected = BigDecimal.ZERO;
        private BigDecimal nominal = BigDecimal.ZERO;
        private boolean probabilistic;
    }

    private static boolean matchesOutput(EntryKey output, EntryKey target, boolean baseMatch) {
        return baseMatch ? target.baseIdentityKey().equals(output.baseIdentityKey()) : target.equals(output.identityKey());
    }

    private static CraftingTreeNode leaf(EntryKey target, long amount, boolean cycle) {
        return new CraftingTreeNode(target, amount, null, 0, Collections.emptyList(), cycle, Collections.emptyMap(),
                Collections.emptyMap(), false, 0, 0);
    }

    private static void add(Map<EntryKey, Long> amounts, EntryKey key, long amount) {
        amounts.merge(key, amount, Math::addExact);
    }

    private static final class Accumulator {
        private final Map<EntryKey, Long> raw = new LinkedHashMap<>();
        private final Map<EntryKey, Long> surplus = new LinkedHashMap<>();
        private final Map<EntryKey, Long> reused = new LinkedHashMap<>();
        private final Map<EntryKey, Long> produced = new LinkedHashMap<>();
        private final Map<EntryKey, Long> consumed = new LinkedHashMap<>();
        private final Map<EntryKey, Double> expectedByproducts = new LinkedHashMap<>();
        private final Map<EntryKey, Double> chanceProduced = new LinkedHashMap<>();
        private final List<List<EntryKey>> cycles = new ArrayList<>();
        private long crafts;

        private long useSurplus(EntryKey key, long needed) {
            long available = surplus.getOrDefault(key, 0L);
            if (available <= needed) surplus.remove(key);
            else surplus.put(key, available - needed);
            long used = Math.min(needed, available);
            if (used > 0) add(reused, key, used);
            return needed - used;
        }

        private void include(Accumulator other) {
            raw.clear();
            raw.putAll(other.raw);
            surplus.clear();
            surplus.putAll(other.surplus);
            reused.clear();
            reused.putAll(other.reused);
            produced.clear();
            produced.putAll(other.produced);
            consumed.clear();
            consumed.putAll(other.consumed);
            expectedByproducts.clear();
            expectedByproducts.putAll(other.expectedByproducts);
            chanceProduced.clear();
            chanceProduced.putAll(other.chanceProduced);
            cycles.clear();
            cycles.addAll(other.cycles);
            crafts = other.crafts;
        }
    }
}
