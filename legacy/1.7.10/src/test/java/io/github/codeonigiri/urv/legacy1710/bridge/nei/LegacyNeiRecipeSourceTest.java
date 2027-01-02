package io.github.codeonigiri.urv.legacy1710.bridge.nei;

import io.github.codeonigiri.urv.dedup.RecipeDeduplicator;
import io.github.codeonigiri.urv.ir.EntryKey;
import io.github.codeonigiri.urv.ir.RecipeRecord;
import io.github.codeonigiri.urv.ir.SimpleIngredientNode;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

final class LegacyNeiRecipeSourceTest {
    private static final EntryKey ORE = EntryKey.item("minecraft:iron_ore", 1);
    private static final EntryKey INGOT = EntryKey.item("minecraft:iron_ingot", 1);
    private static final List<List<EntryKey>> INPUTS = Collections.singletonList(Collections.singletonList(ORE));

    @Test
    void collapsesVanillaOverlapButRetainsTheNativeTransfer() {
        String category = LegacyNeiRecipeSource.category("smelting", "Furnace");
        RecipeRecord nei = LegacyNeiRecipeSource.record(category, INPUTS, INGOT, "nei:1");
        RecipeRecord vanilla = new RecipeRecord(null, "minecraft:smelting",
                Collections.singletonList(new SimpleIngredientNode(Collections.singletonList(ORE))),
                Collections.singletonList(INGOT), Collections.emptyList(), RecipeRecord.Source.NATIVE, null, null);
        List<RecipeRecord> records = new RecipeDeduplicator().deduplicate(Arrays.asList(nei, vanilla, nei));
        assertEquals(1, records.size());
        assertEquals(RecipeRecord.Source.NATIVE, records.get(0).getSource());
        assertEquals("nei:1", records.get(0).getTransferKey());
    }

    @Test
    void retainsModdedCategoriesAndIncompleteRecipesButSkipsMissingOutputs() {
        String category = LegacyNeiRecipeSource.category("Metal Press", "example.Handler");
        RecipeRecord record = LegacyNeiRecipeSource.record(category, Collections.emptyList(), INGOT, "nei:0");
        assertEquals("nei:metal_press", record.getCategoryId());
        assertEquals("nei:example.handler", LegacyNeiRecipeSource.category(null, "example.Handler"));
        assertEquals(RecipeRecord.Source.NEI, record.getSource());
        assertFalse(record.supportsCraftingTree());
        assertNull(LegacyNeiRecipeSource.record(category, INPUTS, null, "nei:0"));
    }
}
