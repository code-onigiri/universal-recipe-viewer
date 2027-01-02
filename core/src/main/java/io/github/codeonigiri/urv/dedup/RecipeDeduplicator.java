package io.github.codeonigiri.urv.dedup;

import io.github.codeonigiri.urv.ir.EntryKey;
import io.github.codeonigiri.urv.ir.IngredientNode;
import io.github.codeonigiri.urv.ir.RecipeRecord;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

public final class RecipeDeduplicator {
    private static final Comparator<EntryKey> ENTRY_ORDER = Comparator.comparing(EntryKey::getType)
            .thenComparing(EntryKey::getDomain)
            .thenComparing(EntryKey::getUnit)
            .thenComparing(EntryKey::getId)
            .thenComparing(EntryKey::getCanonicalTagHash, Comparator.nullsFirst(Comparator.naturalOrder()))
            .thenComparingLong(EntryKey::getAmount);

    private final SourcePriority priority;

    public RecipeDeduplicator() {
        this(SourcePriority.DEFAULT);
    }

    public RecipeDeduplicator(SourcePriority priority) {
        this.priority = Objects.requireNonNull(priority, "priority");
    }

    public List<RecipeRecord> deduplicate(Iterable<RecipeRecord> records) {
        Map<Object, List<RecipeRecord>> groups = new LinkedHashMap<>();
        for (RecipeRecord record : records) {
            String id = record.getRecipeId();
            Object key = id == null || id.isEmpty() ? new StructuralKey(record) : id;
            groups.computeIfAbsent(key, ignored -> new ArrayList<>()).add(record);
        }
        List<RecipeRecord> deduplicated = new ArrayList<>(groups.size());
        for (Map.Entry<Object, List<RecipeRecord>> entry : groups.entrySet()) {
            List<RecipeRecord> group = entry.getValue();
            group.sort(priority::compare);
            if (entry.getKey() instanceof String && group.size() > 1) {
                mergeIdentified(group, deduplicated);
            } else {
                deduplicated.add(merge(group));
            }
        }
        return deduplicated;
    }

    private static void mergeIdentified(List<RecipeRecord> records, List<RecipeRecord> result) {
        Map<RecipeRecord.Source, Map<StructuralKey, List<RecipeRecord>>> sources = new LinkedHashMap<>();
        for (RecipeRecord record : records) {
            sources.computeIfAbsent(record.getSource(), ignored -> new LinkedHashMap<>())
                    .computeIfAbsent(new StructuralKey(record), ignored -> new ArrayList<>()).add(record);
        }
        List<List<RecipeRecord>> groups = new ArrayList<>();
        List<StructuralKey> keys = new ArrayList<>();
        for (Map<StructuralKey, List<RecipeRecord>> variants : sources.values()) {
            Set<Integer> assigned = new HashSet<>();
            for (Iterator<Map.Entry<StructuralKey, List<RecipeRecord>>> iterator = variants.entrySet().iterator();
                 iterator.hasNext();) {
                Map.Entry<StructuralKey, List<RecipeRecord>> variant = iterator.next();
                for (int i = 0; i < keys.size(); i++) {
                    if (variant.getKey().equals(keys.get(i)) && assigned.add(i)) {
                        groups.get(i).addAll(variant.getValue());
                        iterator.remove();
                        break;
                    }
                }
            }
            int next = 0;
            for (Map.Entry<StructuralKey, List<RecipeRecord>> variant : variants.entrySet()) {
                while (assigned.contains(next)) next++;
                if (next == groups.size()) {
                    keys.add(variant.getKey());
                    groups.add(new ArrayList<>());
                }
                groups.get(next++).addAll(variant.getValue());
            }
        }
        for (List<RecipeRecord> group : groups) result.add(merge(group));
    }

    private static RecipeRecord merge(List<RecipeRecord> group) {
        RecipeRecord winner = group.get(0);
        String category = CategoryNormalizer.normalize(winner.getCategoryId());
        if (group.size() == 1 && category.equals(winner.getCategoryId())) return winner;

        RecipeRecord transfer = winner;
        List<EntryKey> outputs = new ArrayList<>(winner.getOutputs());
        Set<EntryKey> existing = new HashSet<>();
        for (EntryKey output : outputs) existing.add(output.identityKey());
        for (int i = 1; i < group.size(); i++) {
            RecipeRecord duplicate = group.get(i);
            if (transfer.getTransferKey() == null && duplicate.getTransferKey() != null
                    && duplicate.getLayout() != null) {
                transfer = duplicate;
            }
            for (EntryKey output : duplicate.getOutputs()) {
                if ((!winner.supportsCraftingTree() || duplicate.supportsCraftingTree())
                        && existing.add(output.identityKey())) outputs.add(output);
            }
        }
        if (outputs.size() == winner.getOutputs().size() && transfer == winner
                && category.equals(winner.getCategoryId())) return winner;
        return new RecipeRecord(winner.getRecipeId(), category, winner.getInputs(), outputs,
                winner.getCatalysts(), winner.getSource(), transfer.getLayout(), transfer.getTransferKey(),
                winner.getDurationTicks(), winner.getEnergyCost(), winner.getEnergyUnit(), winner.supportsCraftingTree());
    }

    private static List<EntryKey> canonicalEntries(List<EntryKey> entries) {
        List<EntryKey> normalized = new ArrayList<>(entries.size());
        for (EntryKey entry : entries) normalized.add(entry.identityKey().withAmount(entry.getAmount()));
        normalized.sort(ENTRY_ORDER);
        return normalized;
    }

    private static int compareAlternatives(List<EntryKey> first, List<EntryKey> second) {
        int commonSize = Math.min(first.size(), second.size());
        for (int i = 0; i < commonSize; i++) {
            int result = ENTRY_ORDER.compare(first.get(i), second.get(i));
            if (result != 0) return result;
        }
        return Integer.compare(first.size(), second.size());
    }

    private static final class StructuralKey {
        private final String category;
        private final List<List<EntryKey>> inputs = new ArrayList<>();
        private final List<EntryKey> outputs;

        private StructuralKey(RecipeRecord record) {
            category = CategoryNormalizer.normalize(record.getCategoryId());
            for (IngredientNode input : record.getInputs()) inputs.add(canonicalEntries(input.getAlternatives()));
            inputs.sort(RecipeDeduplicator::compareAlternatives);
            outputs = canonicalEntries(record.getOutputs());
        }

        @Override
        public boolean equals(Object other) {
            if (!(other instanceof StructuralKey)) return false;
            StructuralKey key = (StructuralKey) other;
            return category.equals(key.category) && inputs.equals(key.inputs) && outputs.equals(key.outputs);
        }

        @Override
        public int hashCode() {
            return Objects.hash(category, inputs, outputs);
        }
    }
}
