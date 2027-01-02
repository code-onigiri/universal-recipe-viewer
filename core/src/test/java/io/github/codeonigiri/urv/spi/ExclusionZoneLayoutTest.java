package io.github.codeonigiri.urv.spi;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Random;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ExclusionZoneLayoutTest {
    @Test
    void rectangleUsesHalfOpenCoordinatesAndValueEquality() {
        GuiRect rect = new GuiRect(-3, 2, 5, 4);
        assertTrue(rect.contains(-3, 2));
        assertTrue(rect.contains(1.999, 5.999));
        assertFalse(rect.contains(2, 5));
        assertFalse(rect.contains(1, 6));
        assertFalse(rect.contains(Double.NaN, 2));
        assertTrue(rect.intersects(new GuiRect(1, 5, 2, 2)));
        assertFalse(rect.intersects(new GuiRect(2, 2, 5, 4)));
        assertEquals(rect, new GuiRect(-3, 2, 5, 4));
        assertEquals(rect.hashCode(), new GuiRect(-3, 2, 5, 4).hashCode());
        assertNotEquals(rect, new GuiRect(-3, 2, 5, 3));
        GuiRect empty = new GuiRect(0, 3, 1, -1);
        assertTrue(empty.isEmpty());
        assertFalse(empty.contains(0, 3));
        assertFalse(rect.intersects(empty));
        assertTrue(new GuiRect(Integer.MAX_VALUE, 0, 2, 1).contains(Integer.MAX_VALUE + 1d, 0));
    }

    @Test
    void selectsEachSideAndCanShrinkEitherDimension() {
        GuiRect screen = new GuiRect(0, 0, 120, 100);
        GuiRect container = new GuiRect(40, 10, 40, 70);
        List<GuiRect> exclusions = Arrays.asList(new GuiRect(0, 40, 20, 20), new GuiRect(80, 0, 40, 20));
        assertEquals(new GuiRect(20, 0, 20, 100),
                ExclusionZoneLayout.findPanelBounds(screen, container, exclusions, ExclusionZoneLayout.Side.LEFT,
                        15, 10).get());
        assertEquals(new GuiRect(80, 20, 40, 80),
                ExclusionZoneLayout.findPanelBounds(screen, container, exclusions, ExclusionZoneLayout.Side.RIGHT,
                        15, 10).get());
        assertEquals(new GuiRect(0, 0, 40, 100),
                ExclusionZoneLayout.findPanelBounds(screen, container, Collections.emptyList(),
                        ExclusionZoneLayout.Side.LEFT, 40, 100).get());
    }

    @Test
    void handlesOffScreenEmptyAndFullyBlockedZones() {
        GuiRect bounds = new GuiRect(2, 3, 10, 15);
        assertEquals(bounds, ExclusionZoneLayout.largestFreeRectangle(bounds,
                Arrays.asList(new GuiRect(-10, -10, 2, 2), new GuiRect(3, 4, 0, 10)), 1, 1).get());
        assertFalse(ExclusionZoneLayout.largestFreeRectangle(bounds,
                Collections.singletonList(new GuiRect(0, 0, 100, 100)), 1, 1).isPresent());
        assertFalse(ExclusionZoneLayout.largestFreeRectangle(bounds, Collections.emptyList(), 11, 1).isPresent());
        assertThrows(IllegalArgumentException.class,
                () -> ExclusionZoneLayout.largestFreeRectangle(bounds, Collections.emptyList(), 0, 1));
    }

    @Test
    void findsLargestAreaAcrossMultipleOverlappingZones() {
        Random random = new Random(857);
        GuiRect bounds = new GuiRect(0, 0, 7, 7);
        for (int i = 0; i < 50; i++) {
            List<GuiRect> zones = Arrays.asList(zone(random), zone(random), zone(random), zone(random));
            int bestArea = 0;
            for (int x = 0; x < 7; x++) {
                for (int y = 0; y < 7; y++) {
                    for (int w = 2; w <= 7 - x; w++) {
                        for (int h = 2; h <= 7 - y; h++) {
                            GuiRect candidate = new GuiRect(x, y, w, h);
                            if (zones.stream().noneMatch(candidate::intersects)) bestArea = Math.max(bestArea, w * h);
                        }
                    }
                }
            }
            GuiRect result = ExclusionZoneLayout.largestFreeRectangle(bounds, zones, 2, 2)
                    .orElse(new GuiRect(0, 0, 0, 0));
            assertEquals(bestArea, result.getWidth() * result.getHeight());
            assertTrue(zones.stream().noneMatch(result::intersects));
        }
    }

    private GuiRect zone(Random random) {
        return new GuiRect(random.nextInt(9) - 1, random.nextInt(9) - 1,
                random.nextInt(5), random.nextInt(5));
    }
}
