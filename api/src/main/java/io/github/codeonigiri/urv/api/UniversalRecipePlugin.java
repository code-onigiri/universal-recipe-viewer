package io.github.codeonigiri.urv.api;

import io.github.codeonigiri.urv.api.declarative.CategoryRegistrar;
import io.github.codeonigiri.urv.api.declarative.DomainRegistrar;
import io.github.codeonigiri.urv.api.declarative.RecipeRegistrar;
import io.github.codeonigiri.urv.api.declarative.TransferRegistrar;

public interface UniversalRecipePlugin {
    default String getPluginId() {
        return getClass().getName();
    }

    default void registerCategories(CategoryRegistrar registrar) {
    }

    default void registerDomains(DomainRegistrar registrar) {
    }

    void registerRecipes(RecipeRegistrar registrar);

    default void registerTransfers(TransferRegistrar registrar) {
    }
}
