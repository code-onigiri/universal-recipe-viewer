package io.github.codeonigiri.urv.legacy1122.bridge.jei;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

final class LegacyJeiBridgeStateTest {
    @Test
    void standaloneRuntimeNeedsNoRegisteredViewer() {
        assertFalse(LegacyJeiBridgeState.isAvailable());
        assertFalse(LegacyJeiBridgeState.getRecipeSource().getRecipes().iterator().hasNext());
        assertFalse(LegacyJeiBridgeState.toggleNativeViewer());
        assertFalse(LegacyJeiBridgeState.isNativeViewerActive());
    }
}
