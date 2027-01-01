package io.github.codeonigiri.urv.mc.bridge.emi;

import dev.emi.emi.api.EmiEntrypoint;
import dev.emi.emi.api.EmiPlugin;
import dev.emi.emi.api.EmiRegistry;
import io.github.codeonigiri.urv.mc.exporter.EmiPluginExporter;

@EmiEntrypoint
public final class UrvEmiPlugin implements EmiPlugin {
    private final EmiScreenBridge bridge = new EmiScreenBridge();

    @Override
    public void register(EmiRegistry registry) {
        new EmiPluginExporter().register(registry);
        EmiBridgeState.register(bridge);
    }
}
