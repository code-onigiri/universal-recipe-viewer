package io.github.codeonigiri.urv.legacy1122.ui;

import io.github.codeonigiri.urv.ir.EntryKey;
import io.github.codeonigiri.urv.spi.GuiRect;

import java.util.ArrayList;
import java.util.List;

final class LegacyOverlayHits {
    private final List<Hit> hits = new ArrayList<>();
    private int mouseX;
    private int mouseY;

    void begin(int mouseX, int mouseY) {
        clear();
        this.mouseX = mouseX;
        this.mouseY = mouseY;
    }

    void clear() { hits.clear(); }

    void button(LegacyOverlayGraphics graphics, GuiRect rect, String label, boolean active,
                boolean enabled, Runnable action) {
        graphics.button(rect, label, active, enabled, rect.contains(mouseX, mouseY));
        if (enabled) hits.add(new Hit(rect, null, action));
    }

    void slot(LegacyOverlayGraphics graphics, GuiRect rect, EntryKey key, boolean favorite, GuiRect clip) {
        GuiRect visible = clip == null ? rect : intersect(rect, clip);
        boolean hovered = visible.contains(mouseX, mouseY);
        LegacyOverlayGraphics.slot(rect, hovered);
        if (key == null) return;
        graphics.entry(key, rect.getX() + 1, rect.getY() + 1);
        if (favorite) LegacyOverlayGraphics.fill(rect.getX() + 1, rect.getY() + 1, 2, 2, 0xFFFFD34E);
        if (!visible.isEmpty()) hits.add(new Hit(visible, key, null));
        if (hovered) graphics.entryTooltip(key);
    }

    Hit at(int x, int y) {
        for (int i = hits.size() - 1; i >= 0; i--) {
            Hit hit = hits.get(i);
            if (hit.rect.contains(x, y)) return hit;
        }
        return null;
    }

    private static GuiRect intersect(GuiRect a, GuiRect b) {
        int x = Math.max(a.getX(), b.getX()), y = Math.max(a.getY(), b.getY());
        return new GuiRect(x, y, Math.min(a.getX() + a.getWidth(), b.getX() + b.getWidth()) - x,
                Math.min(a.getY() + a.getHeight(), b.getY() + b.getHeight()) - y);
    }

    static final class Hit {
        private final GuiRect rect;
        final EntryKey key;
        final Runnable action;

        Hit(GuiRect rect, EntryKey key, Runnable action) {
            this.rect = rect;
            this.key = key;
            this.action = action;
        }
    }
}
