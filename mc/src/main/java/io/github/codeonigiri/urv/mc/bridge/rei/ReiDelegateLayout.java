package io.github.codeonigiri.urv.mc.bridge.rei;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.codeonigiri.urv.ir.DeclarativeWidgetTree;
import io.github.codeonigiri.urv.ir.DeclarativeWidgetTree.SlotWidget;
import io.github.codeonigiri.urv.ir.EntryKey;
import io.github.codeonigiri.urv.mc.ui.common.DelegateCanvas;
import me.shedaniel.math.Point;
import me.shedaniel.math.Rectangle;
import me.shedaniel.rei.api.client.REIRuntime;
import me.shedaniel.rei.api.client.gui.widgets.Slot;
import me.shedaniel.rei.api.client.gui.widgets.Tooltip;
import me.shedaniel.rei.api.client.gui.widgets.Widget;
import me.shedaniel.rei.api.client.gui.widgets.Widgets;
import me.shedaniel.rei.api.client.registry.display.DisplayCategory;
import me.shedaniel.rei.api.common.display.Display;
import me.shedaniel.rei.impl.client.gui.ScreenOverlayImpl;
import me.shedaniel.rei.plugin.client.categories.crafting.DefaultCraftingCategory;
import me.shedaniel.rei.plugin.common.displays.crafting.DefaultCraftingDisplay;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.Predicate;

final class ReiDelegateLayout<D extends Display> implements DelegateCanvas.Layout {
    private final D display;
    private final DisplayCategory<D> category;
    private final ReiIngredients ingredients;
    private final String title;
    private final int width;
    private final int height;
    private final DeclarativeWidgetTree declarative;
    private List<Widget> widgets;
    private Widget root;

    ReiDelegateLayout(D display, DisplayCategory<D> category, ReiIngredients ingredients, String title) {
        this.display = display;
        this.category = category;
        this.ingredients = ingredients;
        this.title = title;
        width = category.getDisplayWidth(display);
        height = category.getDisplayHeight();
        declarative = category.getClass().equals(DefaultCraftingCategory.class)
                && display instanceof DefaultCraftingDisplay<?> crafting && !crafting.isShapeless()
                ? craftingTree() : null;
    }

    @Override public String title() { return title; }
    @Override public int width() { return width; }
    @Override public int height() { return height; }
    @Override public DeclarativeWidgetTree declarative() { return declarative; }

    private List<Widget> widgets() {
        if (widgets == null) widgets = List.copyOf(category.setupDisplay(display, new Rectangle(0, 0, width, height)));
        return widgets;
    }

    private Widget root() {
        if (root == null) root = Widgets.concat(widgets());
        return root;
    }

    private DeclarativeWidgetTree craftingTree() {
        var tree = new ArrayList<DeclarativeWidgetTree.Widget>();
        tree.add(new DeclarativeWidgetTree.ArrowWidget(width / 2 + 2, height / 2 - 9, 0));
        for (Widget widget : widgets()) {
            if (widget instanceof Slot slot) {
                var bounds = slot.getBounds();
                var role = slot.getNoticeMark() == Slot.OUTPUT ? SlotWidget.Role.OUTPUT : SlotWidget.Role.INPUT;
                var entries = slot.getEntries().stream().map(ingredients::key).filter(Objects::nonNull).toList();
                tree.add(new SlotWidget(bounds.x, bounds.y, role, entries));
            }
        }
        return new DeclarativeWidgetTree(width, height, tree);
    }

    @Override
    public void draw(GuiGraphics graphics, int mouseX, int mouseY) {
        try {
            withMouse(mouseX, mouseY, widget -> {
                widget.render(graphics, mouseX, mouseY, 0);
                return true;
            });
        } finally {
            REIRuntime.getInstance().clearTooltips();
        }
    }

    @Override
    public void drawOverlays(GuiGraphics graphics, int originX, int originY, int mouseX, int mouseY) {
        Slot slot = hoveredSlot(mouseX - originX, mouseY - originY);
        if (slot == null || !slot.isTooltipsEnabled()) return;
        var point = new Point(mouseX, mouseY);
        var tooltip = slot.getCurrentTooltip(ReiIngredients.context(point));
        if (tooltip != null) {
            REIRuntime.getInstance().getOverlay().filter(ScreenOverlayImpl.class::isInstance)
                    .map(ScreenOverlayImpl.class::cast)
                    .ifPresent(overlay -> overlay.renderTooltip(graphics, Tooltip.from(point, tooltip.entries())));
        }
    }

    private Slot hoveredSlot(double x, double y) {
        for (Slot slot : Widgets.<Slot>walk(widgets(), Slot.class::isInstance)) {
            if (slot.containsMouse(x, y)) return slot;
        }
        return null;
    }

    @Override
    public EntryKey hovered(double x, double y) {
        Slot slot = hoveredSlot(x, y);
        return slot == null ? null : ingredients.key(slot.getCurrentEntry());
    }

    private boolean withMouse(double x, double y, Predicate<Widget> action) {
        Widget.pushMouse(new Point((int) x, (int) y));
        try {
            return action.test(root());
        } finally {
            Widget.popMouse();
        }
    }

    @Override
    public boolean input(double x, double y, InputConstants.Key key, int modifiers) {
        if (key.getType() == InputConstants.Type.MOUSE) return false;
        int keyCode = key.getType() == InputConstants.Type.KEYSYM ? key.getValue() : -1;
        int scanCode = key.getType() == InputConstants.Type.SCANCODE ? key.getValue() : -1;
        return withMouse(x, y, widget -> widget.keyPressed(keyCode, scanCode, modifiers));
    }

    @Override public boolean mousePressed(double x, double y, int button, int modifiers) {
        return withMouse(x, y, widget -> widget.mouseClicked(x, y, button));
    }

    @Override public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        return withMouse(x, y, widget -> widget.mouseDragged(x, y, button, dx, dy));
    }

    @Override public void mouseReleased(double x, double y, int button, int modifiers) {
        withMouse(x, y, widget -> widget.mouseReleased(x, y, button));
    }

    @Override public boolean scroll(double x, double y, double delta) {
        //? if >=1.21 {
        return withMouse(x, y, widget -> widget.mouseScrolled(x, y, 0, delta));
        //?} else {
        /*return withMouse(x, y, widget -> widget.mouseScrolled(x, y, delta));
        *///?}
    }

    @Override public DelegateCanvas.Transfer transfer(AbstractContainerScreen<?> screen, boolean maxTransfer) {
        return ReiScreenBridge.transfer(display, screen, maxTransfer);
    }
}
