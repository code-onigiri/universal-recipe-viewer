package io.github.codeonigiri.urv.index;

import io.github.codeonigiri.urv.ir.EntryKey;
import io.github.codeonigiri.urv.ir.IngredientNode;
import io.github.codeonigiri.urv.ir.RecipeRecord;
import io.github.codeonigiri.urv.ir.SimpleIngredientNode;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RecipeIndexTest {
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
