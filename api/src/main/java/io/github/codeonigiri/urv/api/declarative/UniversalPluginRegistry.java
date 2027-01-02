package io.github.codeonigiri.urv.api.declarative;

import io.github.codeonigiri.urv.api.UniversalRecipePlugin;
import io.github.codeonigiri.urv.dedup.CategoryNormalizer;
import io.github.codeonigiri.urv.dedup.SandboxFailure;
import io.github.codeonigiri.urv.ir.EntryDomain;
import io.github.codeonigiri.urv.ir.EntryKey;
import io.github.codeonigiri.urv.ir.RecipeRecord;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.ServiceConfigurationError;
import java.util.ServiceLoader;

public final class UniversalPluginRegistry {
    private final List<UniversalRecipePlugin> plugins = new ArrayList<>();

    public UniversalPluginRegistry register(UniversalRecipePlugin plugin) {
        plugins.add(Objects.requireNonNull(plugin, "plugin"));
        return this;
    }

    public PluginData collect() {
        return collect(Thread.currentThread().getContextClassLoader());
    }

    public PluginData collect(ClassLoader loader) {
        Collector collector = new Collector();
        for (UniversalRecipePlugin plugin : new ArrayList<>(plugins)) collector.collect(plugin);
        Iterator<UniversalRecipePlugin> services = ServiceLoader
                .load(UniversalRecipePlugin.class, loader).iterator();
        while (true) {
            UniversalRecipePlugin service;
            try {
                if (!services.hasNext()) break;
                service = services.next();
            } catch (ServiceConfigurationError | LinkageError exception) {
                collector.failures.add(new SandboxFailure(UniversalRecipePlugin.class.getName(),
                        "ServiceLoader", exception));
                continue;
            }
            collector.collect(service);
        }
        return new PluginData(collector.categories, collector.recipesWithCategoryCatalysts(),
                collector.transfers, collector.failures, collector.domains, collector.exclusionZones,
                collector.ghostSlots, collector.clickAreas);
    }

    private static final class Collector {
        private final List<CategoryDefinition> categories = new ArrayList<>();
        private final List<EntryDomain> domains = new ArrayList<>();
        private final List<RecipeRecord> recipes = new ArrayList<>();
        private final List<TransferDefinition> transfers = new ArrayList<>();
        private final List<ExclusionZoneDefinition> exclusionZones = new ArrayList<>();
        private final List<GhostSlotDefinition> ghostSlots = new ArrayList<>();
        private final List<ClickAreaDefinition> clickAreas = new ArrayList<>();
        private final List<SandboxFailure> failures = new ArrayList<>();

        private List<RecipeRecord> recipesWithCategoryCatalysts() {
            Map<String, List<EntryKey>> byCategory = new LinkedHashMap<>();
            for (CategoryDefinition category : categories) {
                if (!category.getCatalysts().isEmpty()) {
                    byCategory.computeIfAbsent(CategoryNormalizer.normalize(category.getId()), key -> new ArrayList<>())
                            .addAll(category.getCatalysts());
                }
            }
            List<RecipeRecord> result = new ArrayList<>(recipes.size());
            for (RecipeRecord recipe : recipes) {
                List<EntryKey> inherited = byCategory.get(CategoryNormalizer.normalize(recipe.getCategoryId()));
                result.add(inherited == null || recipe.getSource() != RecipeRecord.Source.NATIVE
                        ? recipe : withCatalysts(recipe, inherited));
            }
            return result;
        }

        private static RecipeRecord withCatalysts(RecipeRecord recipe, List<EntryKey> inherited) {
            Map<EntryKey, EntryKey> distinct = new LinkedHashMap<>();
            for (EntryKey key : recipe.getCatalysts()) distinct.putIfAbsent(key.identityKey(), key);
            for (EntryKey key : inherited) distinct.putIfAbsent(key.identityKey(), key);
            List<EntryKey> catalysts = new ArrayList<>(distinct.values());
            if (catalysts.equals(recipe.getCatalysts())) return recipe;
            return new RecipeRecord(recipe.getRecipeId(), recipe.getCategoryId(), recipe.getInputs(),
                    recipe.getOutputs(), catalysts, recipe.getSource(), recipe.getLayout(), recipe.getTransferKey(),
                    recipe.getDurationTicks(), recipe.getEnergyCost(), recipe.getEnergyUnit(),
                    recipe.supportsCraftingTree());
        }

        private void collect(UniversalRecipePlugin plugin) {
            String className = plugin.getClass().getName();
            String id;
            try {
                id = Objects.requireNonNull(plugin.getPluginId(), "pluginId");
            } catch (VirtualMachineError | ThreadDeath fatal) {
                throw fatal;
            } catch (Throwable exception) {
                failures.add(new SandboxFailure(className, "getPluginId", exception));
                id = className;
            }
            run(id, "registerDomains", () -> plugin.registerDomains(
                    domain -> domains.add(Objects.requireNonNull(domain, "domain"))));
            run(id, "registerCategories", () -> plugin.registerCategories(
                    category -> categories.add(Objects.requireNonNull(category, "category"))));
            run(id, "registerRecipes", () -> plugin.registerRecipes(
                    recipe -> recipes.add(Objects.requireNonNull(recipe, "recipe"))));
            run(id, "registerTransfers", () -> plugin.registerTransfers(
                    transfer -> transfers.add(Objects.requireNonNull(transfer, "transfer"))));
            run(id, "registerExclusionZones", () -> plugin.registerExclusionZones(
                    zone -> exclusionZones.add(Objects.requireNonNull(zone, "exclusionZone"))));
            run(id, "registerGhostSlots", () -> plugin.registerGhostSlots(
                    slot -> ghostSlots.add(Objects.requireNonNull(slot, "ghostSlot"))));
            run(id, "registerClickAreas", () -> plugin.registerClickAreas(
                    area -> clickAreas.add(Objects.requireNonNull(area, "clickArea"))));
        }

        private void run(String pluginId, String context, Runnable registration) {
            try {
                registration.run();
            } catch (VirtualMachineError | ThreadDeath fatal) {
                throw fatal;
            } catch (Throwable exception) {
                failures.add(new SandboxFailure(pluginId, context, exception));
            }
        }
    }
}
