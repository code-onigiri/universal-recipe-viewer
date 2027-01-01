package io.github.codeonigiri.urv.mc.ui.common;

import io.github.codeonigiri.urv.ir.RecipeRecord.Source;

import java.util.Collections;
import java.util.EnumMap;
import java.util.Map;

public final class ViewerBridgeRegistry {
    private static volatile Map<Source, ViewerBridge> bridges = Map.of();
    private static volatile boolean nativeUi;

    private ViewerBridgeRegistry() {
    }

    public static synchronized void set(Source source, ViewerBridge bridge) {
        if (source == Source.NATIVE) throw new IllegalArgumentException("Native is not a bridge");
        if (bridges.get(source) == bridge) return;
        Map<Source, ViewerBridge> next = new EnumMap<>(Source.class);
        next.putAll(bridges);
        if (bridge == null) next.remove(source);
        else next.put(source, bridge);
        bridges = Collections.unmodifiableMap(next);
        if (next.isEmpty()) nativeUi = false;
    }

    public static ViewerBridge get(Source source) {
        return bridges.get(source);
    }

    public static Map<Source, ViewerBridge> active() {
        return bridges;
    }

    public static boolean suppresses(Source source) {
        return !nativeUi && bridges.containsKey(source);
    }

    public static boolean isNativeUi() {
        return nativeUi;
    }

    public static synchronized boolean toggleNativeUi() {
        if (bridges.isEmpty()) return false;
        nativeUi = !nativeUi;
        return true;
    }
}
