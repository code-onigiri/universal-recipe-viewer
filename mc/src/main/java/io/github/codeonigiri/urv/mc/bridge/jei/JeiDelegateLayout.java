package io.github.codeonigiri.urv.mc.bridge.jei;

import com.mojang.blaze3d.platform.InputConstants;
import io.github.codeonigiri.urv.ir.EntryKey;
import io.github.codeonigiri.urv.mc.ui.common.DelegateCanvas;
import mezz.jei.api.gui.IRecipeLayoutDrawable;
import mezz.jei.api.gui.builder.ITooltipBuilder;
import mezz.jei.api.gui.inputs.IJeiUserInput;
import mezz.jei.api.ingredients.ITypedIngredient;
import mezz.jei.api.recipe.transfer.IRecipeTransferHandler;
import mezz.jei.api.runtime.IJeiKeyMapping;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.tooltip.TooltipComponent;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

final class JeiDelegateLayout<R> implements DelegateCanvas.Layout {
    private final IJeiRuntime runtime;
    private final IRecipeLayoutDrawable<R> drawable;
    private final JeiIngredients ingredients;
    private final String title;
    private final int width;
    private final int height;
    private long tick = -1;
    private boolean transferFailed;

    JeiDelegateLayout(IJeiRuntime runtime, IRecipeLayoutDrawable<R> drawable, JeiIngredients ingredients, String title) {
        this.runtime = runtime;
        this.drawable = drawable;
        this.ingredients = ingredients;
        this.title = title;
        drawable.setPosition(0, 0);
        width = drawable.getRect().getWidth();
        height = drawable.getRect().getHeight();
    }

    @Override public String title() { return title; }
    @Override public int width() { return width; }
    @Override public int height() { return height; }

    @Override
    public void draw(GuiGraphics graphics, int mouseX, int mouseY) {
        long currentTick = System.currentTimeMillis() / 50;
        if (currentTick != tick) {
            drawable.tick();
            tick = currentTick;
        }
        drawable.drawRecipe(graphics, mouseX, mouseY);
    }

    @Override
    public void drawOverlays(GuiGraphics graphics, int originX, int originY, int mouseX, int mouseY) {
        // JEI positions tooltips against the screen edges, so give overlays screen coordinates.
        var pose = graphics.pose();
        var original = pose.last();
        pose.pushPose();
        try {
            drawable.setPosition(originX, originY);
            drawable.drawOverlays(graphics, mouseX, mouseY);
        } finally {
            while (pose.last() != original && !pose.clear()) pose.popPose();
            drawable.setPosition(0, 0);
        }
    }

    @Override
    public EntryKey hovered(double x, double y) {
        return drawable.getSlotUnderMouse(x, y)
                .flatMap(hit -> hit.slot().getDisplayedIngredient()).map(ingredients::key).orElse(null);
    }

    @Override
    public boolean input(double x, double y, InputConstants.Key key, int modifiers) {
        return drawable.getInputHandler().handleInput(x, y, new Input(key, modifiers, false));
    }

    @Override
    public boolean mousePressed(double x, double y, int button, int modifiers) {
        return mouseInput(x, y, button, modifiers, true);
    }

    @Override
    public void mouseReleased(double x, double y, int button, int modifiers) {
        mouseInput(x, y, button, modifiers, false);
    }

    private boolean mouseInput(double x, double y, int button, int modifiers, boolean pressed) {
        return drawable.getInputHandler().handleInput(x, y,
                new Input(InputConstants.Type.MOUSE.getOrCreate(button), modifiers, pressed));
    }

    @Override
    public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        return drawable.getInputHandler().handleMouseDragged(x, y, InputConstants.Type.MOUSE.getOrCreate(button), dx, dy);
    }

    @Override
    public boolean scroll(double x, double y, double delta) {
        //? if >=1.21 {
        return drawable.getInputHandler().handleMouseScrolled(x, y, 0, delta);
        //?} else {
        /*return drawable.getInputHandler().handleMouseScrolled(x, y, delta);
        *///?}
    }

    @Override
    public DelegateCanvas.Transfer transfer(AbstractContainerScreen<?> screen, boolean maxTransfer) {
        if (transferFailed) return null;
        try {
            return findTransfer(screen.getMenu(), maxTransfer);
        } catch (Throwable error) {
            failTransfer(error);
            return null;
        }
    }

    private <C extends AbstractContainerMenu> DelegateCanvas.Transfer findTransfer(C menu, boolean maxTransfer) {
        var player = Minecraft.getInstance().player;
        if (player == null) return null;
        IRecipeTransferHandler<C, R> handler = runtime.getRecipeTransferManager()
                .getRecipeTransferHandler(menu, drawable.getRecipeCategory()).orElse(null);
        if (handler == null) return null;
        R recipe = drawable.getRecipe();
        var slots = drawable.getRecipeSlotsView();
        var error = handler.transferRecipe(menu, recipe, slots, player, maxTransfer, false);
        boolean allowed = error == null || error.getType().allowsTransfer;
        TransferTooltip builder = new TransferTooltip();
        if (error != null) error.getTooltip(builder);
        List<Component> tooltip = builder.toLegacyToComponents();
        if (tooltip.isEmpty()) tooltip = List.of(Component.literal(allowed
                ? (maxTransfer ? "Transfer as many as possible" : "Transfer recipe") : "Cannot transfer recipe"));
        return new DelegateCanvas.Transfer(allowed, tooltip, () -> {
            try {
                var result = handler.transferRecipe(menu, recipe, slots, player, maxTransfer, true);
                return result == null || result.getType().allowsTransfer;
            } catch (Throwable failure) {
                failTransfer(failure);
                return false;
            }
        });
    }

    private void failTransfer(Throwable error) {
        transferFailed = true;
        JeiRecipeSource.LOGGER.warn("Could not transfer JEI recipe in {}", title, error);
    }

    private static final class TransferTooltip implements ITooltipBuilder {
        private final List<Component> lines = new ArrayList<>();

        @Override public void add(FormattedText text) {
            lines.add(text instanceof Component component ? component : Component.literal(text.getString()));
        }

        @Override public void addAll(Collection<? extends FormattedText> text) { text.forEach(this::add); }
        @Override public void add(TooltipComponent component) { }
        @Override public void setIngredient(ITypedIngredient<?> ingredient) { }
        //? if >=1.21 {
        @Override public void clear() { lines.clear(); }
        //?}
        @Override public List<Component> toLegacyToComponents() { return List.copyOf(lines); }
        @Override public void removeAll(List<Component> components) { lines.removeAll(components); }
    }

    private record Input(InputConstants.Key getKey, int getModifiers, boolean isSimulate) implements IJeiUserInput {
        @Override public boolean is(IJeiKeyMapping mapping) { return mapping.isActiveAndMatches(getKey); }
        @Override public boolean is(KeyMapping mapping) {
            return getKey.getType() == InputConstants.Type.MOUSE ? mapping.matchesMouse(getKey.getValue())
                    : mapping.matches(getKey.getType() == InputConstants.Type.KEYSYM ? getKey.getValue() : -1,
                    getKey.getType() == InputConstants.Type.SCANCODE ? getKey.getValue() : -1);
        }
    }
}
