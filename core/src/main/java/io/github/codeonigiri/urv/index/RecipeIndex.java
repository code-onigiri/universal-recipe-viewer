package io.github.codeonigiri.urv.index;

import io.github.codeonigiri.urv.ir.EntryKey;
import io.github.codeonigiri.urv.ir.IngredientNode;
import io.github.codeonigiri.urv.ir.RecipeRecord;

import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

public final class RecipeIndex {
    private final Map<EntryKey, List<RecipeRecord>> outputs = new LinkedHashMap<>();
    private final Map<EntryKey, List<RecipeRecord>> inputs = new LinkedHashMap<>();
    private final Map<EntryKey, List<RecipeRecord>> catalysts = new LinkedHashMap<>();
    private final Map<String, List<RecipeRecord>> categories = new LinkedHashMap<>();

    public RecipeIndex(Collection<RecipeRecord> recipes) {
        for (RecipeRecord recipe : recipes) {
            Set<EntryKey> alternatives = new LinkedHashSet<>();
            for (IngredientNode input : recipe.getInputs()) alternatives.addAll(identities(input.getAlternatives()));
            for (EntryKey key : alternatives) add(inputs, key, recipe);
            for (EntryKey key : identities(recipe.getOutputs())) add(outputs, key, recipe);
            for (EntryKey key : identities(recipe.getCatalysts())) add(catalysts, key, recipe);
            add(categories, recipe.getCategoryId(), recipe);
        }
    }

    private static Set<EntryKey> identities(List<EntryKey> keys) {
        Set<EntryKey> identities = new LinkedHashSet<>();
        for (EntryKey key : keys) identities.add(key.identityKey());
        return identities;
    }

    private static <K> void add(Map<K, List<RecipeRecord>> index, K key, RecipeRecord recipe) {
        index.computeIfAbsent(key, ignored -> new ArrayList<>()).add(recipe);
    }

    private static <K> List<RecipeRecord> lookup(Map<K, List<RecipeRecord>> index, K key) {
        List<RecipeRecord> recipes = index.get(key);
        return recipes == null ? Collections.emptyList() : Collections.unmodifiableList(recipes);
    }

    public List<RecipeRecord> getRecipesForOutput(EntryKey key) {
        return lookupWithBase(outputs, key);
    }

    public List<RecipeRecord> getUsesForInput(EntryKey key) {
        return lookupWithBase(inputs, key);
    }

    private static List<RecipeRecord> lookupWithBase(Map<EntryKey, List<RecipeRecord>> index, EntryKey key) {
        List<RecipeRecord> exact = lookup(index, key.identityKey());
        if (key.getCanonicalTagHash() == null) return exact;
        List<RecipeRecord> base = lookup(index, new EntryKey(key.getType(), key.getId(), null, 1, 1));
        if (exact.isEmpty()) return base;
        if (base.isEmpty()) return exact;
        Set<RecipeRecord> merged = new LinkedHashSet<>(exact);
        merged.addAll(base);
        return Collections.unmodifiableList(new ArrayList<>(merged));
    }

    public List<RecipeRecord> getRecipesForCatalyst(EntryKey key) {
        return lookup(catalysts, key.identityKey());
    }

    public Set<String> getCategoryIds() {
        return Collections.unmodifiableSet(categories.keySet());
    }

    public List<RecipeRecord> getRecipesByCategory(String categoryId) {
        return lookup(categories, categoryId);
    }
}
