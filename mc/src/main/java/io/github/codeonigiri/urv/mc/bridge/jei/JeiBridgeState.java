package io.github.codeonigiri.urv.mc.bridge.jei;

import io.github.codeonigiri.urv.ir.RecipeRecord.Source;
import io.github.codeonigiri.urv.mc.ui.common.ViewerBridge;
import io.github.codeonigiri.urv.mc.ui.common.ViewerBridgeRegistry;

public final class JeiBridgeState {
    private JeiBridgeState() {
    }

    static void setBridge(ViewerBridge current) {
        ViewerBridgeRegistry.set(Source.JEI, current);
    }

    public static boolean isSuppressingJei() {
        return ViewerBridgeRegistry.suppresses(Source.JEI);
    }
}
