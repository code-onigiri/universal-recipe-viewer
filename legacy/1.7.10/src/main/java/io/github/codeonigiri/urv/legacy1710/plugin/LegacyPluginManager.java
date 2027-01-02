package io.github.codeonigiri.urv.legacy1710.plugin;

import io.github.codeonigiri.urv.api.UniversalRecipePlugin;
import io.github.codeonigiri.urv.api.declarative.PluginData;
import io.github.codeonigiri.urv.api.declarative.UniversalPluginRegistry;
import io.github.codeonigiri.urv.dedup.SandboxFailure;
import io.github.codeonigiri.urv.spi.RecipeSourceSpi;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

public final class LegacyPluginManager {
    private static final Logger LOGGER = LogManager.getLogger(LegacyPluginManager.class);
    private static final UniversalPluginRegistry REGISTRY = new UniversalPluginRegistry();
    private static PluginData data;

    private LegacyPluginManager() {
    }

    public static synchronized void register(UniversalRecipePlugin plugin) {
        REGISTRY.register(plugin);
        data = null;
    }

    public static synchronized PluginData getPluginData() {
        if (data == null) {
            data = REGISTRY.collect(LegacyPluginManager.class.getClassLoader());
            for (SandboxFailure failure : data.getFailures()) {
                LOGGER.warn("Could not collect URV plugin {} ({})", failure.getSourceName(),
                        failure.getContext(), failure.getException());
            }
        }
        return data;
    }

    public static RecipeSourceSpi recipeSource() {
        return () -> getPluginData().getRecipes();
    }
}
