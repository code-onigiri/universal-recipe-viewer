package io.github.codeonigiri.urv.api.declarative;

import io.github.codeonigiri.urv.api.UniversalRecipePlugin;
import io.github.codeonigiri.urv.dedup.SandboxFailure;
import io.github.codeonigiri.urv.ir.RecipeRecord;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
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
        return new PluginData(collector.categories, collector.recipes, collector.transfers, collector.failures);
    }

    private static final class Collector {
        private final List<CategoryDefinition> categories = new ArrayList<>();
        private final List<RecipeRecord> recipes = new ArrayList<>();
        private final List<TransferDefinition> transfers = new ArrayList<>();
        private final List<SandboxFailure> failures = new ArrayList<>();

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
            run(id, "registerCategories", () -> plugin.registerCategories(
                    category -> categories.add(Objects.requireNonNull(category, "category"))));
            run(id, "registerRecipes", () -> plugin.registerRecipes(
                    recipe -> recipes.add(Objects.requireNonNull(recipe, "recipe"))));
            run(id, "registerTransfers", () -> plugin.registerTransfers(
                    transfer -> transfers.add(Objects.requireNonNull(transfer, "transfer"))));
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
