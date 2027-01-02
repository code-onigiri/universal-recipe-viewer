package io.github.codeonigiri.urv.legacy1710.bridge.nei;

import io.github.codeonigiri.urv.dedup.RecipeDeduplicator;
import io.github.codeonigiri.urv.index.RecipeIndex;
import io.github.codeonigiri.urv.ir.DeclarativeWidgetTree;
import io.github.codeonigiri.urv.ir.DeclarativeWidgetTree.SlotWidget;
import io.github.codeonigiri.urv.ir.EntryKey;
import io.github.codeonigiri.urv.ir.RecipeRecord;
import io.github.codeonigiri.urv.ir.SimpleIngredientNode;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.*;

final class LegacyNeiRecipeSourceTest {
    private static final EntryKey ORE = EntryKey.item("minecraft:iron_ore", 1);
    private static final EntryKey INGOT = EntryKey.item("minecraft:iron_ingot", 1);
    private static final List<SlotWidget> INPUTS = Collections.singletonList(input(12, 6, ORE));

    @Test
    void collapsesVanillaOverlapButRetainsTheNativeTransfer() {
        String category = LegacyNeiRecipeSource.category("smelting", "Furnace");
        EntryKey sampleFuel = EntryKey.item("minecraft:coal", 1);
        RecipeRecord nei = LegacyNeiRecipeSource.record(category, INPUTS, INGOT,
                Collections.singletonList(input(12, 42, sampleFuel)), Collections.emptyList(), "nei:1");
        assertTrue(nei.getCatalysts().contains(sampleFuel));
        assertTrue(nei.supportsCraftingTree());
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
        RecipeRecord record = LegacyNeiRecipeSource.record(category, Collections.emptyList(), INGOT,
                Collections.emptyList(), Collections.emptyList(), "nei:0");
        assertEquals("nei:metal_press", record.getCategoryId());
        assertEquals("nei:example.handler", LegacyNeiRecipeSource.category(null, "example.Handler"));
        assertEquals(RecipeRecord.Source.NEI, record.getSource());
        assertFalse(record.supportsCraftingTree());
        assertNull(LegacyNeiRecipeSource.record(category, INPUTS, null,
                Collections.emptyList(), Collections.emptyList(), "nei:0"));
    }

    @Test
    void usesOtherStacksAsOutputsWhenThereIsNoPrimaryResult() {
        EntryKey byproduct = EntryKey.item("minecraft:gold_nugget", 1);
        RecipeRecord record = LegacyNeiRecipeSource.record("nei:gregtech", INPUTS, null,
                Collections.emptyList(), Arrays.asList(INGOT, byproduct), "nei:0");

        assertEquals(Arrays.asList(INGOT, byproduct), record.getOutputs());
        assertEquals(1, record.getInputs().size());
    }

    @Test
    void includesFuelInUsageIndexAndLayoutWhenThereIsAPrimaryResult() {
        EntryKey coal = EntryKey.item("minecraft:coal", 1);
        RecipeRecord record = LegacyNeiRecipeSource.record("nei:fuel", INPUTS, INGOT,
                Collections.singletonList(input(12, 42, coal)), Collections.emptyList(), "nei:0");

        assertEquals(Collections.singletonList(INGOT), record.getOutputs());
        assertEquals(Collections.singletonList(record),
                new RecipeIndex(Collections.singletonList(record)).getUsesForInput(coal));
        assertTrue(((DeclarativeWidgetTree) record.getLayout()).getWidgets().stream()
                .filter(SlotWidget.class::isInstance).map(SlotWidget.class::cast)
                .anyMatch(slot -> slot.getRole() == SlotWidget.Role.INPUT && slot.getAlternatives().contains(coal)));
    }

    @Test
    void normalizesVerticalIngredientsWithoutFlatteningThem() {
        EntryKey coal = EntryKey.item("minecraft:coal", 1);
        EntryKey stick = EntryKey.item("minecraft:stick", 1);
        RecipeRecord record = LegacyNeiRecipeSource.record("minecraft:crafting",
                Arrays.asList(input(43, -3, coal), input(43, 15, stick)), EntryKey.item("minecraft:torch", 4),
                Collections.emptyList(), Collections.emptyList(), "nei:0");

        DeclarativeWidgetTree layout = (DeclarativeWidgetTree) record.getLayout();
        List<SlotWidget> slots = layout.getWidgets().stream().filter(SlotWidget.class::isInstance)
                .map(SlotWidget.class::cast).filter(slot -> slot.getRole() == SlotWidget.Role.INPUT)
                .collect(Collectors.toList());
        assertEquals(2, slots.size());
        assertEquals(0, slots.get(0).getX());
        assertEquals(0, slots.get(0).getY());
        assertEquals(0, slots.get(1).getX());
        assertEquals(18, slots.get(1).getY());
        assertTrue(layout.getHeight() >= slots.get(1).getY() + 18);
    }

    private static SlotWidget input(int x, int y, EntryKey entry) {
        return new SlotWidget(x, y, SlotWidget.Role.INPUT, Collections.singletonList(entry));
    }
}
