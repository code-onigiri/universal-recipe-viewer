package io.github.codeonigiri.urv.ir;

import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RecipeRecordTest {
    @Test
    void snapshotsOutputs() {
        List<EntryKey> outputs = new ArrayList<>();
        outputs.add(new EntryKey(EntryKey.Type.ITEM, "minecraft:stick", null, 4, 1));
        RecipeRecord recipe = new RecipeRecord("minecraft:stick", "minecraft:crafting",
                Collections.emptyList(), outputs, Collections.emptyList(), RecipeRecord.Source.NATIVE, null, null);

        outputs.clear();

        assertEquals("minecraft:stick", recipe.getRecipeId());
        assertEquals(4, recipe.getOutputs().get(0).getAmount());
        assertThrows(UnsupportedOperationException.class, () -> recipe.getOutputs().clear());
    }

    @Test
    void acceptsAnonymousRecipeWithEmptyEntries() {
        RecipeRecord recipe = new RecipeRecord(null, "minecraft:crafting", Collections.emptyList(),
                Collections.emptyList(), Collections.emptyList(), RecipeRecord.Source.JEI, null, null);

        assertNull(recipe.getRecipeId());
        assertTrue(recipe.getInputs().isEmpty());
        assertTrue(recipe.getOutputs().isEmpty());
        assertTrue(recipe.getCatalysts().isEmpty());
    }

    @Test
    void requiresEntryTypeAndId() {
        assertThrows(NullPointerException.class, () -> new EntryKey(null, "minecraft:stick", null, 1, 1));
        assertThrows(NullPointerException.class, () -> new EntryKey(EntryKey.Type.ITEM, null, null, 1, 1));
    }

    @Test
    void requiresRecipeCategoryAndSource() {
        assertThrows(NullPointerException.class, () -> new RecipeRecord(null, null, Collections.emptyList(),
                Collections.emptyList(), Collections.emptyList(), RecipeRecord.Source.NATIVE, null, null));
        assertThrows(NullPointerException.class, () -> new RecipeRecord(null, "minecraft:crafting",
                Collections.emptyList(), Collections.emptyList(), Collections.emptyList(), null, null, null));
    }
}
