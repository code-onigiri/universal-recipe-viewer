package io.github.codeonigiri.urv.mc.platform;

import io.github.codeonigiri.urv.api.declarative.TransferDefinition;
import io.github.codeonigiri.urv.ir.EntryKey;
import org.junit.jupiter.api.Test;

import java.util.List;

import static io.github.codeonigiri.urv.mc.platform.TransferPlanner.Stack.EMPTY;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class TransferPlannerTest {
    private static final EntryKey A = EntryKey.item("minecraft:a", 1);
    private static final EntryKey B = EntryKey.item("minecraft:b", 1);
    private static final EntryKey TAGGED_A = new EntryKey(EntryKey.Type.ITEM, A.getId(), "{data:1}", 1, 1);

    @Test
    void matchesAlternativesWithoutStarvingAnotherSlotAndReturnsOldInput() {
        var plan = TransferPlanner.plan(List.of(slot(B, 1, 64), empty(64), empty(64)),
                List.of(slot(A, 3, 64), empty(64)),
                List.of(List.of(A, B), List.of(A.withAmount(2)), List.of()), false);
        assertNotNull(plan);
        assertEquals(List.of(stack(B, 1), stack(A, 2), EMPTY), plan.recipe());
        assertEquals(List.of(stack(A, 1), EMPTY), plan.inventory());

        plan = TransferPlanner.plan(List.of(slot(B, 1, 64)),
                List.of(slot(A, 3, 64), empty(64)), List.of(List.of(A)), false);
        assertNotNull(plan);
        assertEquals(List.of(stack(A, 1)), plan.recipe());
        assertEquals(List.of(stack(A, 2), stack(B, 1)), plan.inventory());
    }

    @Test
    void missingIngredientsAndNoRoomForOldInputNeverProduceAPartialPlan() {
        assertNull(TransferPlanner.plan(List.of(empty(64), empty(64)), List.of(slot(A, 4, 64)),
                List.of(List.of(A), List.of(B)), false));
        assertNull(TransferPlanner.plan(List.of(slot(B, 1, 64)), List.of(slot(A, 64, 64)),
                List.of(List.of(A)), false));
        assertNull(TransferPlanner.plan(List.of(empty(64)), List.of(slot(A, 4, 64)), List.of(), false));
        assertNull(TransferPlanner.plan(List.of(empty(64)), List.of(slot(A, 4, 64)), List.of(List.of()), false));
    }

    @Test
    void maximumIsLimitedBySharedSupplyAndDestinationCapacity() {
        var recipe = List.of(empty(6), empty(64));
        var ingredients = List.of(List.of(A.withAmount(2)), List.of(A));
        var plan = TransferPlanner.plan(recipe, List.of(slot(A, 16, 64)), ingredients, true);
        assertNotNull(plan);
        assertEquals(List.of(stack(A, 6), stack(A, 3)), plan.recipe());
        plan = TransferPlanner.plan(recipe, List.of(slot(A, 8, 64)), ingredients, true);
        assertNotNull(plan);
        assertEquals(List.of(stack(A, 4), stack(A, 2)), plan.recipe());
        assertEquals(List.of(stack(A, 2)), plan.inventory());
    }

    @Test
    void respectsExactMetadataAndNeverMergesDifferentStackVariants() {
        var recipe = List.of(empty(64));
        var inventory = List.of(slot(A, 2, 64), slot(TAGGED_A, 2, 64));
        var plan = TransferPlanner.plan(recipe, inventory, List.of(List.of(TAGGED_A)), true);
        assertNotNull(plan);
        assertEquals(List.of(stack(TAGGED_A, 2)), plan.recipe());
        assertEquals(List.of(stack(A, 2), EMPTY), plan.inventory());
        assertNull(TransferPlanner.plan(recipe, inventory, List.of(List.of(A.withAmount(3))), false));
        assertNull(TransferPlanner.plan(recipe, List.of(new TransferPlanner.Slot(stack(A, 2), false, key -> 64)),
                List.of(List.of(A)), false));
    }

    @Test
    void validatesBoundsCapacityAndNonoverlappingRanges() {
        assertTrue(TransferPlanner.validSlots(definition(1, 3, 4, 5), 9, 3));
        assertFalse(TransferPlanner.validSlots(definition(1, 3, 4, 5), 8, 3));
        assertFalse(TransferPlanner.validSlots(definition(1, 3, 3, 5), 9, 3));
        assertFalse(TransferPlanner.validSlots(definition(1, 3, 4, 5), 9, 4));
        assertFalse(TransferPlanner.validSlots(definition(1, 3, 4, 0), 9, 3));
        assertFalse(TransferPlanner.validSlots(definition(Integer.MAX_VALUE - 1, 1, 4, 5), 9, 1));
    }

    private static TransferDefinition definition(int recipe, int recipeCount, int inventory, int inventoryCount) {
        return TransferDefinition.builder("test:category", "test:menu").recipeSlots(recipe, recipeCount)
                .inventorySlots(inventory, inventoryCount).build();
    }

    private static TransferPlanner.Slot empty(int limit) {
        return new TransferPlanner.Slot(EMPTY, true, key -> limit);
    }

    private static TransferPlanner.Slot slot(EntryKey key, int count, int limit) {
        return new TransferPlanner.Slot(stack(key, count), true, ignored -> limit);
    }

    private static TransferPlanner.Stack stack(EntryKey key, int count) {
        return new TransferPlanner.Stack(key, count);
    }
}
