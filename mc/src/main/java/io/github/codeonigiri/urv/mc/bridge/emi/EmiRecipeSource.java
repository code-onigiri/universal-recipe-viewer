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
        List<EntryKey> remainders = new ArrayList<>();
        List<EntryKey> reusable = new ArrayList<>();
        for (EmiIngredient input : recipe.getInputs()) {
            List<EntryKey> alternatives = ingredients.keys(input);
            if (!alternatives.isEmpty() && !collectRemainders(input, remainders, reusable)) {
                inputs.add(new SimpleIngredientNode(alternatives));
            }
        }
        List<EntryKey> outputs = new ArrayList<>();
        for (var output : recipe.getOutputs()) outputs.addAll(ingredients.keys(output));
        outputs.addAll(remainders);
        if (!recipe.supportsRecipeTree()) {
            outputs = outputs.stream().map(EmiRecipeSource::displayOnly).toList();
        }
        for (var catalyst : recipe.getCatalysts()) reusable.addAll(ingredients.keys(catalyst));
        reusable.addAll(workstations.computeIfAbsent(category, key -> current.getWorkstations(key).stream()
                .flatMap(workstation -> ingredients.keys(workstation).stream()).toList()));
        List<EntryKey> catalysts = reusable.stream().distinct().toList();
        var layout = new EmiDelegateLayout(recipe, ingredients, category.getName().getString());
        String recipeId = id == null ? null : id.toString();
        return new RecipeRecord(recipeId, category.getId().toString(), inputs, outputs, catalysts,
                RecipeRecord.Source.EMI, layout, recipeId);
    }

    private boolean collectRemainders(EmiIngredient input, List<EntryKey> remainders, List<EntryKey> reusable) {
        var stacks = input.getEmiStacks().stream().filter(stack -> !stack.isEmpty()).toList();
        var returned = new LinkedHashMap<EntryKey, Integer>();
        boolean allReusable = !stacks.isEmpty();
        for (var stack : stacks) {
            var remainder = stack.getRemainder();
            if (remainder.isEmpty()) {
                allReusable = false;
                continue;
            }
            EntryKey original = ingredients.keys(stack).get(0);
            EntryKey returnedKey = ingredients.keys(remainder).get(0);
            allReusable &= original.baseIdentityKey().equals(returnedKey.baseIdentityKey())
                    && returnedKey.getAmount() >= input.getAmount() && returnedKey.getChance() >= 1;
            returned.merge(returnedKey, 1, Integer::sum);
        }
        if (allReusable) {
            reusable.addAll(ingredients.keys(input));
        } else {
            returned.forEach((key, count) -> remainders.add(count == stacks.size() ? key : displayOnly(key)));
        }
        return allReusable;
    }

    private static EntryKey displayOnly(EntryKey output) {
        return output.getChance() < 1 ? output : new EntryKey(output.getType(), output.getId(),
                output.getCanonicalTagHash(), output.getAmount(), 0);
    }
}
