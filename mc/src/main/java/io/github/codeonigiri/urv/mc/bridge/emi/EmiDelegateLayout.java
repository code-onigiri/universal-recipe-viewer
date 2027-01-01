package io.github.codeonigiri.urv.mc.bridge.emi;

import com.mojang.blaze3d.platform.InputConstants;
import dev.emi.emi.EmiRenderHelper;
import dev.emi.emi.api.recipe.EmiCraftingRecipe;
import dev.emi.emi.api.recipe.EmiRecipe;
import dev.emi.emi.api.widget.SlotWidget;
import dev.emi.emi.api.widget.Widget;
import dev.emi.emi.runtime.EmiDrawContext;
import dev.emi.emi.screen.WidgetGroup;
import io.github.codeonigiri.urv.ir.DeclarativeWidgetTree;
import io.github.codeonigiri.urv.ir.EntryKey;
import io.github.codeonigiri.urv.mc.ui.common.DelegateCanvas;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Predicate;

final class EmiDelegateLayout implements DelegateCanvas.Layout {
    private final EmiRecipe recipe;
    private final EmiIngredients ingredients;
    private final String title;
    private final int width;
    private final int height;
    private final DeclarativeWidgetTree declarative;
    private List<Widget> widgets;
    private boolean transferFailed;

    EmiDelegateLayout(EmiRecipe recipe, EmiIngredients ingredients, String title) {
        this.recipe = recipe;
        this.ingredients = ingredients;
        this.title = title;
        width = recipe.getDisplayWidth();
        height = recipe.getDisplayHeight();
        declarative = recipe.getClass() == EmiCraftingRecipe.class && !((EmiCraftingRecipe) recipe).shapeless
                ? craftingTree() : null;
    }

    @Override public String title() { return title; }
    @Override public int width() { return width; }
    @Override public int height() { return height; }
    @Override public DeclarativeWidgetTree declarative() { return declarative; }

    private List<Widget> widgets() {
        if (widgets == null) {
            WidgetGroup holder = new WidgetGroup(null, 0, 0, width, height);
            recipe.addWidgets(holder);
            widgets = List.copyOf(holder.widgets);
        }
        return widgets;
    }

    private DeclarativeWidgetTree craftingTree() {
        var tree = new ArrayList<DeclarativeWidgetTree.Widget>();
        tree.add(new DeclarativeWidgetTree.ArrowWidget(60, 18, 0));
        for (Widget widget : widgets()) {
            if (!(widget instanceof SlotWidget slot)) continue;
            var bounds = slot.getBounds();
            var role = slot.getRecipe() == null ? DeclarativeWidgetTree.SlotWidget.Role.INPUT
                    : DeclarativeWidgetTree.SlotWidget.Role.OUTPUT;
            tree.add(new DeclarativeWidgetTree.SlotWidget(bounds.x(), bounds.y(), role, ingredients.keys(slot.getStack())));
        }
        return new DeclarativeWidgetTree(width, height, tree);
    }

    @Override
    public void draw(GuiGraphics graphics, int mouseX, int mouseY) {
        for (Widget widget : widgets()) widget.render(graphics, mouseX, mouseY, 0);
    }

    @Override
    public void drawOverlays(GuiGraphics graphics, int originX, int originY, int mouseX, int mouseY) {
        int x = mouseX - originX;
        int y = mouseY - originY;
        var screen = Minecraft.getInstance().screen;
        if (screen == null) return;
        for (Widget widget : widgets()) {
            if (!widget.getBounds().contains(x, y)) continue;
            var tooltip = widget.getTooltip(x, y);
            if (!tooltip.isEmpty()) {
                EmiRenderHelper.drawTooltip(screen, EmiDrawContext.wrap(graphics), tooltip, mouseX, mouseY);
                return;
            }
        }
    }

    @Override
    public EntryKey hovered(double x, double y) {
        for (Widget widget : widgets()) {
            if (widget instanceof SlotWidget slot && widget.getBounds().contains((int) x, (int) y)) {
                var keys = ingredients.keys(slot.getStack());
                if (!keys.isEmpty()) {
                    return keys.get((int) (System.currentTimeMillis() / 1000 % keys.size()));
                }
            }
        }
        return null;
    }

    private boolean overWidget(double x, double y, Predicate<Widget> action) {
        for (Widget widget : widgets()) {
            if (widget.getBounds().contains((int) x, (int) y) && action.test(widget)) return true;
        }
        return false;
    }

    @Override
    public boolean input(double x, double y, InputConstants.Key key, int modifiers) {
        if (key.getType() == InputConstants.Type.MOUSE) return false;
        int keyCode = key.getType() == InputConstants.Type.KEYSYM ? key.getValue() : -1;
        int scanCode = key.getType() == InputConstants.Type.SCANCODE ? key.getValue() : -1;
        return overWidget(x, y, widget -> widget.keyPressed(keyCode, scanCode, modifiers));
    }

    @Override public boolean mousePressed(double x, double y, int button, int modifiers) {
        return overWidget(x, y, widget -> widget.mouseClicked((int) x, (int) y, button));
    }

    @Override public boolean mouseDragged(double x, double y, int button, double dx, double dy) { return false; }
    @Override public void mouseReleased(double x, double y, int button, int modifiers) { }
    @Override public boolean scroll(double x, double y, double delta) { return false; }

    @Override
    public DelegateCanvas.Transfer transfer(AbstractContainerScreen<?> screen, boolean maxTransfer) {
        if (transferFailed) return null;
        try {
            var transfer = EmiScreenBridge.transfer(recipe, screen, maxTransfer);
            if (transfer == null) return null;
            return new DelegateCanvas.Transfer(transfer.allowed(), transfer.tooltip(), () -> {
                try {
                    return transfer.apply().getAsBoolean();
                } catch (Throwable error) {
                    failTransfer(error);
                    return false;
                }
            });
        } catch (Throwable error) {
            failTransfer(error);
            return null;
        }
    }

    private void failTransfer(Throwable error) {
        transferFailed = true;
        EmiRecipeSource.LOGGER.warn("Could not transfer EMI recipe in {}", title, error);
    }
}
