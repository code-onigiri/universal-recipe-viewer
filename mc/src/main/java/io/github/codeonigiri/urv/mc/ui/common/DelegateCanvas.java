package io.github.codeonigiri.urv.mc.ui.common;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.codeonigiri.urv.ir.DeclarativeWidgetTree;
import io.github.codeonigiri.urv.ir.EntryKey;
import io.github.codeonigiri.urv.ir.WidgetTree;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.Rect2i;
import net.minecraft.network.chat.Component;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.List;
import java.util.function.BooleanSupplier;

public final class DelegateCanvas {
    private static final Logger LOGGER = LoggerFactory.getLogger(DelegateCanvas.class);
    private final Layout layout;
    private final Rect2i bounds;
    private final int originX;
    private final int originY;
    private boolean failed;

    public DelegateCanvas(Layout layout, Rect2i bounds) {
        this.layout = layout;
        this.bounds = bounds;
        originX = bounds.getX() + Math.max(0, (bounds.getWidth() - layout.width()) / 2);
        originY = bounds.getY() + Math.max(0, (bounds.getHeight() - layout.height()) / 2);
    }

    public void render(GuiGraphics graphics, int x, int y) {
        if (failed || bounds.getWidth() <= 0 || bounds.getHeight() <= 0) return;
        boolean hovered = contains(x, y);
        try {
            graphics.enableScissor(bounds.getX(), bounds.getY(),
                    bounds.getX() + bounds.getWidth(), bounds.getY() + bounds.getHeight());
            var pose = graphics.pose();
            var original = pose.last();
            pose.pushPose();
            try {
                pose.translate(originX, originY, 0);
                layout.draw(graphics, hovered ? x - originX : -1, hovered ? y - originY : -1);
            } finally {
                while (pose.last() != original && !pose.clear()) pose.popPose();
                graphics.disableScissor();
            }
            if (hovered) layout.drawOverlays(graphics, originX, originY, x, y);
        } catch (Throwable error) {
            fail(error);
        }
    }

    public EntryKey hovered(double x, double y) {
        if (failed || !contains(x, y)) return null;
        try {
            return layout.hovered(x - originX, y - originY);
        } catch (Throwable error) {
            fail(error);
            return null;
        }
    }

    public boolean input(double x, double y, InputConstants.Key key, int modifiers) {
        if (failed || !contains(x, y)) return false;
        try {
            return layout.input(x - originX, y - originY, key, modifiers);
        } catch (Throwable error) {
            fail(error);
            return false;
        }
    }

    public boolean scroll(double x, double y, double delta) {
        if (failed || !contains(x, y)) return false;
        try {
            return layout.scroll(x - originX, y - originY, delta);
        } catch (Throwable error) {
            fail(error);
            return false;
        }
    }

    public boolean mousePressed(double x, double y, int button, int modifiers) {
        if (failed || !contains(x, y)) return false;
        try {
            return layout.mousePressed(x - originX, y - originY, button, modifiers);
        } catch (Throwable error) {
            fail(error);
            return false;
        }
    }

    public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        if (failed) return false;
        try {
            return layout.mouseDragged(x - originX, y - originY, button, dx, dy);
        } catch (Throwable error) {
            fail(error);
            return false;
        }
    }

    public void mouseReleased(double x, double y, int button, int modifiers) {
        if (failed) return;
        try {
            layout.mouseReleased(x - originX, y - originY, button, modifiers);
        } catch (Throwable error) {
            fail(error);
        }
    }

    private boolean contains(double x, double y) {
        return x >= bounds.getX() && y >= bounds.getY()
                && x < bounds.getX() + bounds.getWidth() && y < bounds.getY() + bounds.getHeight();
    }

    private void fail(Throwable error) {
        failed = true;
        LOGGER.warn("Could not delegate recipe interaction for {}", layout.title(), error);
    }

    public interface Layout extends WidgetTree {
        default DeclarativeWidgetTree declarative() { return null; }
        String title();
        int width();
        int height();
        void draw(GuiGraphics graphics, int mouseX, int mouseY);
        void drawOverlays(GuiGraphics graphics, int originX, int originY, int mouseX, int mouseY);
        EntryKey hovered(double x, double y);
        boolean input(double x, double y, InputConstants.Key key, int modifiers);
        boolean mousePressed(double x, double y, int button, int modifiers);
        boolean mouseDragged(double x, double y, int button, double dx, double dy);
        void mouseReleased(double x, double y, int button, int modifiers);
        boolean scroll(double x, double y, double delta);
        Transfer transfer(AbstractContainerScreen<?> screen, boolean maxTransfer);
    }

    public record Transfer(boolean allowed, List<Component> tooltip, BooleanSupplier apply) {
    }
}
