package io.github.codeonigiri.urv.legacy1710.bridge.nei;

import cpw.mods.fml.common.Loader;
import io.github.codeonigiri.urv.ir.EntryKey;
import io.github.codeonigiri.urv.ir.RecipeRecord;
import io.github.codeonigiri.urv.spi.RecipeSourceSpi;
import io.github.codeonigiri.urv.spi.ScreenBridge;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.inventory.GuiContainer;
import net.minecraft.entity.player.EntityPlayer;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.util.Collections;

public final class LegacyNeiBridgeState {
    public interface NativeBridge extends ScreenBridge {
        default EntryKey ingredientUnderMouse(GuiContainer screen, int mouseX, int mouseY) { return null; }
        default boolean transfer(GuiContainer screen, EntityPlayer player, RecipeRecord recipe,
                                 boolean maxTransfer, boolean execute) { return false; }
        default boolean show(EntryKey entry, boolean uses) { return false; }
        default boolean setOverlayEnabled(boolean enabled) { return false; }
        default boolean isNativeScreen(GuiScreen screen) { return false; }
        default void disconnect() {}
    }

    private static final Logger LOGGER = LogManager.getLogger(LegacyNeiBridgeState.class);
    private static final RecipeSourceSpi EMPTY_SOURCE = Collections::emptyList;
    private static final NativeBridge EMPTY_BRIDGE = new NativeBridge() {};
    private static RecipeSourceSpi source = EMPTY_SOURCE;
    private static NativeBridge bridge = EMPTY_BRIDGE;
    private static boolean nativeViewerActive;
    private static boolean incompatible;

    private LegacyNeiBridgeState() {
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
        if (!isAvailable() || incompatible) return false;
        boolean requested = !nativeViewerActive;
        if (!setOverlayEnabled(requested)) return false;
        nativeViewerActive = requested;
        return true;
    }

    public static synchronized void updateOverlay(boolean inWorld) {
        if (!inWorld || incompatible) return;
        if (!isAvailable() && Loader.isModLoaded("NotEnoughItems")) {
            try {
                if (!LegacyNeiScreenBridge.isLoaded()) return;
                LegacyNeiRecipeSource recipes = new LegacyNeiRecipeSource();
                attach(recipes, new LegacyNeiScreenBridge(recipes));
            } catch (RuntimeException | LinkageError error) {
                incompatible = true;
                LOGGER.warn("NEI integration could not be initialized", error);
                return;
            }
        }
        if (isAvailable() && !setOverlayEnabled(nativeViewerActive)) nativeViewerActive = !nativeViewerActive && !incompatible;
    }

    public static synchronized void disconnect() {
        try {
            bridge.disconnect();
        } catch (RuntimeException | LinkageError error) {
            LOGGER.debug("Could not restore NEI overlay on disconnect", error);
        }
        attach(EMPTY_SOURCE, EMPTY_BRIDGE);
        nativeViewerActive = false;
    }

    private static boolean setOverlayEnabled(boolean enabled) {
        try {
            return bridge.setOverlayEnabled(enabled);
        } catch (RuntimeException | LinkageError error) {
            incompatible = true;
            LOGGER.warn("Could not change NEI overlay visibility", error);
            return false;
        }
    }
}
