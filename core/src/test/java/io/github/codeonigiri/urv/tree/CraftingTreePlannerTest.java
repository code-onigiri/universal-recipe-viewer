package io.github.codeonigiri.urv.tree;

import io.github.codeonigiri.urv.dedup.SourcePriority;
import io.github.codeonigiri.urv.index.RecipeIndex;
import io.github.codeonigiri.urv.ir.EntryDomain;
import io.github.codeonigiri.urv.ir.EntryKey;
import io.github.codeonigiri.urv.ir.IngredientNode;
import io.github.codeonigiri.urv.ir.RecipeRecord;
import io.github.codeonigiri.urv.ir.RecipeRecord.Source;
import io.github.codeonigiri.urv.ir.SimpleIngredientNode;
import io.github.codeonigiri.urv.state.ViewerState;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CraftingTreePlannerTest {
    private static final EntryKey LOG = EntryKey.item("log", 1);
    private static final EntryKey PLANK = EntryKey.item("plank", 1);
    private static final EntryKey STICK = EntryKey.item("stick", 1);
    private static final EntryKey SAWDUST = EntryKey.item("sawdust", 1);

    @Test
    void expandsAndBatchesWithExtraYieldAndByproducts() {
        CraftingTreePlanner planner = planner(new ViewerState(),
                recipe("planks", LOG, PLANK.withAmount(4), SAWDUST),
                recipe("sticks", PLANK.withAmount(3), STICK.withAmount(4)));
        CraftingTreePlan plan = planner.plan(STICK, 5);
        assertEquals(2, plan.getRoot().getCraftCount());
        assertEquals(6, plan.getRoot().getChildren().get(0).getNeededAmount());
        assertEquals(4, plan.getTotalCrafts());
        assertEquals(Collections.singletonMap(LOG, 2L), plan.getRawIngredients());
        assertEquals(3L, plan.getSurplusByproducts().get(STICK));
        assertEquals(2L, plan.getSurplusByproducts().get(PLANK));
        assertEquals(2L, plan.getSurplusByproducts().get(SAWDUST));
    }

    @Test
    void stopsCyclesAndHonorsOverridesOnlyForTheTarget() {
        ViewerState state = new ViewerState();
        CraftingTreePlanner planner = planner(state,
                recipe("cyclic", STICK, PLANK), recipe("normal", LOG, PLANK), recipe("sticks", PLANK, STICK));
        state.setDefaultRecipe(PLANK, "cyclic");
        CraftingTreePlan cyclic = planner.plan(PLANK, 1);
        assertTrue(cyclic.getRoot().getChildren().get(0).getChildren().get(0).isCycleDetected());
        assertTrue(cyclic.getRawIngredients().isEmpty());
        state.setDefaultRecipe(PLANK, "normal");
        assertEquals(Collections.singletonMap(LOG, 1L), planner.plan(PLANK, 1).getRawIngredients());
        state.setDefaultRecipe(PLANK, "sticks");
        assertEquals("normal", planner.plan(PLANK, 1).getRoot().getRecipe().getRecipeId());
        state.setDefaultRecipe(PLANK, "cyclic");
        assertEquals("cyclic", planner.plan(PLANK, 1).getRoot().getRecipe().getRecipeId());
    }

    @Test
    void prefersNonCyclicRecipeOverDecomposition() {
        EntryKey coal = EntryKey.item("coal", 1);
        EntryKey coalBlock = EntryKey.item("coal_block", 1);
        EntryKey coalOre = EntryKey.item("coal_ore", 1);
        CraftingTreePlanner planner = planner(new ViewerState(),
                recipe("decomposition", coalBlock, coal.withAmount(9), SAWDUST),
                recipe("block", coal.withAmount(9), coalBlock),
                recipe("smelting", coalOre, coal));
        CraftingTreePlan plan = planner.plan(coal, 1);
        assertEquals("smelting", plan.getRoot().getRecipe().getRecipeId());
        assertEquals(Collections.singletonMap(coalOre, 1L), plan.getRawIngredients());
        assertTrue(plan.getSurplusByproducts().isEmpty());
        assertEquals(1, plan.getTotalCrafts());
    }

    @Test
    void reportsCycleWhenNoNonCyclicRecipeExists() {
        CraftingTreePlanner planner = planner(new ViewerState(),
                recipe("cyclic", STICK, PLANK), recipe("sticks", PLANK, STICK));
        assertTrue(planner.plan(PLANK, 1).getRoot().getChildren().get(0).getChildren().get(0).isCycleDetected());
    }

    @Test
    void accountsForEveryStepInAMultiStepCycle() {
        CraftingTreePlanner planner = planner(new ViewerState(),
                recipe("cyclic", STICK, PLANK), recipe("sticks", PLANK, STICK));
        CraftingTreePlan plan = planner.plan(PLANK, 1);
        assertEquals(Collections.singletonList(Arrays.asList(PLANK, STICK, PLANK)), plan.getDetectedCycles());
        assertEquals(0L, plan.getNetBalance().get(STICK));
        assertEquals(0L, plan.getNetBalance().get(PLANK));
    }

    @Test
    void computesExpectedCraftsWithoutMakingChanceYieldAvailableAsSurplus() {
        EntryKey gas = EntryKey.gas("test:hydrogen", 1);
        EntryKey fluid = EntryKey.fluid("test:water", 1);
        CraftingTreePlan plan = planner(new ViewerState(),
                recipe("electrolysis", fluid.withAmount(10), gas.withAmount(3).withChance(0.5),
                        SAWDUST.withAmount(4).withChance(0.25), STICK, PLANK.withChance(0)))
                .plan(gas, 4);
        CraftingTreeNode root = plan.getRoot();
        assertEquals(3, root.getCraftCount());
        assertTrue(root.isProbabilistic());
        assertEquals(0.5, root.getExpectedOutputChance());
        assertEquals(1.5, root.getExpectedOutputPerCraft());
        assertEquals(3.0, root.getExpectedByproducts().get(SAWDUST));
        assertEquals(0.5, plan.getExpectedByproducts().get(gas));
        assertEquals(4.5, plan.getExpectedChanceProduction().get(gas));
        assertEquals(root.getExpectedByproducts(), plan.getExpectedByproducts());
        assertEquals(Collections.singletonMap(STICK, 3L), plan.getSurplusByproducts());
        assertEquals(Collections.singletonMap(STICK, 3L), plan.getTotalProduced());
        assertEquals(-30L, plan.getNetBalance().get(fluid));
        assertFalse(plan.hasCycles());
    }

    @Test
    void combinesGuaranteedAndChanceYieldAndIgnoresZeroChanceProducers() {
        RecipeRecord mixed = recipe("mixed", LOG, PLANK, PLANK.withAmount(2).withChance(0.5));
        CraftingTreePlan plan = planner(new ViewerState(), mixed).plan(PLANK, 4);
        assertEquals(2, plan.getTotalCrafts());
        assertEquals(2L, plan.getTotalProduced().get(PLANK));
        assertTrue(plan.getExpectedByproducts().isEmpty());
        assertTrue(plan.getSurplusByproducts().isEmpty());
        CraftingTreePlan zero = planner(new ViewerState(), recipe("zero", LOG, PLANK.withChance(0))).plan(PLANK, 1);
        assertEquals(Collections.singletonMap(PLANK, -1L), zero.getNetBalance());
    }

    @Test
    void ignoresDisplayOnlyRecipesWithoutOverwritingTheirChance() {
        EntryKey chance = PLANK.withChance(0.5);
        RecipeRecord display = new RecipeRecord("display", "crafting",
                Collections.singletonList(SimpleIngredientNode.of(LOG)), Collections.singletonList(chance),
                Collections.emptyList(), Source.EMI, null, null, 0, 0, null, false);
        CraftingTreePlan plan = planner(new ViewerState(), display).plan(PLANK, 1);
        assertEquals(Collections.singletonMap(PLANK, 1L), plan.getRawIngredients());
        assertTrue(plan.getExpectedChanceProduction().isEmpty());
        assertEquals(chance, display.getOutputs().get(0));
    }

    @Test
    void reusesOnlyGuaranteedByproductsAcrossDomainsAndAccountsForEveryStep() {
        EntryKey coolant = EntryKey.fluid("test:coolant", 1);
        EntryKey heat = EntryKey.custom(EntryDomain.custom("test:heat", "K"), "test:heat", 1, "K");
        EntryKey power = EntryKey.energy("test:power", 1);
        RecipeRecord assembly = new RecipeRecord("assembly", "crafting", Arrays.asList(
                SimpleIngredientNode.of(PLANK), SimpleIngredientNode.of(coolant.withAmount(80)),
                SimpleIngredientNode.of(heat.withAmount(5)), SimpleIngredientNode.of(power.withAmount(5))),
                Collections.singletonList(STICK), Collections.emptyList(), Source.NATIVE, null, null);
        CraftingTreePlan plan = planner(new ViewerState(), assembly,
                recipe("plank", LOG, PLANK, coolant.withAmount(100), heat.withAmount(5),
                        power.withAmount(10).withChance(0.5))).plan(STICK, 1);
        assertEquals(80L, plan.getReusedSurplus().get(coolant));
        assertEquals(5L, plan.getReusedSurplus().get(heat));
        assertEquals(2, plan.getReusedSurplus().size());
        assertEquals(120L, plan.getNetBalance().get(coolant));
        assertEquals(5L, plan.getNetBalance().get(heat));
        assertEquals(-5L, plan.getNetBalance().get(power));
        assertEquals(5.0, plan.getExpectedByproducts().get(power));
        assertEquals(Collections.singletonMap(LOG, 2L), plan.getRawIngredients());
        assertEquals(power, plan.getRoot().getChildren().get(1).getTarget());
        assertTrue(plan.getRoot().getChildren().get(1).isProbabilistic());
        assertEquals(80L, plan.getTotalConsumed().get(coolant));
        assertEquals(200L, plan.getTotalProduced().get(coolant));
    }

    @Test
    void detectsDirectLoopsAndTracksTheirSeedDemand() {
        EntryKey chemical = EntryKey.chemical("test:catalyst", 1);
        CraftingTreePlan plan = planner(new ViewerState(),
                recipe("replication", chemical.withAmount(2), chemical)).plan(chemical, 3);
        assertTrue(plan.hasCycles());
        assertEquals(Collections.singletonList(Arrays.asList(chemical, chemical)), plan.getDetectedCycles());
        assertTrue(plan.getRoot().getChildren().get(0).isCycleDetected());
        assertEquals(6L, plan.getTotalConsumed().get(chemical));
        assertEquals(3L, plan.getTotalProduced().get(chemical));
        assertEquals(-3L, plan.getNetBalance().get(chemical));
        assertThrows(UnsupportedOperationException.class, () -> plan.getDetectedCycles().get(0).clear());
    }

    @Test
    void consumesPlankSurplusInTheStickBranch() {
        EntryKey shovel = EntryKey.item("wooden_shovel", 1);
        RecipeRecord shovelRecipe = new RecipeRecord("shovel", "crafting", Arrays.asList(
                new SimpleIngredientNode(Collections.singletonList(PLANK)),
                new SimpleIngredientNode(Collections.singletonList(STICK.withAmount(2)))),
                Collections.singletonList(shovel), Collections.emptyList(), RecipeRecord.Source.NATIVE, null, null);
        CraftingTreePlanner planner = planner(new ViewerState(), shovelRecipe,
                recipe("planks", LOG, PLANK.withAmount(4)), recipe("sticks", PLANK.withAmount(2), STICK.withAmount(4)));

        CraftingTreePlan plan = planner.plan(shovel, 1);
        assertEquals(Collections.singletonMap(LOG, 1L), plan.getRawIngredients());
        assertEquals(3, plan.getTotalCrafts());
        assertEquals(1L, plan.getSurplusByproducts().get(PLANK));
        assertEquals(2L, plan.getSurplusByproducts().get(STICK));
        assertTrue(plan.getRoot().getChildren().get(1).getChildren().isEmpty());

        CraftingTreePlan largerPlan = planner.plan(shovel, 3);
        assertEquals(Collections.singletonMap(LOG, 2L), largerPlan.getRawIngredients());
        assertEquals(1L, largerPlan.getSurplusByproducts().get(PLANK));
    }

    @Test
    void handlesRawTargetsAndRejectsNonpositiveBatches() {
        CraftingTreePlanner planner = planner(new ViewerState());
        assertEquals(Collections.singletonMap(LOG, 3L), planner.plan(LOG, 3).getRawIngredients());
        assertEquals(0, planner.plan(LOG, 3).getTotalCrafts());
        assertThrows(IllegalArgumentException.class, () -> planner.plan(LOG, 0));
    }

    @Test
    void resolvesAChainAcrossAllFourSources() {
        EntryKey finished = EntryKey.item("test:finished", 1);
        RecipeRecord rei = recipe("planks", Source.REI, LOG, PLANK.withAmount(4));
        RecipeRecord jei = recipe("sticks", Source.JEI, PLANK, STICK);
        RecipeRecord emi = recipe("sawdust", Source.EMI, STICK, SAWDUST);
        RecipeRecord nativeRecipe = recipe("finish", SAWDUST, finished);

        CraftingTreePlan plan = planner(new ViewerState(), jei, rei, emi, nativeRecipe).plan(finished, 2);
        assertEquals(7, plan.getTotalCrafts());
        assertEquals(Collections.singletonMap(LOG, 1L), plan.getRawIngredients());
        assertEquals(Collections.singletonMap(PLANK, 2L), plan.getSurplusByproducts());
        CraftingTreeNode node = plan.getRoot();
        for (RecipeRecord recipe : Arrays.asList(nativeRecipe, emi, jei, rei)) {
            assertEquals(recipe, node.getRecipe());
            node = node.getChildren().get(0);
        }
        assertNull(node.getRecipe());
    }

    @Test
    void usesSourcePriorityUnlessOverrideOrCycleRequiresAnotherProducer() {
        RecipeRecord rei = recipe("rei", Source.REI, LOG, PLANK);
        RecipeRecord jei = recipe("jei", Source.JEI, LOG, PLANK);
        RecipeRecord emi = recipe("emi", Source.EMI, LOG, PLANK);
        RecipeRecord nativeCycle = recipe("native", PLANK, PLANK);
        RecipeIndex index = new RecipeIndex(Arrays.asList(rei, jei, emi, nativeCycle));
        ViewerState state = new ViewerState();
        CraftingTreePlanner planner = new CraftingTreePlanner(index, state);
        assertEquals(emi, planner.plan(PLANK, 1).getRoot().getRecipe());
        assertEquals(Collections.singletonMap(LOG, 1L), planner.plan(PLANK, 1).getRawIngredients());
        assertEquals(jei, planner(new ViewerState(), rei, jei).plan(PLANK, 1).getRoot().getRecipe());
        RecipeRecord nativeRecipe = recipe("native", LOG, PLANK);
        assertEquals(nativeRecipe, planner(new ViewerState(), rei, jei, emi, nativeRecipe)
                .plan(PLANK, 1).getRoot().getRecipe());

        SourcePriority priority = new SourcePriority(Arrays.asList(Source.REI, Source.JEI, Source.EMI, Source.NATIVE));
        assertEquals(rei, new CraftingTreePlanner(index, state, priority).plan(PLANK, 1).getRoot().getRecipe());
        state.setDefaultRecipe(PLANK, "jei");
        assertEquals(jei, planner.plan(PLANK, 1).getRoot().getRecipe());
    }

    @Test
    void keepsExactTaggedOutputAheadOfHigherPriorityBaseFallback() {
        EntryKey tagged = new EntryKey(EntryKey.Type.ITEM, PLANK.getId(), "tag", 1, 1);
        RecipeRecord exact = recipe("exact", Source.REI, STICK, tagged);
        RecipeRecord base = recipe("base", LOG, PLANK);
        assertEquals(exact, planner(new ViewerState(), base, exact).plan(tagged, 1).getRoot().getRecipe());
    }

    @Test
    void ignoresInfoPagesAsCraftingStepsAndByproducts() {
        List<EntryKey> entries = Arrays.asList(PLANK, SAWDUST);
        RecipeRecord info = new RecipeRecord("info", "ingredient_info", Collections.emptyList(),
                entries, entries, RecipeRecord.Source.JEI, null, null);
        ViewerState state = new ViewerState();
        state.setDefaultRecipe(PLANK, "info");

        CraftingTreePlan infoOnly = planner(state, info).plan(PLANK, 3);
        assertNull(infoOnly.getRoot().getRecipe());
        assertEquals(Collections.singletonMap(PLANK, 3L), infoOnly.getRawIngredients());
        assertEquals(0, infoOnly.getTotalCrafts());
        assertTrue(infoOnly.getSurplusByproducts().isEmpty());

        RecipeRecord crafting = recipe("planks", LOG, PLANK);
        CraftingTreePlan craftable = planner(state, info, crafting).plan(PLANK, 1);
        assertEquals(crafting, craftable.getRoot().getRecipe());
        assertEquals(Collections.singletonMap(LOG, 1L), craftable.getRawIngredients());
        assertTrue(craftable.getSurplusByproducts().isEmpty());
    }

    @Test
    void plansTaggedTargetsFromBaseOutputsAndInheritsBaseOverrides() {
        EntryKey tagged = new EntryKey(EntryKey.Type.ITEM, PLANK.getId(), "tag", 1, 1);
        RecipeRecord base = recipe("base", LOG, PLANK.withAmount(2));
        RecipeRecord exact = recipe("exact", STICK, PLANK.withAmount(2), tagged);
        ViewerState state = new ViewerState();

        CraftingTreePlan baseOnly = planner(state, base).plan(tagged, 1);
        assertEquals(Collections.singletonMap(LOG, 1L), baseOnly.getRawIngredients());
        assertEquals(Collections.singletonMap(PLANK, 1L), baseOnly.getSurplusByproducts());

        CraftingTreePlanner planner = planner(state, base, exact);
        state.setDefaultRecipe(PLANK, "base");
        CraftingTreePlan inherited = planner.plan(tagged, 3);
        assertEquals("base", inherited.getRoot().getRecipe().getRecipeId());
        assertEquals(2, inherited.getRoot().getCraftCount());
        assertEquals(Collections.singletonMap(PLANK, 1L), inherited.getSurplusByproducts());

        state.setDefaultRecipe(tagged, "exact");
        CraftingTreePlan overridden = planner.plan(tagged, 3);
        assertEquals("exact", overridden.getRoot().getRecipe().getRecipeId());
        assertEquals(3, overridden.getRoot().getCraftCount());
        assertEquals(Collections.singletonMap(PLANK, 6L), overridden.getSurplusByproducts());

        assertEquals(Collections.singletonMap(tagged, 1L),
                planner(new ViewerState()).plan(tagged, 1).getRawIngredients());
    }

    private static CraftingTreePlanner planner(ViewerState state, RecipeRecord... records) {
        return new CraftingTreePlanner(new RecipeIndex(Arrays.asList(records)), state);
    }

    private static RecipeRecord recipe(String id, EntryKey input, EntryKey... output) {
        return recipe(id, Source.NATIVE, input, output);
    }

    private static RecipeRecord recipe(String id, Source source, EntryKey input, EntryKey... output) {
        List<IngredientNode> inputs = Collections.singletonList(new SimpleIngredientNode(Collections.singletonList(input)));
        return new RecipeRecord(id, "crafting", inputs, Arrays.asList(output), Collections.emptyList(),
                source, null, null);
    }
}
