package io.github.codeonigiri.urv.legacy1122.bridge.jei;

import io.github.codeonigiri.urv.ir.EntryKey;
import io.github.codeonigiri.urv.ir.RecipeRecord;
import io.github.codeonigiri.urv.spi.RecipeSourceSpi;
import io.github.codeonigiri.urv.spi.ScreenBridge;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.entity.player.EntityPlayer;

import java.util.Collections;

public final class LegacyJeiBridgeState {
    public interface NativeBridge extends ScreenBridge {
        default EntryKey ingredientUnderMouse(GuiContainer screen, int mouseX, int mouseY) { return null; }
        default boolean transfer(GuiContainer screen, EntityPlayer player, RecipeRecord recipe,
                                 boolean maxTransfer, boolean execute) { return false; }
        default boolean show(EntryKey entry, boolean uses) { return false; }
        default boolean setOverlayEnabled(boolean enabled) { return false; }
    }

    private static final RecipeSourceSpi EMPTY_SOURCE = Collections::emptyList;
    private static final NativeBridge EMPTY_BRIDGE = new NativeBridge() {};
    private static RecipeSourceSpi source = EMPTY_SOURCE;
    private static NativeBridge bridge = EMPTY_BRIDGE;
    private static boolean nativeViewerActive;

    private LegacyJeiBridgeState() {
    }

    static synchronized void attach(RecipeSourceSpi recipes, NativeBridge screens) {
        source = recipes;
        bridge = screens;
    }

    public static synchronized RecipeSourceSpi getRecipeSource() { return source; }
    public static synchronized NativeBridge getScreenBridge() { return bridge; }
    public static synchronized boolean isAvailable() { return bridge != EMPTY_BRIDGE; }
    public static synchronized boolean isNativeViewerActive() { return nativeViewerActive; }

    public static synchronized boolean toggleNativeViewer() {
        if (!isAvailable()) return false;
        boolean requested = !nativeViewerActive;
        if (!bridge.setOverlayEnabled(requested)) return false;
        nativeViewerActive = requested;
        return true;
    }

    public static synchronized void updateOverlay(boolean inWorld) {
        if (inWorld && isAvailable() && !bridge.setOverlayEnabled(nativeViewerActive)) {
            nativeViewerActive = true;
        }
    }

    public static synchronized void disconnect() {
        nativeViewerActive = false;
    }
}
