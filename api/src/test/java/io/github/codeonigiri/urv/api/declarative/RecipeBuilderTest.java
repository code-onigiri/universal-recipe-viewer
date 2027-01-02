package io.github.codeonigiri.urv.api.declarative;

import io.github.codeonigiri.urv.ir.DeclarativeWidgetTree;
import io.github.codeonigiri.urv.ir.DeclarativeWidgetTree.ArrowWidget;
import io.github.codeonigiri.urv.ir.DeclarativeWidgetTree.LabelWidget;
import io.github.codeonigiri.urv.ir.DeclarativeWidgetTree.SlotWidget;
import io.github.codeonigiri.urv.ir.DeclarativeWidgetTree.SlotWidget.Role;
import io.github.codeonigiri.urv.ir.EntryDomain;
import io.github.codeonigiri.urv.ir.EntryKey;
import io.github.codeonigiri.urv.ir.RecipeRecord;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RecipeBuilderTest {
    private static final EntryKey ORE = EntryKey.item("test:ore", 2);
    private static final EntryKey RAW = EntryKey.item("test:raw", 2);
    private static final EntryKey DUST = EntryKey.item("test:dust", 3);
    private static final EntryKey BYPRODUCT = new EntryKey(EntryKey.Type.ITEM, "test:byproduct", "tag", 1, 0.75);
    private static final EntryKey MILL = EntryKey.item("test:mill", 1);

    @Test
    void buildsNonItemInputsAndOutputsAndPreservesUnitsWhenSettingChance() {
        EntryDomain heat = EntryDomain.custom("test:heat", "K");
        EntryKey custom = EntryKey.custom(heat, "test:heat", 6, "C");
        RecipeBuilder builder = RecipeBuilder.builder("test:process", "test:machine")
                .fluidInput("test:water", 10).chemicalInput("test:dye", 20).gasInput("test:air", 30)
                .energyInput("test:power", 40).customInput(heat, "test:heat", 6, "C")
                .fluidOutput("test:water", 10).chemicalOutput("test:dye", 20).gasOutput("test:air", 30)
                .energyOutput("test:power", 40).customOutput(heat, "test:heat", 6, "C")
                .output(custom, 0.5);
        RecipeRecord recipe = builder.build();
        List<EntryKey> expected = Arrays.asList(EntryKey.fluid("test:water", 10), EntryKey.chemical("test:dye", 20),
                EntryKey.gas("test:air", 30), EntryKey.energy("test:power", 40), custom, custom.withChance(0.5));
        assertEquals(expected, recipe.getOutputs());
        for (int i = 0; i < recipe.getInputs().size(); i++) {
            assertEquals(Collections.singletonList(expected.get(i)), recipe.getInputs().get(i).getAlternatives());
        }
        assertThrows(IllegalArgumentException.class, () -> builder.output(custom, Double.NaN));
    }

    @Test
    void buildsNativeRecordAndDerivesSlotsAndArrowFromMetadata() {
        List<EntryKey> alternatives = new ArrayList<>(Arrays.asList(ORE, RAW));
        RecipeBuilder builder = RecipeBuilder.builder("test:dust", "test:milling")
                .input(() -> alternatives).output(DUST).output(BYPRODUCT, 0.25).catalyst(MILL)
                .durationTicks(120).energyCost(2400000000L).energyUnit("FE").transferKey("test:milling");
        RecipeRecord recipe = builder.build();
        alternatives.clear();
        builder.output(BYPRODUCT);

        assertEquals("test:dust", recipe.getRecipeId());
        assertEquals("test:milling", recipe.getCategoryId());
        assertEquals(RecipeRecord.Source.NATIVE, recipe.getSource());
        assertEquals("test:milling", recipe.getTransferKey());
        assertEquals(120, recipe.getDurationTicks());
        assertEquals(2400000000L, recipe.getEnergyCost());
        assertEquals("FE", recipe.getEnergyUnit());
        assertEquals(Arrays.asList(ORE, RAW), recipe.getInputs().get(0).getAlternatives());
        assertEquals(DUST, recipe.getOutputs().get(0));
        EntryKey byproduct = new EntryKey(EntryKey.Type.ITEM, BYPRODUCT.getId(), "tag", 1, 0.25);
        assertEquals(Arrays.asList(DUST, byproduct), recipe.getOutputs());
        assertEquals(Collections.singletonList(MILL), recipe.getCatalysts());
        assertEquals(BYPRODUCT, builder.build().getOutputs().get(2));

        DeclarativeWidgetTree tree = (DeclarativeWidgetTree) recipe.getLayout();
        assertEquals(5, tree.getWidgets().size());
        assertSlot(tree, 0, Role.INPUT, ORE, RAW);
        assertEquals(120, ((ArrowWidget) tree.getWidgets().get(1)).getDurationTicks());
        assertSlot(tree, 2, Role.OUTPUT, DUST);
        assertSlot(tree, 3, Role.OUTPUT, byproduct);
        assertSlot(tree, 4, Role.CATALYST, MILL);
    }

    @Test
    void buildsCustomLayoutAndSupportsEmptySlot() {
        LayoutBuilder layout = new LayoutBuilder(100, 80)
                .label(1, 4, "Mill")
                .slot(4, 18, Role.INPUT, ORE)
                .slot(22, 18, Role.INPUT)
                .arrow(44, 18, 5)
                .slot(70, 18, Role.OUTPUT, DUST);
        RecipeRecord recipe = RecipeBuilder.builder("test:dust", "test:milling")
                .input(ORE).output(DUST).layout(layout).build();
        layout.label(10, 70, "not part of snapshot");

        DeclarativeWidgetTree tree = (DeclarativeWidgetTree) recipe.getLayout();
        assertEquals(100, tree.getWidth());
        assertEquals(80, tree.getHeight());
        assertEquals(5, tree.getWidgets().size());
        assertEquals("Mill", ((LabelWidget) tree.getWidgets().get(0)).getText());
        assertEquals(18, tree.getWidgets().get(2).getY());
        assertSlot(tree, 2, Role.INPUT);
        assertEquals(5, ((ArrowWidget) tree.getWidgets().get(3)).getDurationTicks());
    }

    @Test
    void buildsEmptyLayoutAndRejectsInvalidMetadata() {
        RecipeBuilder builder = RecipeBuilder.builder(null, "test:milling");
        RecipeRecord recipe = builder.build();
        assertNull(recipe.getRecipeId());
        assertNull(recipe.getTransferKey());
        assertNull(recipe.getEnergyUnit());
        assertTrue(recipe.getInputs().isEmpty());
        assertTrue(recipe.getOutputs().isEmpty());
        assertTrue(recipe.getCatalysts().isEmpty());
        assertTrue(((DeclarativeWidgetTree) recipe.getLayout()).getWidgets().isEmpty());
        assertThrows(IllegalArgumentException.class, () -> builder.output(DUST, Double.NaN));
        assertThrows(IllegalArgumentException.class, () -> builder.output(DUST, 1.01));
        assertThrows(IllegalArgumentException.class, () -> builder.durationTicks(-1));
        assertThrows(IllegalArgumentException.class, () -> builder.energyCost(-1));
        assertThrows(IllegalArgumentException.class, () -> new LayoutBuilder(0, 10));
        assertThrows(IllegalArgumentException.class, () -> new LayoutBuilder(10, 10).arrow(0, 0, -1));
    }

    private static void assertSlot(DeclarativeWidgetTree tree, int index, Role role, EntryKey... alternatives) {
        SlotWidget slot = (SlotWidget) tree.getWidgets().get(index);
        assertEquals(role, slot.getRole());
        assertEquals(Arrays.asList(alternatives), slot.getAlternatives());
        assertTrue(slot.getX() + 18 <= tree.getWidth());
        assertTrue(slot.getY() + 18 <= tree.getHeight());
    }
}
