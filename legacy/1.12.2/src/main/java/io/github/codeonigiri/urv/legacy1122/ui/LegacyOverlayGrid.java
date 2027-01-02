package io.github.codeonigiri.urv.legacy1122.ui;

import io.github.codeonigiri.urv.spi.GuiRect;

final class LegacyOverlayGrid {
    private final GuiRect bounds;
    private final int columns;
    private final int capacity;
    private final int size;
    private final int page;

    LegacyOverlayGrid(GuiRect bounds, int size, int requestedPage) {
        this.bounds = bounds;
        this.size = size;
        columns = Math.max(0, bounds.getWidth() / LegacyOverlayGraphics.SLOT);
        capacity = columns * Math.max(0, bounds.getHeight() / LegacyOverlayGraphics.SLOT);
        page = Math.max(0, Math.min(requestedPage, pages() - 1));
    }

    int pages() { return capacity == 0 || size == 0 ? 1 : 1 + (size - 1) / capacity; }
    int page() { return page; }
    int start() { return page * capacity; }
    int end() { return start() + Math.min(capacity, size - start()); }

    GuiRect slot(int index) {
        int position = index - start();
        int pitch = LegacyOverlayGraphics.SLOT;
        return new GuiRect(bounds.getX() + position % columns * pitch, bounds.getY() + position / columns * pitch,
                pitch, pitch);
    }
}
