package io.github.codeonigiri.urv.mc.ui.common;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;

public interface ViewerOverlay {
    void render(AbstractContainerScreen<?> screen, GuiGraphics graphics, int mouseX, int mouseY);
    boolean mouseClicked(AbstractContainerScreen<?> screen, double x, double y, int button);
    boolean mouseDragged(AbstractContainerScreen<?> screen, double x, double y, int button, double dx, double dy);
    void mouseReleased(AbstractContainerScreen<?> screen, double x, double y, int button);
    void cancelDrag();
    boolean mouseScrolled(AbstractContainerScreen<?> screen, double x, double y, double delta);
    boolean keyPressed(AbstractContainerScreen<?> screen, int key, int scanCode, int modifiers);
    boolean charTyped(AbstractContainerScreen<?> screen, int codePoint, int modifiers);
    boolean isVisible(AbstractContainerScreen<?> screen);
}
