package io.github.codeonigiri.urv.legacy1710.platform;

import io.github.codeonigiri.urv.ir.EntryKey;
import io.github.codeonigiri.urv.ir.IngredientNode;
import io.github.codeonigiri.urv.ir.RecipeRecord;

import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

final class LegacyRecipeIds {
    private LegacyRecipeIds() {}

    static RecipeRecord assign(RecipeRecord recipe) {
        if (recipe.getRecipeId() != null) return recipe;
        List<String> inputs = new ArrayList<>();
        for (IngredientNode input : recipe.getInputs()) inputs.add(signature(input.getAlternatives()).toString());
        Collections.sort(inputs);
        String key = recipe.getCategoryId() + inputs + signature(recipe.getOutputs());
        String id = "universal_recipe_viewer:legacy/" + UUID.nameUUIDFromBytes(key.getBytes(StandardCharsets.UTF_8));
        return new RecipeRecord(id, recipe.getCategoryId(), recipe.getInputs(), recipe.getOutputs(),
                recipe.getCatalysts(), recipe.getSource(), recipe.getLayout(), recipe.getTransferKey(),
                recipe.getDurationTicks(), recipe.getEnergyCost(), recipe.getEnergyUnit(), recipe.supportsCraftingTree());
    }

    private static List<String> signature(List<EntryKey> entries) {
        List<String> keys = new ArrayList<>(entries.size());
        for (EntryKey entry : entries) {
            keys.add(entry.getType() + ":" + entry.identityKey().withAmount(entry.getAmount()));
        }
        Collections.sort(keys);
        return keys;
    }
}
