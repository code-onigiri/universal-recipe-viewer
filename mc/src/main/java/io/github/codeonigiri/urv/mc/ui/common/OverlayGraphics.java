package io.github.codeonigiri.urv.mc.ui.common;

import io.github.codeonigiri.urv.ir.EntryKey;
import io.github.codeonigiri.urv.mc.platform.PlatformStackHandle;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.math.BigDecimal;
import java.math.MathContext;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

public final class OverlayGraphics {
    public static final int SLOT = 18;
    public static final int TEXT = 0xFF404040;
    public static final int MUTED = 0xFF5E5E5E;
    public static final int WHITE = 0xFFFFFFFF;
    public static final int PANEL = 0xFFC6C6C6;
    public static final int RECESS = 0xFF8B8B8B;
    public static final int BACKDROP = 0xA0000000;
    private static final int BLACK = 0xFF000000;
    private static final int SHADE = 0xFF555555;
    private static final int INSET_SHADE = 0xFF373737;
    private static final int HOVER = 0xFFD8D8D8;
    private static final int PRESSED = 0xFF9E9E9E;
    private static final int SLOT_HOVER = 0x80FFFFFF;

    public final Minecraft minecraft = Minecraft.getInstance();
    public final GuiGraphics graphics;
    public final int mouseX;
    public final int mouseY;
    public final List<Hit> hits = new ArrayList<>();
    private ItemStack tooltip = ItemStack.EMPTY;
    private List<Component> tooltipText = List.of();
    private String tooltipExtra;

    public OverlayGraphics(GuiGraphics graphics, int mouseX, int mouseY) {
        this.graphics = graphics;
        this.mouseX = mouseX;
        this.mouseY = mouseY;
    }

    public void panel(Rect box) {
        raised(box, PANEL, 2, BLACK, false);
    }

    public void recessed(Rect box) {
        recessed(box, RECESS);
    }

    public void recessed(Rect box, int surface) {
        if (box.width < 2 || box.height < 2) return;
        fill(box, surface);
        bevel(box, 1, INSET_SHADE, WHITE);
    }

    private void raised(Rect box, int surface, int depth, int edge, boolean pressed) {
        if (box.width <= 2 || box.height <= 2) return;
        fill(box, edge);
        Rect inside = new Rect(box.x + 1, box.y + 1, box.width - 2, box.height - 2);
        fill(inside, surface);
        if (inside.width >= depth * 2 && inside.height >= depth * 2) {
            bevel(inside, depth, pressed ? SHADE : WHITE, pressed ? WHITE : SHADE);
        }
    }

    private void bevel(Rect box, int depth, int topLeft, int bottomRight) {
        fill(new Rect(box.x, box.y, box.width - depth, depth), topLeft);
        fill(new Rect(box.x, box.y + depth, depth, box.height - depth), topLeft);
        fill(new Rect(box.x + box.width - depth, box.y, depth, box.height), bottomRight);
        fill(new Rect(box.x + depth, box.y + box.height - depth, box.width - depth, depth), bottomRight);
    }

    public void node(Rect box, int surface, boolean selected) {
        int edge = selected ? WHITE : box.contains(mouseX, mouseY) ? HOVER : BLACK;
        raised(box, surface, 1, edge, selected);
    }

    public void fill(Rect box, int color) {
        graphics.fill(box.x, box.y, box.x + box.width, box.y + box.height, color);
    }

    public void text(String value, int x, int y, int width, int color) {
        if (width <= 0) return;
        graphics.drawString(minecraft.font, minecraft.font.plainSubstrByWidth(value, width), x, y, color,
                color == WHITE);
    }

    public void center(String value, Rect box, int color) {
        String visible = minecraft.font.plainSubstrByWidth(value, Math.max(0, box.width - 2));
        graphics.drawString(minecraft.font, visible, box.x + (box.width - minecraft.font.width(visible)) / 2,
                box.y + (box.height - minecraft.font.lineHeight) / 2, color, color == WHITE);
    }

    public void button(Rect box, String label, boolean active, Runnable action) {
        button(box, label, active, true, action);
    }

    public void button(Rect box, String label, boolean active, boolean enabled, Runnable action) {
        int surface = !enabled ? RECESS : active ? PRESSED : box.contains(mouseX, mouseY) ? HOVER : PANEL;
        raised(box, surface, 1, BLACK, active && enabled);
        center(label, box, enabled ? TEXT : MUTED);
        if (enabled) hits.add(new Hit(box, null, action));
    }

    public void tab(Rect box, String label, boolean active, Runnable action) {
        raised(box, active ? PANEL : PRESSED, active ? 2 : 1, BLACK, false);
        center(label, box, TEXT);
        hits.add(new Hit(box, null, action));
    }

