package io.github.codeonigiri.urv.spi;

import io.github.codeonigiri.urv.ir.RecipeRecord;

public interface RecipeSourceSpi {
    Iterable<RecipeRecord> getRecipes();
}
