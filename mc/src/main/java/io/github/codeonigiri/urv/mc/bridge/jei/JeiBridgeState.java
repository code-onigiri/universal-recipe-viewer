package io.github.codeonigiri.urv.mc.bridge.jei;

import io.github.codeonigiri.urv.mc.ui.common.ViewerBridge;

public final class JeiBridgeState {
    private static volatile ViewerBridge bridge;
    private static boolean nativeUi;

    private JeiBridgeState() {
    }

    public static ViewerBridge getBridge() {
        return bridge;
    }

    static void setBridge(ViewerBridge current) {
        bridge = current;
    }

    public static boolean isSuppressingJei() {
        return bridge != null && !nativeUi;
    }

    public static boolean isNativeUi() {
        return bridge != null && nativeUi;
    }

    public static boolean toggleNativeUi() {
        if (bridge == null) return false;
        nativeUi = !nativeUi;
        return true;
    }
}
