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
    private final List<ExclusionZoneDefinition> exclusionZones;
    private final List<GhostSlotDefinition> ghostSlots;
    private final List<ClickAreaDefinition> clickAreas;
    private final List<SandboxFailure> failures;

    PluginData(List<CategoryDefinition> categories, List<RecipeRecord> recipes,
               List<TransferDefinition> transfers, List<SandboxFailure> failures, List<EntryDomain> domains,
               List<ExclusionZoneDefinition> exclusionZones, List<GhostSlotDefinition> ghostSlots,
               List<ClickAreaDefinition> clickAreas) {
        this.categories = immutableCopy(categories);
        this.recipes = immutableCopy(recipes);
        this.transfers = immutableCopy(transfers);
        this.failures = immutableCopy(failures);
        this.domains = immutableCopy(domains);
        this.exclusionZones = immutableCopy(exclusionZones);
        this.ghostSlots = immutableCopy(ghostSlots);
        this.clickAreas = immutableCopy(clickAreas);
    }

    public List<CategoryDefinition> getCategories() { return categories; }
    public List<RecipeRecord> getRecipes() { return recipes; }
    public List<TransferDefinition> getTransfers() { return transfers; }
    public List<SandboxFailure> getFailures() { return failures; }
    public List<EntryDomain> getDomains() { return domains; }
    public List<ExclusionZoneDefinition> getExclusionZones() { return exclusionZones; }
    public List<GhostSlotDefinition> getGhostSlots() { return ghostSlots; }
    public List<ClickAreaDefinition> getClickAreas() { return clickAreas; }

    private static <T> List<T> immutableCopy(List<T> items) {
        return Collections.unmodifiableList(new ArrayList<>(items));
    }
}
