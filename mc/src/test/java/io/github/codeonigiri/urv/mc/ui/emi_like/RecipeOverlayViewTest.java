package io.github.codeonigiri.urv.mc.ui.emi_like;

import io.github.codeonigiri.urv.ir.EntryKey;
import io.github.codeonigiri.urv.mc.ui.emi_like.RecipeOverlayView.RecipePage;
import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class RecipeOverlayViewTest {
    @Test
    void keepsTabsBelowWorkspaceAndPanelAboveTheBottomOnShortScreens() {
        int panelHeight = RecipeOverlayView.availablePanelHeight(240, 20);
        int panelTop = RecipeOverlayView.panelTop(240, panelHeight, 20);
        assertEquals(184, panelHeight);
        assertEquals(26, panelTop - 24);
        assertEquals(234, panelTop + panelHeight);
    }

    @Test
    void keepsCompactPanelsCenteredWhenThereIsRoomAboveTheTabs() {
        assertEquals(114, RecipeOverlayView.panelTop(360, 156, 20));
        assertEquals(0, RecipeOverlayView.availablePanelHeight(56, 20));
    }

    @Test
    void resolvesVanillaIconsFromTheLastCategorySegment() {
        assertEquals(EntryKey.item("minecraft:crafting_table", 1), RecipeOverlayView.vanillaCategoryIcon("crafting"));
        assertEquals(EntryKey.item("minecraft:name_tag", 1), RecipeOverlayView.vanillaCategoryIcon("minecraft:plugins/tag"));
        assertEquals(EntryKey.item("minecraft:brewing_stand", 1), RecipeOverlayView.vanillaCategoryIcon("plugin:brewing"));
    }

    @Test
    void leavesUnknownAndEmptyCategorySegmentsWithoutAnIcon() {
        assertNull(RecipeOverlayView.vanillaCategoryIcon("plugin:tag/other"));
        assertNull(RecipeOverlayView.vanillaCategoryIcon("plugin:tag/"));
        assertNull(RecipeOverlayView.vanillaCategoryIcon(""));
    }

    @Test
    void stacksRowsInOrderWithinTheAvailableHeight() {
        assertEquals(List.of(new RecipePage(0, 3, 200), new RecipePage(3, 5, 141)),
                RecipeOverlayView.paginate(List.of(76, 45, 69, 65, 71), 200));
    }

    @Test
    void clipsOversizedRowsAndKeepsThemOnTheirOwnPage() {
        assertEquals(List.of(new RecipePage(0, 1, 190), new RecipePage(1, 2, 76)),
                RecipeOverlayView.paginate(List.of(220, 76), 190));
    }

    @Test
    void createsNoPagesWithoutRowsOrAvailableHeight() {
        assertTrue(RecipeOverlayView.paginate(List.of(), 200).isEmpty());
        assertTrue(RecipeOverlayView.paginate(List.of(76), 0).isEmpty());
    }

    @Test
    void wrapsNavigationAtBothEnds() {
        assertEquals(1, RecipeOverlayView.wrappedPage(0, 1, 3));
        assertEquals(0, RecipeOverlayView.wrappedPage(2, 1, 3));
        assertEquals(2, RecipeOverlayView.wrappedPage(0, -1, 3));
        assertEquals(0, RecipeOverlayView.wrappedPage(0, -1, 1));
        assertEquals(0, RecipeOverlayView.wrappedPage(0, 1, 0));
    }
}
