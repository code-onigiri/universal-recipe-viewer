package io.github.codeonigiri.urv.legacy1710.ui;

import io.github.codeonigiri.urv.ir.EntryKey;
import io.github.codeonigiri.urv.legacy1710.platform.LegacyEntryKeys;
import io.github.codeonigiri.urv.legacy1710.platform.LegacyStackHandle;
import io.github.codeonigiri.urv.spi.GuiRect;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Gui;
import net.minecraft.client.gui.GuiScreen;
import net.minecraft.client.gui.ScaledResolution;
import net.minecraft.client.renderer.RenderHelper;
import net.minecraft.client.renderer.entity.RenderItem;
import net.minecraft.item.ItemStack;
import net.minecraftforge.fluids.FluidStack;
import org.lwjgl.opengl.GL11;

import java.util.Collections;
import java.util.List;

public final class LegacyOverlayGraphics {
    private static final RenderItem ITEMS = new RenderItem();
    private static final Tooltip TOOLTIP = new Tooltip();
    static final int PANEL = 0xFFC6C6C6;
    static final int TEXT = 0xFF303030;
    static final int WHITE = 0xFFFFFFFF;
    static final int DARK = 0xFF373737;
    static final int INSET = 0xFF8B8B8B;
    static final int SLOT = 18;

    private final Minecraft minecraft;
    private final int width;
    private final int height;
    private List<String> tooltip = Collections.emptyList();

    LegacyOverlayGraphics(Minecraft minecraft, int width, int height) {
        this.minecraft = minecraft;
        this.width = width;
        this.height = height;
    }

    static void fill(int x, int y, int width, int height, int color) {
        if (width > 0 && height > 0) Gui.drawRect(x, y, x + width, y + height, color);
    }

    static void panel(GuiRect box) {
        fill(box.getX(), box.getY(), box.getWidth(), box.getHeight(), 0xFF171717);
        bevel(inset(box, 1), PANEL, WHITE, 0xFF555555);
    }

    static GuiRect inset(GuiRect box, int padding) {
        return new GuiRect(box.getX() + padding, box.getY() + padding,
                box.getWidth() - padding * 2, box.getHeight() - padding * 2);
    }

    private static void bevel(GuiRect box, int surface, int top, int bottom) {
        int x = box.getX(), y = box.getY(), w = box.getWidth(), h = box.getHeight();
        if (w < 2 || h < 2) return;
        fill(x, y, w, h, surface);
        fill(x, y, w, 1, top);
        fill(x, y, 1, h, top);
        fill(x, y + h - 1, w, 1, bottom);
        fill(x + w - 1, y, 1, h, bottom);
    }

    void button(GuiRect box, String label, boolean active, boolean enabled, boolean hovered) {
        fill(box.getX(), box.getY(), box.getWidth(), box.getHeight(), DARK);
        bevel(inset(box, 1), !enabled ? 0xFFAAAAAA : hovered ? 0xFFE0DFEF : active ? WHITE : PANEL,
                active ? INSET : WHITE, active ? WHITE : INSET);
        center(label, box, enabled ? TEXT : 0xFF666666);
    }

    static void slot(GuiRect box, boolean hovered) {
        bevel(box, hovered ? 0xFFB4B4B4 : INSET, DARK, WHITE);
    }

    void entry(EntryKey key, int x, int y) {
        if (key == null) return;
        if (key.getType() == EntryKey.Type.FLUID) {
            FluidStack fluid = LegacyEntryKeys.toFluid(key);
            if (fluid != null) {
                int color = fluid.getFluid().getColor(fluid) | 0xFF000000;
                bevel(new GuiRect(x + 2, y + 2, 12, 12), color, WHITE, DARK);
            }
            return;
        }
        ItemStack stack = LegacyEntryKeys.toItem(key);
        if (stack == null) return;
        RenderHelper.enableGUIStandardItemLighting();
        GL11.glEnable(GL11.GL_DEPTH_TEST);
        try {
            ITEMS.renderItemAndEffectIntoGUI(minecraft.fontRenderer, minecraft.getTextureManager(), stack, x, y);
            ITEMS.renderItemOverlayIntoGUI(minecraft.fontRenderer, minecraft.getTextureManager(), stack, x, y, null);
        } finally {
            RenderHelper.disableStandardItemLighting();
            GL11.glDisable(GL11.GL_DEPTH_TEST);
        }
    }

    String name(EntryKey key) {
        LegacyStackHandle stack = LegacyStackHandle.fromEntryKey(key);
        return stack.toEntryKey() == null ? key.getId() : stack.displayName();
    }

    void entryTooltip(EntryKey key) {
        LegacyStackHandle stack = LegacyStackHandle.fromEntryKey(key);
        if (stack.toEntryKey() == null) {
            tooltip(key.getId());
        } else if (key.getType() == EntryKey.Type.FLUID) {
            tooltip = java.util.Arrays.asList(stack.displayName(), key.formatAmount());
        } else {
            tooltip = stack.tooltipLines(minecraft);
        }
    }

    void tooltip(String message) { tooltip = Collections.singletonList(message); }

    void drawTooltip(int x, int y) {
        if (!tooltip.isEmpty()) TOOLTIP.draw(minecraft, tooltip, x, y, width, height);
    }

    void text(String text, int x, int y, int maxWidth, int color) {
        if (maxWidth > 0) minecraft.fontRenderer.drawString(minecraft.fontRenderer.trimStringToWidth(text, maxWidth),
                x, y, color);
    }

    void center(String text, GuiRect box, int color) {
        if (box.getWidth() < 5) return;
        String trimmed = minecraft.fontRenderer.trimStringToWidth(text, box.getWidth() - 4);
        minecraft.fontRenderer.drawString(trimmed,
                box.getX() + (box.getWidth() - minecraft.fontRenderer.getStringWidth(trimmed)) / 2,
                box.getY() + (box.getHeight() - minecraft.fontRenderer.FONT_HEIGHT) / 2, color);
    }

    void clip(GuiRect box, Runnable draw) {
        int scale = new ScaledResolution(minecraft, minecraft.displayWidth, minecraft.displayHeight).getScaleFactor();
        boolean wasClipped = GL11.glIsEnabled(GL11.GL_SCISSOR_TEST);
        java.nio.IntBuffer previous = org.lwjgl.BufferUtils.createIntBuffer(16);
        if (wasClipped) GL11.glGetInteger(GL11.GL_SCISSOR_BOX, previous);
        int left = box.getX() * scale;
        int bottom = minecraft.displayHeight - (box.getY() + box.getHeight()) * scale;
        int right = left + box.getWidth() * scale, top = bottom + box.getHeight() * scale;
        if (wasClipped) {
            left = Math.max(left, previous.get(0));
            bottom = Math.max(bottom, previous.get(1));
            right = Math.min(right, previous.get(0) + previous.get(2));
            top = Math.min(top, previous.get(1) + previous.get(3));
        }
        GL11.glEnable(GL11.GL_SCISSOR_TEST);
        GL11.glScissor(left, bottom, Math.max(0, right - left), Math.max(0, top - bottom));
        try {
            draw.run();
        } finally {
            if (wasClipped) GL11.glScissor(previous.get(0), previous.get(1), previous.get(2), previous.get(3));
            else GL11.glDisable(GL11.GL_SCISSOR_TEST);
        }
    }
    private static final class Tooltip extends GuiScreen {
        void draw(Minecraft minecraft, List<String> text, int x, int y, int width, int height) {
            this.width = width;
            this.height = height;
            this.fontRendererObj = minecraft.fontRenderer;
            func_146283_a(text, x, y);
        }
    }
}
