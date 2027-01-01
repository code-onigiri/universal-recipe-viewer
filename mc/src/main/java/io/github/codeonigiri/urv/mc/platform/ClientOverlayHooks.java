package io.github.codeonigiri.urv.mc.platform;

import io.github.codeonigiri.urv.mc.ui.common.ViewerBridgeRegistry;
import io.github.codeonigiri.urv.mc.ui.common.ViewerOverlay;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.lwjgl.glfw.GLFW;

import java.util.HashMap;
import java.util.Map;

public final class ClientOverlayHooks {
    private static final Map<Integer, Capture> CAPTURED_BUTTONS = new HashMap<>();

    private ClientOverlayHooks() {
    }

    public static void render(Screen screen, GuiGraphics graphics, int x, int y) {
        if (screen instanceof AbstractContainerScreen<?> container) {
            ViewerOverlay overlay = UrvClientRuntime.get().getOverlay();
            if (overlay.isVisible(container)) overlay.render(container, graphics, x, y);
        }
    }

    public static boolean click(Screen screen, double x, double y, int button) {
        CAPTURED_BUTTONS.remove(button);
        if (!(screen instanceof AbstractContainerScreen<?> container)) return false;
        ViewerOverlay overlay = UrvClientRuntime.get().getOverlay();
        if (!overlay.isVisible(container) || !overlay.mouseClicked(container, x, y, button)) return false;
        CAPTURED_BUTTONS.put(button, new Capture(container, overlay));
        return true;
    }

    public static boolean release(Screen screen, double x, double y, int button) {
        Capture capture = CAPTURED_BUTTONS.remove(button);
        if (capture == null) return false;
        if (capture.isActive(screen)) {
            capture.overlay().mouseReleased(capture.screen(), x, y, button);
        } else {
            capture.overlay().cancelDrag();
        }
        return screen == capture.screen();
    }

    public static boolean drag(Screen screen, double x, double y, int button, double dx, double dy) {
        Capture capture = CAPTURED_BUTTONS.get(button);
        if (capture == null || screen != capture.screen()) return false;
        return !capture.isActive(screen) || capture.overlay().mouseDragged(capture.screen(), x, y, button, dx, dy);
    }

    public static void dragCapturedButtons(Screen screen, double x, double y, double dx, double dy) {
        for (int button : CAPTURED_BUTTONS.keySet()) drag(screen, x, y, button, dx, dy);
    }

    public static boolean scroll(Screen screen, double x, double y, double delta) {
        return dispatch(screen, (overlay, container) -> overlay.mouseScrolled(container, x, y, delta));
    }

    public static boolean key(Screen screen, int key, int scanCode, int modifiers) {
        if (key == GLFW.GLFW_KEY_F8 && screen instanceof AbstractContainerScreen<?>
                && ViewerBridgeRegistry.toggleNativeUi()) {
            CAPTURED_BUTTONS.clear();
            UrvClientRuntime.get().getOverlay().cancelDrag();
            return true;
        }
        return dispatch(screen, (overlay, container) -> overlay.keyPressed(container, key, scanCode, modifiers));
    }

    public static boolean character(Screen screen, int codePoint, int modifiers) {
        return dispatch(screen, (overlay, container) -> overlay.charTyped(container, codePoint, modifiers));
    }

    private static boolean dispatch(Screen screen, Input input) {
        if (!(screen instanceof AbstractContainerScreen<?> container)) return false;
        ViewerOverlay overlay = UrvClientRuntime.get().getOverlay();
        return overlay.isVisible(container) && input.handle(overlay, container);
    }

    private interface Input {
        boolean handle(ViewerOverlay overlay, AbstractContainerScreen<?> screen);
    }

    private record Capture(AbstractContainerScreen<?> screen, ViewerOverlay overlay) {
        boolean isActive(Screen currentScreen) {
            return currentScreen == screen && UrvClientRuntime.get().getOverlay() == overlay && overlay.isVisible(screen);
        }
    }
}
