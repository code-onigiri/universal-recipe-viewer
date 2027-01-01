package io.github.codeonigiri.urv.mc.bridge.emi;

import dev.emi.emi.api.recipe.EmiRecipe;
import dev.emi.emi.api.recipe.EmiRecipeCategory;
import dev.emi.emi.api.recipe.EmiRecipeManager;
import dev.emi.emi.api.stack.EmiIngredient;
import io.github.codeonigiri.urv.dedup.SandboxedRecipeSource;
import io.github.codeonigiri.urv.ir.EntryKey;
import io.github.codeonigiri.urv.ir.IngredientNode;
import io.github.codeonigiri.urv.ir.RecipeRecord;
import io.github.codeonigiri.urv.ir.SimpleIngredientNode;
import io.github.codeonigiri.urv.mc.exporter.ExportedEmiRecipe;
import io.github.codeonigiri.urv.spi.RecipeSourceSpi;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

final class EmiRecipeSource implements RecipeSourceSpi {
    static final Logger LOGGER = LoggerFactory.getLogger(EmiRecipeSource.class);

    private final EmiIngredients ingredients;
    private final Supplier<EmiRecipeManager> manager;

    EmiRecipeSource(EmiIngredients ingredients, Supplier<EmiRecipeManager> manager) {
        this.ingredients = ingredients;
        this.manager = manager;
    }

    @Override
    public Iterable<RecipeRecord> getRecipes() {
        ingredients.clearRecipeStacks();
        EmiRecipeManager current = manager.get();
        if (current == null) return List.of();
        List<RecipeRecord> records = new ArrayList<>();
        Map<EmiRecipeCategory, List<EntryKey>> workstations = new LinkedHashMap<>();
        for (EmiRecipe recipe : current.getRecipes()) {
            if (recipe instanceof ExportedEmiRecipe) continue;
            var sandbox = new SandboxedRecipeSource("EMI", recipe.getClass().getName(),
                    () -> List.of(toRecord(recipe, current, workstations)));
            records.addAll(sandbox.getRecipes());
            for (var failure : sandbox.getFailures()) {
                LOGGER.warn("Could not import {} recipe from {}", failure.getSourceName(), failure.getContext(),
                        failure.getException());
            }
        }
        return records;
    }

    private RecipeRecord toRecord(EmiRecipe recipe, EmiRecipeManager current,
                                  Map<EmiRecipeCategory, List<EntryKey>> workstations) {
        var category = recipe.getCategory();
        var id = recipe.getId();
        List<IngredientNode> inputs = new ArrayList<>();
        List<EntryKey> outputs = new ArrayList<>();
        for (var output : recipe.getOutputs()) outputs.addAll(ingredients.keys(output));
        for (EmiIngredient input : recipe.getInputs()) {
            List<EntryKey> alternatives = ingredients.keys(input);
            if (!alternatives.isEmpty()) {
                inputs.add(new SimpleIngredientNode(alternatives));
                collectRemainders(input, outputs);
            }
        }
        if (!recipe.supportsRecipeTree()) {
            outputs = outputs.stream().map(EmiRecipeSource::displayOnly).toList();
        }
        List<EntryKey> catalysts = new ArrayList<>();
        for (var catalyst : recipe.getCatalysts()) catalysts.addAll(ingredients.keys(catalyst));
        catalysts.addAll(workstations.computeIfAbsent(category, key -> current.getWorkstations(key).stream()
                .flatMap(workstation -> ingredients.keys(workstation).stream()).toList()));
        var layout = new EmiDelegateLayout(recipe, ingredients, category.getName().getString());
        String recipeId = id == null ? null : id.toString();
        return new RecipeRecord(recipeId, category.getId().toString(), inputs, outputs,
                catalysts.stream().distinct().toList(), RecipeRecord.Source.EMI, layout, recipeId);
    }

    private void collectRemainders(EmiIngredient input, List<EntryKey> outputs) {
        var stacks = input.getEmiStacks().stream().filter(stack -> !stack.isEmpty()).toList();
        var returned = new LinkedHashMap<EntryKey, Integer>();
        for (var stack : stacks) {
            var remainder = stack.getRemainder();
            if (remainder.isEmpty()) continue;
            EntryKey original = ingredients.keys(stack).get(0);
            EntryKey returnedKey = ingredients.keys(remainder).get(0);
            if (original.baseIdentityKey().equals(returnedKey.baseIdentityKey())) {
                returned.merge(returnedKey, 1, Integer::sum);
            }
        }
        returned.forEach((key, count) -> outputs.add(count == stacks.size() ? key : displayOnly(key)));
    }

    private static EntryKey displayOnly(EntryKey output) {
        return output.getChance() < 1 ? output : new EntryKey(output.getType(), output.getId(),
                output.getCanonicalTagHash(), output.getAmount(), 0);
    }
}
