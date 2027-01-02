package io.github.codeonigiri.urv.legacy1122.plugin;

import io.github.codeonigiri.urv.api.UniversalRecipePlugin;
import io.github.codeonigiri.urv.api.declarative.RecipeRegistrar;
import io.github.codeonigiri.urv.ir.RecipeRecord;
import org.junit.jupiter.api.Test;

import java.util.Collections;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.StreamSupport;

import static org.junit.jupiter.api.Assertions.*;

public final class LegacyPluginManagerTest {
    @Test
    void combinesServiceAndProgrammaticRecipesAndInvalidatesCachedData() {
        assertTrue(recipeIds().contains("test:service"));
        LegacyPluginManager.register(registrar -> registrar.register(recipe("test:programmatic")));
        List<String> recipes = recipeIds();
        assertTrue(recipes.contains("test:service"));
        assertTrue(recipes.contains("test:programmatic"));
        assertTrue(LegacyPluginManager.getPluginData().getFailures().isEmpty());
    }

    private static List<String> recipeIds() {
        return StreamSupport.stream(LegacyPluginManager.recipeSource().getRecipes().spliterator(), false)
                .map(RecipeRecord::getRecipeId).collect(Collectors.toList());
    }

    private static RecipeRecord recipe(String id) {
        return new RecipeRecord(id, "test:category", Collections.emptyList(), Collections.emptyList(),
                Collections.emptyList(), RecipeRecord.Source.NATIVE, null, null);
    }

    public static final class ServicePlugin implements UniversalRecipePlugin {
        @Override
        public void registerRecipes(RecipeRegistrar registrar) {
            registrar.register(recipe("test:service"));
        }
    }
}
