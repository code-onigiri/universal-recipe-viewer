package io.github.codeonigiri.urv.mc.ui.emi_like;

import io.github.codeonigiri.urv.ir.EntryKey;
import io.github.codeonigiri.urv.mc.platform.PlatformStackHandle;
import io.github.codeonigiri.urv.mc.ui.common.ViewerBridgeRegistry;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.List;

final class OverlayGraphics {
    static final int SLOT = 18;
    static final int TEXT = 0xFFF1EEFF;
    static final int MUTED = 0xFFBEBBD4;
    static final int ACCENT = 0xFFB39DFF;
    static final int PANEL = 0xEE201D30;
    static final int PANEL_EDGE = 0xFF554D70;
    static final int SLOT_BG = 0xFF302B43;
    static final int SLOT_HOVER = 0xFF685987;

    final Minecraft minecraft = Minecraft.getInstance();
    final GuiGraphics graphics;
    final int mouseX;
    final int mouseY;
    final List<Hit> hits = new ArrayList<>();
    private ItemStack tooltip = ItemStack.EMPTY;
    private List<Component> tooltipText = List.of();
    private String tooltipExtra;

    OverlayGraphics(GuiGraphics graphics, int mouseX, int mouseY) {
        this.graphics = graphics;
        this.mouseX = mouseX;
        this.mouseY = mouseY;
    }

    void panel(Rect box) {
        fill(box, PANEL);
        graphics.renderOutline(box.x, box.y, box.width, box.height, PANEL_EDGE);
    }

    void fill(Rect box, int color) {
        graphics.fill(box.x, box.y, box.x + box.width, box.y + box.height, color);
    }

    void text(String value, int x, int y, int width, int color) {
        if (width <= 0) return;
        graphics.drawString(minecraft.font, minecraft.font.plainSubstrByWidth(value, width), x, y, color);
    }

    void center(String value, Rect box, int color) {
        String visible = minecraft.font.plainSubstrByWidth(value, Math.max(0, box.width - 2));
        graphics.drawCenteredString(minecraft.font, visible, box.x + box.width / 2,
                box.y + (box.height - minecraft.font.lineHeight) / 2, color);
    }

    void button(Rect box, String label, boolean active, Runnable action) {
        button(box, label, active, true, action);
    }

    void button(Rect box, String label, boolean active, boolean enabled, Runnable action) {
        boolean hover = box.contains(mouseX, mouseY);
        fill(box, enabled && hover ? SLOT_HOVER : active ? 0xFF44375E : SLOT_BG);
        graphics.renderOutline(box.x, box.y, box.width, box.height, active ? ACCENT : PANEL_EDGE);
        center(label, box, enabled ? TEXT : MUTED);
        if (enabled) hits.add(new Hit(box, null, action));
    }

    void slot(int x, int y, EntryKey key, int color) {
        slot(x, y, key, color, null);
    }

    void slot(int x, int y, EntryKey key, int color, String extra) {
        Rect box = new Rect(x, y, SLOT, SLOT);
        boolean hover = box.contains(mouseX, mouseY);
        fill(box, hover ? SLOT_HOVER : SLOT_BG);
        graphics.renderOutline(x, y, SLOT, SLOT, color);
        if (key == null) return;
        item(x + 1, y + 1, key);
        ItemStack stack = stack(key);
        hits.add(new Hit(box, key, null));
        if (hover) {
            tooltip = stack;
            tooltipText = stack.isEmpty() ? List.of(Component.literal(key.getId())) : List.of();
            tooltipExtra = extra;
        }
    }

    void item(int x, int y, EntryKey key) {
        if (key.getType() == EntryKey.Type.ITEM) {
            ItemStack stack = stack(key);
            graphics.renderItem(stack, x, y);
            graphics.renderItemDecorations(minecraft.font, stack, x, y);
        } else {
            for (var bridge : ViewerBridgeRegistry.active().values()) {
                if (bridge.drawIngredient(graphics, key, x, y)) break;
            }
        }
    }

    ItemStack stack(EntryKey key) {
        return PlatformStackHandle.fromEntryKey(key, minecraft);
    }

    String name(EntryKey key) {
        ItemStack stack = stack(key);
        return stack.isEmpty() ? key.getId() : stack.getHoverName().getString();
    }

    void tooltip() {
        if (tooltipExtra != null) {
            var lines = new ArrayList<>(tooltip.isEmpty() ? tooltipText : Screen.getTooltipFromItem(minecraft, tooltip));
            lines.add(Component.literal(tooltipExtra));
            graphics.renderTooltip(minecraft.font, lines, tooltip.getTooltipImage(), mouseX, mouseY);
        } else if (!tooltipText.isEmpty()) graphics.renderComponentTooltip(minecraft.font, tooltipText, mouseX, mouseY);
        else if (!tooltip.isEmpty()) graphics.renderTooltip(minecraft.font, tooltip, mouseX, mouseY);
    }

    void tooltip(List<Component> lines) {
        tooltipText = lines;
        tooltipExtra = null;
    }

    record Rect(int x, int y, int width, int height) {
        boolean contains(double px, double py) {
            return px >= x && px < x + width && py >= y && py < y + height;
        }
    }

    record Hit(Rect box, EntryKey key, Runnable action) {
    }
}
