package io.github.codeonigiri.urv.mc.bridge.emi;

import dev.emi.emi.api.EmiEntrypoint;
import dev.emi.emi.api.EmiPlugin;
import dev.emi.emi.api.EmiRegistry;

@EmiEntrypoint
public final class UrvEmiPlugin implements EmiPlugin {
    private final EmiScreenBridge bridge = new EmiScreenBridge();

    @Override
    public void register(EmiRegistry registry) {
        EmiBridgeState.register(bridge);
    }
}
