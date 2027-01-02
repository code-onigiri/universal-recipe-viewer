package io.github.codeonigiri.urv.spi;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.SortedSet;
import java.util.TreeSet;

public final class ExclusionZoneLayout {
    public enum Side { LEFT, RIGHT }

    private ExclusionZoneLayout() {
    }

    public static Optional<GuiRect> findPanelBounds(GuiRect screen, GuiRect container, List<GuiRect> exclusions,
                                                     Side side, int minWidth, int minHeight) {
        long left = screen.getX();
        long right = screen.right();
        if (!container.isEmpty()) {
            if (side == Side.LEFT) right = Math.min(right, container.getX());
            else left = Math.max(left, container.right());
        }
        return largestFreeRectangle(rect(left, screen.getY(), right, screen.bottom()), exclusions,
                minWidth, minHeight);
    }

    public static Optional<GuiRect> largestFreeRectangle(GuiRect bounds, List<GuiRect> exclusions,
                                                          int minWidth, int minHeight) {
        if (minWidth <= 0 || minHeight <= 0) throw new IllegalArgumentException("Minimum dimensions must be positive");
        if (bounds.getWidth() < minWidth || bounds.getHeight() < minHeight) return Optional.empty();

        SortedSet<Long> edges = new TreeSet<>();
        edges.add((long) bounds.getX());
        edges.add(bounds.right());
        List<GuiRect> obstacles = new ArrayList<>();
        for (GuiRect zone : exclusions) {
            if (!bounds.intersects(zone)) continue;
            GuiRect clipped = rect(Math.max(bounds.getX(), zone.getX()), Math.max(bounds.getY(), zone.getY()),
                    Math.min(bounds.right(), zone.right()), Math.min(bounds.bottom(), zone.bottom()));
            obstacles.add(clipped);
            edges.add((long) clipped.getX());
            edges.add(clipped.right());
        }
        obstacles.sort(Comparator.comparingInt(GuiRect::getY));

        GuiRect best = null;
        for (long left : edges) {
            for (long right : edges) {
                if (right - left < minWidth) continue;
                long top = bounds.getY();
                for (GuiRect zone : obstacles) {
                    if (zone.getX() >= right || zone.right() <= left) continue;
                    best = better(best, left, top, right, zone.getY(), minHeight);
                    top = Math.max(top, zone.bottom());
                }
                best = better(best, left, top, right, bounds.bottom(), minHeight);
            }
        }
        return Optional.ofNullable(best);
    }

    private static GuiRect better(GuiRect best, long left, long top, long right, long bottom, int minHeight) {
        if (bottom - top < minHeight || left > Integer.MAX_VALUE || top > Integer.MAX_VALUE) return best;
        long area = (right - left) * (bottom - top);
        if (best != null && area <= (long) best.getWidth() * best.getHeight()) return best;
        return rect(left, top, right, bottom);
    }

    private static GuiRect rect(long left, long top, long right, long bottom) {
        if (right <= left || bottom <= top || left > Integer.MAX_VALUE) return new GuiRect(0, 0, 0, 0);
        return new GuiRect((int) left, (int) top, (int) (right - left), (int) (bottom - top));
    }
}
