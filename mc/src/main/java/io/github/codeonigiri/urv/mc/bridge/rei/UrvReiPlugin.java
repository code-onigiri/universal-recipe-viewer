package io.github.codeonigiri.urv.mc.bridge.rei;

import me.shedaniel.rei.api.client.plugins.REIClientPlugin;
import me.shedaniel.rei.api.common.plugins.PluginManager;
import me.shedaniel.rei.api.common.registry.ReloadStage;

//? if !fabric {
/*import me.shedaniel.rei.forge.REIPluginClient;

@REIPluginClient
*///?}
public final class UrvReiPlugin implements REIClientPlugin {
    private final ReiScreenBridge bridge = new ReiScreenBridge();

    @Override
    public void postStage(PluginManager<REIClientPlugin> manager, ReloadStage stage) {
        if (stage == ReloadStage.END) {
            bridge.reloaded();
            ReiBridgeState.register(bridge);
        }
    }
}
