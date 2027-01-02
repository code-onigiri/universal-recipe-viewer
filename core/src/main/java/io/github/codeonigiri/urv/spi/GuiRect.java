package io.github.codeonigiri.urv.spi;

import java.util.Objects;

public final class GuiRect {
    private final int x;
    private final int y;
    private final int width;
    private final int height;

    public GuiRect(int x, int y, int width, int height) {
        this.x = x;
        this.y = y;
        this.width = width;
        this.height = height;
    }

    public int getX() { return x; }
    public int getY() { return y; }
    public int getWidth() { return width; }
    public int getHeight() { return height; }
    long right() { return (long) x + width; }
    long bottom() { return (long) y + height; }

    public boolean isEmpty() { return width <= 0 || height <= 0; }

    public boolean contains(double x, double y) {
        return !isEmpty() && x >= this.x && x < right() && y >= this.y && y < bottom();
    }

    public boolean intersects(GuiRect other) {
        return !isEmpty() && !other.isEmpty() && x < other.right() && other.x < right()
                && y < other.bottom() && other.y < bottom();
    }

    @Override
    public boolean equals(Object other) {
        if (!(other instanceof GuiRect)) return false;
        GuiRect rect = (GuiRect) other;
        return x == rect.x && y == rect.y && width == rect.width && height == rect.height;
    }

    @Override
    public int hashCode() { return Objects.hash(x, y, width, height); }
}
