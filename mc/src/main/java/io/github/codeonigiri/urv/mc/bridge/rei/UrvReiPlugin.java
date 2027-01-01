package io.github.codeonigiri.urv.mc.bridge.rei;

import io.github.codeonigiri.urv.mc.exporter.ReiPluginExporter;
import me.shedaniel.rei.api.client.plugins.REIClientPlugin;
import me.shedaniel.rei.api.client.registry.category.CategoryRegistry;
import me.shedaniel.rei.api.client.registry.display.DisplayRegistry;
import me.shedaniel.rei.api.client.registry.transfer.TransferHandlerRegistry;
import me.shedaniel.rei.api.common.plugins.PluginManager;
import me.shedaniel.rei.api.common.registry.ReloadStage;

//? if !fabric {
/*import me.shedaniel.rei.forge.REIPluginClient;

@REIPluginClient
*///?}
public final class UrvReiPlugin implements REIClientPlugin {
    private final ReiScreenBridge bridge = new ReiScreenBridge();
    private final ReiPluginExporter exporter = new ReiPluginExporter();

    @Override
    public void registerCategories(CategoryRegistry registry) {
        exporter.registerCategories(registry);
    }

    @Override
    public void registerDisplays(DisplayRegistry registry) {
        exporter.registerDisplays(registry);
    }

    @Override
    public void registerTransferHandlers(TransferHandlerRegistry registry) {
        exporter.registerTransferHandlers(registry);
    }

    @Override
    public void postStage(PluginManager<REIClientPlugin> manager, ReloadStage stage) {
        if (stage == ReloadStage.END) {
            bridge.reloaded();
            ReiBridgeState.register(bridge);
        }
    }
}
