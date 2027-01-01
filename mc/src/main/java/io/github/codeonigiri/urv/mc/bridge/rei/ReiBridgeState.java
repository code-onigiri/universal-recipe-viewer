package io.github.codeonigiri.urv.mc.bridge.rei;

import io.github.codeonigiri.urv.ir.RecipeRecord.Source;
import io.github.codeonigiri.urv.mc.ui.common.ViewerBridgeRegistry;

public final class ReiBridgeState {
    private ReiBridgeState() { }

    static void register(ReiScreenBridge bridge) {
        ViewerBridgeRegistry.set(Source.REI, bridge);
    }

    public static boolean isSuppressingRei() {
        return ViewerBridgeRegistry.suppresses(Source.REI);
    }
}
