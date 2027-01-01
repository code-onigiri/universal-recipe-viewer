package io.github.codeonigiri.urv.dedup;

import io.github.codeonigiri.urv.index.RecipeIndex;
import io.github.codeonigiri.urv.ir.EntryKey;
import io.github.codeonigiri.urv.ir.IngredientNode;
import io.github.codeonigiri.urv.ir.RecipeRecord;
import io.github.codeonigiri.urv.ir.RecipeRecord.Source;
import io.github.codeonigiri.urv.ir.SimpleIngredientNode;
import io.github.codeonigiri.urv.ir.WidgetTree;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RecipeDeduplicatorTest {
    private static final EntryKey LOG = EntryKey.item("minecraft:oak_log", 1);
    private static final EntryKey PLANK = EntryKey.item("minecraft:oak_planks", 4);
    private static final EntryKey DUST = EntryKey.item("test:sawdust", 1);
    private static final EntryKey BARK = EntryKey.item("test:bark", 1);
    private final RecipeDeduplicator deduplicator = new RecipeDeduplicator();

    @Test
    void resolvesEachSourceRankAndAcceptsCustomPriority() {
        RecipeRecord rei = recipe("test:planks", Source.REI, PLANK);
        RecipeRecord jei = recipe("test:planks", Source.JEI, PLANK);
        RecipeRecord emi = recipe("test:planks", Source.EMI, PLANK);
        RecipeRecord nativeRecipe = recipe("test:planks", Source.NATIVE, PLANK);

        assertEquals(Collections.singletonList(jei), deduplicator.deduplicate(Arrays.asList(rei, jei)));
        assertEquals(Collections.singletonList(emi), deduplicator.deduplicate(Arrays.asList(jei, emi, rei)));
        assertEquals(Collections.singletonList(nativeRecipe),
                deduplicator.deduplicate(Arrays.asList(rei, nativeRecipe, emi, jei)));
        SourcePriority priority = new SourcePriority(Arrays.asList(Source.REI, Source.EMI, Source.NATIVE, Source.JEI));
        assertEquals(Collections.singletonList(rei),
                new RecipeDeduplicator(priority).deduplicate(Arrays.asList(nativeRecipe, jei, rei, emi)));
        assertThrows(IllegalArgumentException.class, () -> new SourcePriority(Collections.singletonList(Source.EMI)));
        assertThrows(IllegalArgumentException.class, () -> new SourcePriority(
                Arrays.asList(Source.EMI, Source.EMI, Source.NATIVE, Source.JEI)));
    }

    @Test
    void mergesMissingOutputIdentitiesInSourcePriorityOrderWithoutChangingWinnerData() {
        RecipeRecord rei = recipe("test:planks", Source.REI, PLANK.withAmount(8), DUST.withAmount(4), BARK);
        RecipeRecord emi = recipe("test:planks", Source.EMI, DUST.withAmount(2));
        RecipeRecord winner = new RecipeRecord("test:planks", "mill", Collections.singletonList(ingredient(LOG)),
                Collections.singletonList(PLANK), Collections.singletonList(LOG), Source.NATIVE, new WidgetTree() {}, "transfer");

        RecipeRecord result = deduplicator.deduplicate(Arrays.asList(rei, emi, winner)).get(0);
        assertEquals(Arrays.asList(PLANK, DUST.withAmount(2), BARK), result.getOutputs());
        assertEquals(Collections.singletonList(PLANK), winner.getOutputs());
        assertEquals(winner.getRecipeId(), result.getRecipeId());
        assertEquals(winner.getCategoryId(), result.getCategoryId());
        assertEquals(winner.getInputs(), result.getInputs());
        assertEquals(winner.getCatalysts(), result.getCatalysts());
        assertEquals(winner.getSource(), result.getSource());
        assertSame(winner.getLayout(), result.getLayout());
        assertEquals(winner.getTransferKey(), result.getTransferKey());
        assertEquals(Collections.singletonList(DUST.withAmount(2)), deduplicator.deduplicate(Arrays.asList(emi,
                recipe("test:planks", Source.NATIVE))).get(0).getOutputs());
    }

    @Test
    void inheritsHighestPriorityCompleteTransferWithoutReplacingWinner() {
        RecipeRecord winner = recipe("test:planks", Source.NATIVE, PLANK);
        RecipeRecord incomplete = new RecipeRecord(winner.getRecipeId(), "crafting", winner.getInputs(),
                winner.getOutputs(), Collections.emptyList(), Source.EMI, null, "incomplete");
        WidgetTree layout = new WidgetTree() {};
        RecipeRecord jei = new RecipeRecord(winner.getRecipeId(), "crafting", winner.getInputs(),
                winner.getOutputs(), Collections.emptyList(), Source.JEI, layout, "jei-transfer");
        RecipeRecord rei = new RecipeRecord(winner.getRecipeId(), "crafting", winner.getInputs(),
                Arrays.asList(PLANK, BARK), Collections.emptyList(), Source.REI, new WidgetTree() {}, "rei-transfer");

        assertSame(winner, deduplicator.deduplicate(Arrays.asList(incomplete, winner)).get(0));
        RecipeRecord result = deduplicator.deduplicate(Arrays.asList(rei, jei, incomplete, winner)).get(0);
        assertEquals(Source.NATIVE, result.getSource());
        assertSame(layout, result.getLayout());
        assertEquals("jei-transfer", result.getTransferKey());
        assertEquals(Arrays.asList(PLANK, BARK), result.getOutputs());
        assertSame(layout, deduplicator.deduplicate(Arrays.asList(winner, jei)).get(0).getLayout());
    }

    @Test
    void normalizesMissingIdsCategoryAndOrderWithoutFlatteningIngredientSlots() {
        EntryKey birch = EntryKey.item("minecraft:birch_log", 1);
        EntryKey chanceDust = new EntryKey(DUST.getType(), DUST.getId(), null, 1, 0.5);
        List<IngredientNode> inputs = Arrays.asList(ingredient(LOG, birch), ingredient(LOG));
        RecipeRecord jei = structural(null, "  MiNeCrAfT:Crafting ", inputs, Source.JEI, PLANK, chanceDust);
        RecipeRecord emi = structural("", "crafting", Arrays.asList(ingredient(LOG), ingredient(birch, LOG)),
                Source.EMI, DUST, PLANK);
        RecipeRecord differentGrouping = structural("", "crafting", Arrays.asList(ingredient(LOG, LOG), ingredient(birch)),
                Source.REI, DUST, PLANK);
        RecipeRecord differentAmount = structural("", "crafting", inputs, Source.REI, DUST, PLANK.withAmount(3));
        RecipeRecord differentType = structural("", "crafting", inputs, Source.REI, DUST,
                new EntryKey(EntryKey.Type.FLUID, PLANK.getId(), null, 4, 1));
        RecipeRecord differentTag = structural("", "crafting", inputs, Source.REI, DUST,
                new EntryKey(PLANK.getType(), PLANK.getId(), "tag", 4, 1));
        RecipeRecord differentCategory = structural("", "test:crafting", inputs, Source.REI, DUST, PLANK);
        RecipeRecord identified = structural("test:one", "crafting", inputs, Source.REI, DUST, PLANK);
        RecipeRecord anotherId = structural("test:two", "crafting", inputs, Source.REI, DUST, PLANK);

        assertEquals(Arrays.asList(emi, differentGrouping, differentAmount, differentType, differentTag,
                        differentCategory, identified, anotherId),
                deduplicator.deduplicate(Arrays.asList(jei, emi, differentGrouping, differentAmount, differentType,
                        differentTag, differentCategory, identified, anotherId)));
    }

    @Test
    void handlesEmptyCollectionAndKeepsFirstRecordAtEqualPriority() {
        assertTrue(deduplicator.deduplicate(Collections.emptyList()).isEmpty());
        RecipeRecord first = recipe("test:planks", Source.EMI, PLANK);
        RecipeRecord second = recipe("test:planks", Source.EMI, PLANK);
        assertEquals(Collections.singletonList(first), deduplicator.deduplicate(Arrays.asList(first, second)));
    }

    @Test
    void retainsSameSourceVariantsAndMatchesEquivalentCrossSourceVariantFirst() {
        String id = "test:mill";
        List<IngredientNode> inputs = Collections.singletonList(ingredient(LOG));
        RecipeRecord reiPlanks = structural(id, "mill", inputs, Source.REI, PLANK);
        RecipeRecord reiDust = structural(id, "mill", inputs, Source.REI, DUST);
        RecipeRecord nativeDust = structural(id, "mill", inputs, Source.NATIVE, DUST);

        assertEquals(Arrays.asList(reiPlanks, reiDust), deduplicator.deduplicate(Arrays.asList(reiPlanks, reiDust)));
        assertEquals(Arrays.asList(nativeDust, reiPlanks),
                deduplicator.deduplicate(Arrays.asList(reiPlanks, reiDust, nativeDust)));
    }

    @Test
    void groupsAnonymousRecipesAndTabsAcrossAllSources() {
        List<IngredientNode> inputs = Collections.singletonList(ingredient(LOG));
        RecipeRecord vanilla = structural(null, "crafting", inputs, Source.NATIVE, PLANK);
        RecipeRecord emi = structural(null, "emi:crafting", inputs, Source.EMI, PLANK);
        RecipeRecord jei = structural(null, "minecraft:crafting", inputs, Source.JEI, PLANK);
        RecipeRecord rei = structural(null, "minecraft:plugins/crafting", inputs, Source.REI, PLANK);
        RecipeRecord reiOnly = structural("test:extra", "minecraft:plugins/crafting", inputs, Source.REI, DUST);

        List<RecipeRecord> recipes = deduplicator.deduplicate(Arrays.asList(emi, jei, rei, vanilla, reiOnly));
        assertEquals(2, recipes.size());
        assertSame(vanilla, recipes.get(0));
        assertEquals(Collections.singleton("crafting"), new RecipeIndex(recipes).getCategoryIds());
    }

    @Test
    void retainsWinnerMetadataWhenCanonicalizingAndMerging() {
        List<IngredientNode> inputs = Collections.singletonList(ingredient(LOG));
        RecipeRecord nativeRecipe = new RecipeRecord("test:smelt", "smelting", inputs,
                Collections.singletonList(PLANK), Collections.emptyList(), Source.NATIVE, null, null,
                80, 125, "FE");
        RecipeRecord jei = structural("test:smelt", "minecraft:furnace", inputs, Source.JEI, PLANK, DUST);

        assertEquals("smelting", deduplicator.deduplicate(Collections.singletonList(jei)).get(0).getCategoryId());
        RecipeRecord combined = deduplicator.deduplicate(Arrays.asList(nativeRecipe, jei)).get(0);
        assertEquals(Arrays.asList(PLANK, DUST), combined.getOutputs());
        assertEquals(80, combined.getDurationTicks());
        assertEquals(125, combined.getEnergyCost());
        assertEquals("FE", combined.getEnergyUnit());
    }

    private static RecipeRecord recipe(String id, Source source, EntryKey... outputs) {
        return structural(id, source.name().toLowerCase(Locale.ROOT), Collections.singletonList(ingredient(LOG)),
                source, outputs);
    }

    private static RecipeRecord structural(String id, String category, List<IngredientNode> inputs, Source source,
                                           EntryKey... outputs) {
        return new RecipeRecord(id, category, inputs, Arrays.asList(outputs), Collections.emptyList(), source, null, null);
    }

    private static IngredientNode ingredient(EntryKey... alternatives) {
        return new SimpleIngredientNode(Arrays.asList(alternatives));
    }
}
