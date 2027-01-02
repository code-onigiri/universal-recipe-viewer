package io.github.codeonigiri.urv.legacy1710.ui;

import io.github.codeonigiri.urv.index.RecipeIndex;
import io.github.codeonigiri.urv.ir.EntryKey;
import io.github.codeonigiri.urv.ir.RecipeRecord;
import io.github.codeonigiri.urv.ir.SimpleIngredientNode;
import io.github.codeonigiri.urv.spi.GuiRect;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class LegacyOverlayTest {
    @Test
    void gridPaginatesWithTheSameSlotGeometryUsedForDrawing() {
        LegacyOverlayGrid grid = new LegacyOverlayGrid(new GuiRect(8, 25, 39, 40), 9, 1);
        assertEquals(3, grid.pages());
        assertEquals(4, grid.start());
        assertEquals(8, grid.end());
        assertEquals(new GuiRect(26, 43, 18, 18), grid.slot(7));
    }

    @Test
    void emptyAndUndersizedGridsHaveNoSlotsAndClampTheirPage() {
        LegacyOverlayGrid empty = new LegacyOverlayGrid(new GuiRect(0, 0, 36, 36), 0, -1);
        LegacyOverlayGrid undersized = new LegacyOverlayGrid(new GuiRect(0, 0, 17, 36), 10, 99);
        for (LegacyOverlayGrid grid : Arrays.asList(empty, undersized)) {
            assertEquals(1, grid.pages());
            assertEquals(0, grid.page());
            assertEquals(grid.start(), grid.end());
        }
        LegacyOverlayGrid last = new LegacyOverlayGrid(new GuiRect(0, 0, 36, 36), 9, 99);
        assertEquals(2, last.page());
        assertEquals(8, last.start());
        assertEquals(9, last.end());
    }

    @Test
    void modalFindsOutputUsesAndPluginCategoryWithoutDuplicates() {
        EntryKey input = EntryKey.item("minecraft:stick", 1);
        EntryKey output = EntryKey.item("minecraft:torch", 4);
        RecipeRecord recipe = new RecipeRecord("example:torch", "minecraft:crafting",
                Collections.singletonList(new SimpleIngredientNode(Collections.singletonList(input))),
                Collections.singletonList(output), Collections.singletonList(input),
                RecipeRecord.Source.NATIVE, null, null);
        RecipeIndex index = new RecipeIndex(Collections.singletonList(recipe));
        assertEquals(Collections.singletonList(recipe),
                LegacyRecipeModal.findRecipes(index, output.identityKey(), false, Collections.emptyList()));
        assertEquals(Collections.singletonList(recipe),
                LegacyRecipeModal.findRecipes(index, input, true, Collections.emptyList()));
        assertEquals(Collections.singletonList(recipe),
                LegacyRecipeModal.findRecipes(index, null, false, Arrays.asList("absent", "minecraft:crafting")));
        assertTrue(LegacyRecipeModal.findRecipes(index, input, false, Collections.emptyList()).isEmpty());
        assertTrue(LegacyRecipeModal.findRecipes(index, null, false, Collections.singletonList("absent")).isEmpty());
    }

    @Test
    void clickAreaFindsBothExactAndNormalizedCategoriesWithoutDuplicates() {
        RecipeRecord exact = new RecipeRecord("example:exact", "minecraft:crafting", Collections.emptyList(),
                Collections.emptyList(), Collections.emptyList(), RecipeRecord.Source.NATIVE, null, null);
        RecipeRecord normalized = new RecipeRecord("example:normalized", "crafting", Collections.emptyList(),
                Collections.emptyList(), Collections.emptyList(), RecipeRecord.Source.NATIVE, null, null);
        RecipeIndex index = new RecipeIndex(Arrays.asList(exact, normalized));
        assertEquals(Arrays.asList(exact, normalized),
                LegacyRecipeModal.findRecipes(index, null, false, Collections.singletonList("minecraft:crafting")));
        assertEquals(Arrays.asList(exact, normalized),
                LegacyRecipeModal.findRecipes(index, null, false, Arrays.asList("minecraft:crafting", "crafting")));
    }
}
