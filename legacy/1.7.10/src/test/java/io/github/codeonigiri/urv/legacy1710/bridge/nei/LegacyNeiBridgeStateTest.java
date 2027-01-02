package io.github.codeonigiri.urv.legacy1710.bridge.nei;

import io.github.codeonigiri.urv.legacy1710.platform.LegacyClientRuntime;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

import java.util.Collections;

import static org.junit.jupiter.api.Assertions.*;

final class LegacyNeiBridgeStateTest {
    @AfterEach
    void reset() {
        LegacyNeiBridgeState.disconnect();
    }

    @Test
    void standaloneRuntimeNeedsNoRegisteredViewer() {
        assertFalse(LegacyNeiBridgeState.isAvailable());
        assertFalse(LegacyNeiBridgeState.getRecipeSource().getRecipes().iterator().hasNext());
        assertFalse(LegacyNeiBridgeState.toggleNativeViewer());
        assertFalse(LegacyNeiBridgeState.isNativeViewerActive());
    }

    @Test
    void switchesOverlayBothWaysAndRestoresOnDisconnect() {
        FakeNei bridge = new FakeNei();
        LegacyNeiBridgeState.attach(Collections::emptyList, bridge);
        LegacyNeiBridgeState.updateOverlay(true);
        assertFalse(bridge.visible);
        assertTrue(LegacyNeiBridgeState.toggleNativeViewer());
        assertTrue(bridge.visible);
        assertTrue(LegacyNeiBridgeState.isNativeViewerActive());
        assertTrue(LegacyNeiBridgeState.toggleNativeViewer());
        assertFalse(bridge.visible);
        LegacyNeiBridgeState.disconnect();
        assertTrue(bridge.visible);
        assertFalse(LegacyNeiBridgeState.isAvailable());
    }

    @Test
    void failedToggleKeepsCurrentViewer() {
        LegacyNeiBridgeState.attach(Collections::emptyList, new LegacyNeiBridgeState.NativeBridge() {});
        assertFalse(LegacyNeiBridgeState.toggleNativeViewer());
        assertFalse(LegacyNeiBridgeState.isNativeViewerActive());
    }

    @Test
    void worldUnloadKeepsNativeModeUntilDisconnect() {
        FakeNei bridge = new FakeNei();
        LegacyNeiBridgeState.attach(Collections::emptyList, bridge);
        assertTrue(LegacyNeiBridgeState.toggleNativeViewer());

        LegacyClientRuntime.get().onWorldUnload();
        assertTrue(LegacyNeiBridgeState.isNativeViewerActive());
        assertTrue(LegacyNeiBridgeState.isAvailable());

        LegacyNeiBridgeState.disconnect();
        assertFalse(LegacyNeiBridgeState.isNativeViewerActive());
        assertFalse(LegacyNeiBridgeState.isAvailable());
    }

    private static final class FakeNei implements LegacyNeiBridgeState.NativeBridge {
        boolean visible = true;

        @Override
        public boolean setOverlayEnabled(boolean enabled) {
            visible = enabled;
            return true;
        }

        @Override
        public void disconnect() { visible = true; }
    }
}
