package io.github.codeonigiri.urv.dedup;

import io.github.codeonigiri.urv.ir.RecipeRecord;
import io.github.codeonigiri.urv.spi.RecipeSourceSpi;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Objects;

public final class SandboxedRecipeSource implements RecipeSourceSpi {
    private final String sourceName;
    private final String context;
    private final RecipeSourceSpi delegate;
    private List<SandboxFailure> failures = Collections.emptyList();

    public SandboxedRecipeSource(String sourceName, String context, RecipeSourceSpi delegate) {
        this.sourceName = Objects.requireNonNull(sourceName, "sourceName");
        this.context = Objects.requireNonNull(context, "context");
        this.delegate = Objects.requireNonNull(delegate, "delegate");
    }

    @Override
    public List<RecipeRecord> getRecipes() {
        failures = Collections.emptyList();
        List<RecipeRecord> collected = new ArrayList<>();
        try {
            for (RecipeRecord recipe : delegate.getRecipes()) {
                collected.add(Objects.requireNonNull(recipe, "recipe"));
            }
        } catch (Throwable exception) {
            failures = Collections.singletonList(new SandboxFailure(sourceName, context, exception));
        }
        return collected;
    }

    public List<SandboxFailure> getFailures() {
        return failures;
    }
}