    public void recipeTab(Rect box, EntryKey icon, String title, boolean active, Runnable action) {
        boolean hovered = box.contains(mouseX, mouseY);
        Rect face = active ? new Rect(box.x, box.y, box.width, box.height + 6) : box;
        raised(face, active ? PANEL : hovered ? HOVER : PANEL, 2, BLACK, false);
        if (active) fill(new Rect(box.x, box.y + box.height, box.width, 6), PANEL);
        if (icon != null) item(box.x + (box.width - 16) / 2, box.y + (box.height - 16) / 2, icon);
        else center(title.substring(0, title.offsetByCodePoints(0, Math.min(3, title.codePointCount(0, title.length())))),
                box, TEXT);
        hits.add(new Hit(box, null, action));
        if (hovered) tooltip(List.of(Component.literal(title)));
    }

    public void recipeSidebar(Rect box) {
        panel(box);
        fill(new Rect(box.x + box.width - 6, box.y + 3, 6, box.height - 6), PANEL);
    }

    public void slot(int x, int y, EntryKey key) {
        slot(x, y, key, null);
    }

    public void slot(int x, int y, EntryKey key, String extra) {
        Rect box = new Rect(x, y, SLOT, SLOT);
        recessed(box);
        renderSlot(box, key, extra);
    }

    public void gridSlot(int x, int y, EntryKey key) {
        renderSlot(new Rect(x, y, SLOT, SLOT), key, null);
    }

    private void renderSlot(Rect box, EntryKey key, String extra) {
        int x = box.x + 1;
        int y = box.y + 1;
        boolean hover = box.contains(mouseX, mouseY);
        if (key != null) item(x, y, key);
        if (hover) graphics.fill(RenderType.guiOverlay(), x, y, x + 16, y + 16, SLOT_HOVER);
        if (key == null) return;
        hits.add(new Hit(box, key, null));
        if (hover) {
            tooltip = stack(key);
            tooltipText = !tooltip.isEmpty() ? List.of() : key.getType() == EntryKey.Type.ITEM
                    ? List.of(Component.literal(key.getId()))
                    : List.of(Component.literal(key.getId()), Component.literal(key.formatAmount()));
            tooltipExtra = extra;
        }
    }

    public void item(int x, int y, EntryKey key) {
        if (key.getType() == EntryKey.Type.ITEM) {
            ItemStack stack = stack(key);
            graphics.renderItem(stack, x, y);
            graphics.renderItemDecorations(minecraft.font, stack, x, y);
        } else {
            for (var bridge : ViewerBridgeRegistry.active().values()) {
                if (bridge.drawIngredient(graphics, key, x, y)) return;
            }
            String symbol = key.getDomain().substring(0, 1).toUpperCase(Locale.ROOT);
            graphics.drawString(minecraft.font, symbol, x + (16 - minecraft.font.width(symbol)) / 2,
                    y + 4, WHITE, true);
        }
    }

    ItemStack stack(EntryKey key) {
        return PlatformStackHandle.fromEntryKey(key, minecraft);
    }

    public String name(EntryKey key) {
        ItemStack stack = stack(key);
        return stack.isEmpty() ? key.getId() : stack.getHoverName().getString();
    }

    public String entryLabel(EntryKey key, long amount) {
        return key.getUnit().isEmpty() ? amount + "× " + name(key)
                : key.withAmount(amount).formatAmount() + " " + name(key);
    }

    public String expectedLabel(EntryKey key, double amount) {
        String formatted = BigDecimal.valueOf(amount).round(new MathContext(4)).stripTrailingZeros().toPlainString();
        return key.getUnit().isEmpty() ? formatted + "× " + name(key)
                : formatted + " " + key.getUnit() + " " + name(key);
    }

    public void tooltip() {
        if (tooltipExtra != null) {
            var lines = new ArrayList<>(tooltip.isEmpty() ? tooltipText : Screen.getTooltipFromItem(minecraft, tooltip));
            lines.add(Component.literal(tooltipExtra));
            graphics.renderTooltip(minecraft.font, lines, tooltip.getTooltipImage(), mouseX, mouseY);
        } else if (!tooltipText.isEmpty()) graphics.renderComponentTooltip(minecraft.font, tooltipText, mouseX, mouseY);
        else if (!tooltip.isEmpty()) graphics.renderTooltip(minecraft.font, tooltip, mouseX, mouseY);
    }

    public void tooltip(List<Component> lines) {
        tooltip = ItemStack.EMPTY;
        tooltipText = lines;
        tooltipExtra = null;
    }

    public record Rect(int x, int y, int width, int height) {
        public boolean contains(double px, double py) {
            return px >= x && px < x + width && py >= y && py < y + height;
        }
    }

    public record Hit(Rect box, EntryKey key, Runnable action) {
    }
}
