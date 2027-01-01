package io.github.codeonigiri.urv.mc.exporter;

import io.github.codeonigiri.urv.api.UniversalRecipePlugin;
import io.github.codeonigiri.urv.api.declarative.PluginData;
import io.github.codeonigiri.urv.api.declarative.UniversalPluginRegistry;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

//? if fabric {
import net.fabricmc.loader.api.FabricLoader;
//?}

public final class UrvPluginManager {
    private static final Logger LOGGER = LoggerFactory.getLogger(UrvPluginManager.class);
    private static final UniversalPluginRegistry REGISTRY = new UniversalPluginRegistry();
    private static boolean discovered;
    private static PluginData data;

    private UrvPluginManager() {
    }

    public static synchronized void register(UniversalRecipePlugin plugin) {
        REGISTRY.register(plugin);
        data = null;
    }

    public static synchronized PluginData getPluginData() {
        if (!discovered) {
            discovered = true;
            if (Boolean.getBoolean("urv.examplePlugin")) REGISTRY.register(new ExampleUniversalRecipePlugin());
            //? if fabric {
            for (var entrypoint : FabricLoader.getInstance().getEntrypointContainers(
                    "universal_recipe_viewer", UniversalRecipePlugin.class)) {
                try {
                    REGISTRY.register(entrypoint.getEntrypoint());
                } catch (RuntimeException | LinkageError error) {
                    LOGGER.warn("Could not load URV plugin from {}", entrypoint.getProvider().getMetadata().getId(), error);
                }
            }
            //?}
        }
        if (data == null) {
            data = REGISTRY.collect();
            for (var failure : data.getFailures()) {
                LOGGER.warn("Could not collect URV plugin {} ({})", failure.getSourceName(), failure.getContext(),
                        failure.getException());
            }
        }
        return data;
    }
}
