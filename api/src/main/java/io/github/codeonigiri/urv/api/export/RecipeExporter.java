package io.github.codeonigiri.urv.api.export;

import io.github.codeonigiri.urv.ir.RecipeRecord;

public interface RecipeExporter {
    void export(RecipeRecord recipe);
}
