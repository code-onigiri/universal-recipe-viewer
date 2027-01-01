package io.github.codeonigiri.urv.api;

import io.github.codeonigiri.urv.api.declarative.RecipeRegistrar;

public interface UniversalRecipePlugin {
    void registerRecipes(RecipeRegistrar registrar);
}
