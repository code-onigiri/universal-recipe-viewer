package io.github.codeonigiri.urv.api.declarative;

import io.github.codeonigiri.urv.dedup.SandboxFailure;
import io.github.codeonigiri.urv.ir.EntryDomain;
import io.github.codeonigiri.urv.ir.RecipeRecord;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

public final class PluginData {
    private final List<CategoryDefinition> categories;
    private final List<EntryDomain> domains;
    private final List<RecipeRecord> recipes;
    private final List<TransferDefinition> transfers;
    private final List<SandboxFailure> failures;

    PluginData(List<CategoryDefinition> categories, List<RecipeRecord> recipes,
               List<TransferDefinition> transfers, List<SandboxFailure> failures, List<EntryDomain> domains) {
        this.categories = immutableCopy(categories);
        this.recipes = immutableCopy(recipes);
        this.transfers = immutableCopy(transfers);
        this.failures = immutableCopy(failures);
        this.domains = immutableCopy(domains);
    }

    public List<CategoryDefinition> getCategories() { return categories; }
    public List<RecipeRecord> getRecipes() { return recipes; }
    public List<TransferDefinition> getTransfers() { return transfers; }
    public List<SandboxFailure> getFailures() { return failures; }
    public List<EntryDomain> getDomains() { return domains; }

    private static <T> List<T> immutableCopy(List<T> items) {
        return Collections.unmodifiableList(new ArrayList<>(items));
    }
}
