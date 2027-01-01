package io.github.codeonigiri.urv.mc.bridge.emi;

import io.github.codeonigiri.urv.ir.RecipeRecord.Source;
import io.github.codeonigiri.urv.mc.ui.common.ViewerBridge;
import io.github.codeonigiri.urv.mc.ui.common.ViewerBridgeRegistry;

public final class EmiBridgeState {
    private EmiBridgeState() {
    }

    static void register(ViewerBridge bridge) {
        ViewerBridgeRegistry.set(Source.EMI, bridge);
    }

    public static boolean isSuppressingEmi() {
        return ViewerBridgeRegistry.suppresses(Source.EMI);
    }
}
