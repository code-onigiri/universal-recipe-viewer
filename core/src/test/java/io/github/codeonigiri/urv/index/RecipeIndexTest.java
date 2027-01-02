package io.github.codeonigiri.urv.index;

import io.github.codeonigiri.urv.ir.EntryKey;
import io.github.codeonigiri.urv.ir.IngredientNode;
import io.github.codeonigiri.urv.ir.RecipeRecord;
import io.github.codeonigiri.urv.ir.SimpleIngredientNode;
import io.github.codeonigiri.urv.spi.LazyRecipeResolver.Direction;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RecipeIndexTest {
    @Test
    void resolvesTheRequestedIdentityOnDemandWithoutIndexingVariants() {
        EntryKey input = EntryKey.item("input", 1);
        EntryKey tagged = new EntryKey(EntryKey.Type.ITEM, "output", "variant", 1, 1);
        EntryKey catalyst = EntryKey.item("catalyst", 1);
        RecipeRecord indexed = recipe("indexed", tagged.baseIdentityKey());
        RecipeRecord resolved = new RecipeRecord(null, "dynamic", Collections.singletonList(
                new SimpleIngredientNode(Collections.singletonList(input))), Collections.singletonList(tagged),
                Collections.singletonList(catalyst), RecipeRecord.Source.NATIVE, null, null);
        List<Direction> calls = new ArrayList<>();
        RecipeIndex index = new RecipeIndex(Collections.singletonList(indexed), (key, direction) -> {
            calls.add(direction);
            return (direction == Direction.OUTPUT ? tagged : input).equals(key)
                    ? Collections.singletonList(resolved) : Collections.emptyList();
        });
        assertEquals(Collections.singleton("crafting"), index.getCategoryIds());
        assertTrue(index.getRecipesForCatalyst(catalyst).isEmpty());
        assertTrue(calls.isEmpty());
        List<RecipeRecord> results = index.getRecipesForOutput(tagged.withAmount(3));
        assertEquals(Arrays.asList(indexed, resolved), results);
        assertThrows(UnsupportedOperationException.class, results::clear);
        assertEquals(Collections.singletonList(resolved), index.getUsesForInput(input));
        assertEquals(Arrays.asList(Direction.OUTPUT, Direction.INPUT), calls);
        assertTrue(index.getRecipesByCategory("dynamic").isEmpty());
        assertTrue(index.getRecipesForCatalyst(catalyst).isEmpty());
    }

    @Test
    void includesUntaggedMatchesWithoutDuplicates() {
        EntryKey base = EntryKey.item("tool", 1);
        EntryKey tagged = new EntryKey(EntryKey.Type.ITEM, "tool", "damage", 1, 1);
        EntryKey other = new EntryKey(EntryKey.Type.ITEM, "tool", "other", 1, 1);
        RecipeRecord both = recipe("both", base, tagged);
        RecipeRecord generic = recipe("generic", base);
        RecipeRecord exact = recipe("exact", tagged);
        RecipeRecord different = recipe("different", other);
        RecipeIndex index = new RecipeIndex(Arrays.asList(generic, both, exact, different));
        List<RecipeRecord> expected = Arrays.asList(both, exact, generic);
        assertEquals(expected, index.getRecipesForOutput(tagged.withAmount(2)));
        assertEquals(expected, index.getUsesForInput(tagged));
        assertEquals(Arrays.asList(generic, both), index.getRecipesForOutput(base));
        assertEquals(Arrays.asList(generic, both), index.getUsesForInput(base));
        assertThrows(UnsupportedOperationException.class, () -> index.getUsesForInput(tagged).clear());

        RecipeIndex baseOnly = new RecipeIndex(Collections.singletonList(generic));
        assertEquals(Collections.singletonList(generic), baseOnly.getRecipesForOutput(tagged));
        assertEquals(Collections.singletonList(generic), baseOnly.getUsesForInput(tagged));
        assertTrue(baseOnly.getUsesForInput(new EntryKey(EntryKey.Type.ITEM, "missing", "tag", 1, 1)).isEmpty());
    }

    private static RecipeRecord recipe(String id, EntryKey... keys) {
        List<EntryKey> entries = Arrays.asList(keys);
        return new RecipeRecord(id, "crafting", Collections.singletonList(new SimpleIngredientNode(entries)), entries,
                Collections.emptyList(), RecipeRecord.Source.NATIVE, null, null);
    }

    @Test
    void indexesDistinctIdentitiesAcrossAllRecipeRoles() {
        EntryKey normal = EntryKey.item("input", 1);
        EntryKey tagged = new EntryKey(EntryKey.Type.ITEM, "input", "tag", 2, 0.5);
        EntryKey output = EntryKey.item("output", 4);
        EntryKey catalyst = EntryKey.item("catalyst", 1);
        IngredientNode ingredient = new SimpleIngredientNode(Arrays.asList(normal, tagged));
        RecipeRecord record = new RecipeRecord("recipe", "crafting", Arrays.asList(ingredient, ingredient),
                Collections.singletonList(output), Collections.singletonList(catalyst),
                RecipeRecord.Source.NATIVE, null, null);
        RecipeIndex index = new RecipeIndex(Collections.singletonList(record));
        List<RecipeRecord> expected = Collections.singletonList(record);
        assertNotEquals(tagged, tagged.identityKey());
        assertNotEquals(normal, tagged.identityKey());
        assertEquals(expected, index.getUsesForInput(normal));
        assertEquals(expected, index.getUsesForInput(tagged.identityKey()));
        assertEquals(expected, index.getRecipesForOutput(output.withAmount(8)));
        assertEquals(expected, index.getRecipesForCatalyst(catalyst));
        assertEquals(Collections.singleton("crafting"), index.getCategoryIds());
        assertEquals(expected, index.getRecipesByCategory("crafting"));
        assertTrue(index.getRecipesByCategory("missing").isEmpty());
        assertTrue(index.getRecipesForOutput(normal).isEmpty());
        assertThrows(UnsupportedOperationException.class, () -> index.getRecipesForOutput(output).clear());
    }
}
