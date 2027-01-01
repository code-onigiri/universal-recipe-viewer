package io.github.codeonigiri.urv.mc.platform;

import io.github.codeonigiri.urv.mc.ui.common.ViewerBridgeRegistry;
import io.github.codeonigiri.urv.mc.ui.common.ViewerOverlay;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import org.lwjgl.glfw.GLFW;

import java.util.HashSet;
import java.util.Set;

public final class ClientOverlayHooks {
    private static final Set<Integer> CAPTURED_BUTTONS = new HashSet<>();

    private ClientOverlayHooks() {
    }

    public static void render(Screen screen, GuiGraphics graphics, int x, int y) {
        if (screen instanceof AbstractContainerScreen<?> container) {
            ViewerOverlay overlay = UrvClientRuntime.get().getOverlay();
            if (overlay.isVisible(container)) overlay.render(container, graphics, x, y);
        }
    }

    public static boolean click(Screen screen, double x, double y, int button) {
        boolean handled = dispatch(screen, (overlay, container) -> overlay.mouseClicked(container, x, y, button));
        if (handled) CAPTURED_BUTTONS.add(button);
        else CAPTURED_BUTTONS.remove(button);
        return handled;
    }

    public static boolean release(Screen screen, double x, double y, int button) {
        if (!CAPTURED_BUTTONS.remove(button)) return false;
        var overlay = UrvClientRuntime.get().getOverlay();
        if (screen instanceof AbstractContainerScreen<?> container) {
            overlay.mouseReleased(container, x, y, button);
            return true;
        }
        overlay.cancelDrag();
        return false;
    }

    public static boolean drag(Screen screen, double x, double y, int button, double dx, double dy) {
        return CAPTURED_BUTTONS.contains(button)
                && dispatch(screen, (overlay, container) -> overlay.mouseDragged(container, x, y, button, dx, dy));
    }

    public static void dragCapturedButtons(Screen screen, double x, double y, double dx, double dy) {
        for (int button : CAPTURED_BUTTONS) drag(screen, x, y, button, dx, dy);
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
}
