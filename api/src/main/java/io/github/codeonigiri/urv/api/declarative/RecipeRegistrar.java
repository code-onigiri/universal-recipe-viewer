package io.github.codeonigiri.urv.api.declarative;

import io.github.codeonigiri.urv.ir.RecipeRecord;

public interface RecipeRegistrar {
    void register(RecipeRecord recipe);
}
