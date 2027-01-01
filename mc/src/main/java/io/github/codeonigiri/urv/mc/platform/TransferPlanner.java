package io.github.codeonigiri.urv.mc.platform;

import io.github.codeonigiri.urv.api.declarative.TransferDefinition;
import io.github.codeonigiri.urv.ir.EntryKey;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.ToIntFunction;

final class TransferPlanner {
    record Stack(EntryKey key, int count) {
        static final Stack EMPTY = new Stack(null, 0);

        Stack remaining(int count) {
            return count == 0 ? EMPTY : new Stack(key, count);
        }
    }

    record Slot(Stack stack, boolean mayPickup, ToIntFunction<EntryKey> limit) {}
    record Plan(List<Stack> recipe, List<Stack> inventory) {}
    private record Choice(EntryKey key, int amount, int limit) {}
    private record Input(int slot, List<Choice> choices) {}

    private TransferPlanner() {}

    static boolean validSlots(TransferDefinition definition, int size, int inputs) {
        int recipeStart = definition.getRecipeSlotStart();
        int recipeCount = definition.getRecipeSlotCount();
        int inventoryStart = definition.getInventorySlotStart();
        int inventoryCount = definition.getInventorySlotCount();
        return inputs > 0 && inputs <= recipeCount && inventoryCount > 0
                && recipeStart <= size - recipeCount && inventoryStart <= size - inventoryCount
                && (recipeStart + recipeCount <= inventoryStart || inventoryStart + inventoryCount <= recipeStart);
    }

    static Plan plan(List<Slot> recipe, List<Slot> inventory, List<List<EntryKey>> ingredients, boolean max) {
        if (ingredients.isEmpty() || ingredients.size() > recipe.size()) return null;
        Map<EntryKey, Long> available = new LinkedHashMap<>();
        for (Slot slot : recipe) {
            if (slot.stack.count != 0 && (!slot.mayPickup || slot.limit.applyAsInt(slot.stack.key) <= 0)) return null;
            addAvailable(available, slot);
        }
        inventory.forEach(slot -> addAvailable(available, slot));
        var inputs = new ArrayList<Input>();
        int upper = max ? Integer.MAX_VALUE : 1;
        for (int i = 0; i < ingredients.size(); i++) {
            var alternatives = ingredients.get(i);
            if (alternatives.isEmpty()) continue;
            var choices = new ArrayList<Choice>();
            int slotMax = 0;
            for (var item : available.entrySet()) {
                EntryKey key = item.getKey();
                int limit = recipe.get(i).limit.applyAsInt(key);
                for (EntryKey ingredient : alternatives) {
                    if (ingredient.getType() != EntryKey.Type.ITEM || ingredient.getAmount() <= 0
                            || ingredient.getAmount() > limit
                            || !ingredient.getId().equals(key.getId())
                            || ingredient.getCanonicalTagHash() != null
                            && !ingredient.getCanonicalTagHash().equals(key.getCanonicalTagHash())) continue;
                    int amount = (int) ingredient.getAmount();
                    int crafts = (int) Math.min(limit / amount, item.getValue() / amount);
                    if (crafts == 0) continue;
                    Choice choice = new Choice(key, amount, limit);
                    if (!choices.contains(choice)) choices.add(choice);
                    slotMax = Math.max(slotMax, crafts);
                }
            }
            if (slotMax == 0) return null;
            upper = Math.min(upper, slotMax);
            inputs.add(new Input(i, choices));
        }
        if (inputs.isEmpty()) return null;
        inputs.sort(Comparator.comparingInt(input -> input.choices.size()));
        int budget = 50_000;
        for (int crafts = upper; crafts >= 1 && budget > 0; crafts--) {
            var search = new Search(recipe, inventory, available, budget);
            Plan plan = search.fill(inputs, 0, crafts);
            if (plan != null) return plan;
            budget = search.budget;
        }
        return null;
    }

    private static void addAvailable(Map<EntryKey, Long> available, Slot slot) {
        if (slot.mayPickup && slot.stack.count > 0) available.merge(slot.stack.key, (long) slot.stack.count, Long::sum);
    }

    private static final class Search {
        private final List<Slot> recipe;
        private final List<Slot> inventory;
        private final Map<EntryKey, Long> available;
        private final Stack[] filled;
        private int budget;

        Search(List<Slot> recipe, List<Slot> inventory, Map<EntryKey, Long> available, int budget) {
            this.recipe = recipe;
            this.inventory = inventory;
            this.available = available;
            this.budget = budget;
            filled = new Stack[recipe.size()];
            Arrays.fill(filled, Stack.EMPTY);
        }

        Plan fill(List<Input> inputs, int index, int crafts) {
            if (budget-- <= 0) return null;
            if (index == inputs.size()) return complete();
            Input input = inputs.get(index);
            for (Choice choice : input.choices) {
                if (budget <= 0) break;
                long before = available.get(choice.key);
                if (crafts > choice.limit / choice.amount || crafts > before / choice.amount) continue;
                int amount = crafts * choice.amount;
                available.put(choice.key, before - amount);
                filled[input.slot] = new Stack(choice.key, amount);
                Plan result = fill(inputs, index + 1, crafts);
                available.put(choice.key, before);
                if (result != null) return result;
            }
            filled[input.slot] = Stack.EMPTY;
            return null;
        }

        private Plan complete() {
            var needed = new LinkedHashMap<EntryKey, Long>();
            for (Stack stack : filled) {
                if (stack.count > 0) needed.merge(stack.key, (long) stack.count, Long::sum);
            }
            var leftovers = new ArrayList<Stack>(recipe.size());
            for (Slot slot : recipe) leftovers.add(consume(slot, needed));
            var remaining = new ArrayList<Stack>(inventory.size());
            for (Slot slot : inventory) remaining.add(consume(slot, needed));
            for (Stack stack : leftovers) {
                if (stack.count == 0) continue;
                int left = stack.count;
                for (int phase = 0; phase < 2 && left > 0; phase++) {
                    for (int i = 0; i < remaining.size() && left > 0; i++) {
                        Stack target = remaining.get(i);
                        if (phase == 0 ? !stack.key.equals(target.key) : target.count != 0) continue;
                        int room = inventory.get(i).limit.applyAsInt(stack.key) - target.count;
                        if (room <= 0) continue;
                        int moved = Math.min(room, left);
                        remaining.set(i, new Stack(stack.key, target.count + moved));
                        left -= moved;
                    }
                }
                if (left > 0) return null;
            }
            return new Plan(List.copyOf(Arrays.asList(filled)), List.copyOf(remaining));
        }

        private static Stack consume(Slot slot, Map<EntryKey, Long> needed) {
            Stack stack = slot.stack;
            if (!slot.mayPickup || stack.count == 0) return stack;
            long required = needed.getOrDefault(stack.key, 0L);
            int used = (int) Math.min(required, stack.count);
            if (used == 0) return stack;
            needed.put(stack.key, required - used);
            return stack.remaining(stack.count - used);
        }
    }
}
