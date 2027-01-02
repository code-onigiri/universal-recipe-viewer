package io.github.codeonigiri.urv.state;

import io.github.codeonigiri.urv.ir.EntryKey;
import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ViewerStateTest {
    private final EntryKey a = EntryKey.item("a", 1);
    private final EntryKey b = EntryKey.item("b", 1);
    private final ViewerState state = new ViewerState();

    @Test
    void favoritesAndDefaultsUseStackIdentity() {
        assertTrue(state.getFavorites().isEmpty());
        assertTrue(state.addFavorite(a));
        assertFalse(state.addFavorite(a.withAmount(4)));
        assertTrue(state.containsFavorite(a.withAmount(4)));
        assertEquals(Collections.singletonList(a), state.getFavorites());
        assertFalse(state.toggleFavorite(a));
        assertTrue(state.toggleFavorite(b));
        assertTrue(state.removeFavorite(b));
        assertNull(state.getDefaultRecipe(a));
        state.setDefaultRecipe(a.withAmount(32), "recipe");
        assertEquals("recipe", state.getDefaultRecipe(a));
        state.setDefaultRecipe(a, null);
        assertNull(state.getDefaultRecipe(a));
    }

    @Test
    void comparisonPinsAreUniqueAndKeepInsertionOrder() {
        assertTrue(state.pinComparisonRecipe("first"));
        assertTrue(state.pinComparisonRecipe("second"));
        assertFalse(state.pinComparisonRecipe("first"));
        assertTrue(state.isComparisonRecipePinned("first"));
        assertEquals(Arrays.asList("first", "second"), state.getComparisonRecipes());
        assertFalse(state.toggleComparisonRecipe("first"));
        assertFalse(state.isComparisonRecipePinned("first"));
        assertTrue(state.toggleComparisonRecipe("first"));
        assertEquals(Arrays.asList("second", "first"), state.getComparisonRecipes());
        assertTrue(state.unpinComparisonRecipe("second"));
        assertEquals(Collections.singletonList("first"), state.getComparisonRecipes());
        state.clearComparisonRecipes();
        assertTrue(state.getComparisonRecipes().isEmpty());
    }

    @Test
    void emptyComparisonPinsAreSafeToReadAndRemove() {
        assertTrue(state.getComparisonRecipes().isEmpty());
        assertFalse(state.unpinComparisonRecipe("missing"));
        assertFalse(state.isComparisonRecipePinned("missing"));
        state.clearComparisonRecipes();
        assertTrue(state.getComparisonRecipes().isEmpty());
    }

    @Test
    void comparisonPinsRejectNullAndCannotBeChangedThroughTheSnapshot() {
        assertThrows(NullPointerException.class, () -> state.pinComparisonRecipe(null));
        assertThrows(NullPointerException.class, () -> state.toggleComparisonRecipe(null));
        assertTrue(state.getComparisonRecipes().isEmpty());
        state.pinComparisonRecipe("first");
        assertThrows(UnsupportedOperationException.class, () -> state.getComparisonRecipes().clear());
        assertTrue(state.isComparisonRecipePinned("first"));
    }

    @Test
    void historyNavigatesAndDropsForwardBranch() {
        assertNull(state.back());
        assertNull(state.forward());
        ViewerState.RecipeVisit first = state.pushHistory(a, false);
        ViewerState.RecipeVisit second = state.pushHistory(a, true);
        assertTrue(second.isUses());
        assertEquals(first, state.back());
        assertEquals(second, state.forward());
        assertEquals(first, state.back());
        assertEquals(b, state.pushHistory(b, false).getTarget());
        assertNull(state.forward());
    }

    @Test
    void storesPinnedTargetBatchModeAndQuery() {
        assertEquals(ViewerMode.EMI_LIKE, state.getMode());
        state.pinTree(a.withAmount(4), 9);
        assertEquals(a, state.getPinnedTarget());
        assertEquals(9, state.getBatchSize());
        assertThrows(IllegalArgumentException.class, () -> state.setBatchSize(0));
        state.unpinTree();
        assertNull(state.getPinnedTarget());
        state.setMode(ViewerMode.WORKSPACE);
        state.setSearchQuery("#plank");
        assertEquals(ViewerMode.WORKSPACE, state.getMode());
        assertEquals("#plank", state.getSearchQuery());
    }

    @Test
    void snapshotReplacesPersistedFieldsAndLeavesTransientFieldsAlone() {
        state.addFavorite(a);
        state.addFavorite(b);
        state.pinTree(b, 24);
        state.setDefaultRecipe(a, "recipe-a");
        state.pinComparisonRecipe("recipe-b");
        state.setMode(ViewerMode.WORKSPACE);
        state.setWorkspaceComparing(true);
        state.setFlowchartPan(-21.5, 30);
        state.setFlowchartZoom(1.25);
        ViewerStateSnapshot snapshot = state.snapshot();
        assertThrows(UnsupportedOperationException.class, () -> snapshot.getFavorites().clear());
        assertThrows(UnsupportedOperationException.class, () -> snapshot.getComparisonRecipes().clear());
        assertThrows(UnsupportedOperationException.class, () -> state.getDefaultRecipes().clear());
        state.toggleFavorite(a);
        state.setDefaultRecipe(a, "other");
        state.setSearchQuery("transient");
        state.pushHistory(b, true);

        state.restore(snapshot);
        assertEquals(Arrays.asList(a, b), state.getFavorites());
        assertEquals(b, state.getPinnedTarget());
        assertEquals(24, state.getBatchSize());
        assertEquals(Collections.singletonMap(a, "recipe-a"), state.getDefaultRecipes());
        assertEquals(Collections.singletonList("recipe-b"), state.getComparisonRecipes());
        assertEquals(ViewerMode.WORKSPACE, state.getMode());
        assertTrue(state.isWorkspaceComparing());
        assertEquals(-21.5, state.getFlowchartPanX());
        assertEquals(30, state.getFlowchartPanY());
        assertEquals(1.25, state.getFlowchartZoom());
        assertEquals("transient", state.getSearchQuery());
        assertEquals(b, state.getCurrentVisit().getTarget());

        state.restore(null);
        assertTrue(state.getFavorites().isEmpty());
        assertNull(state.getPinnedTarget());
        assertEquals(1, state.getBatchSize());
        assertTrue(state.getDefaultRecipes().isEmpty());
        assertTrue(state.getComparisonRecipes().isEmpty());
        assertEquals(ViewerMode.EMI_LIKE, state.getMode());
        assertFalse(state.isWorkspaceComparing());
        assertEquals(0, state.getFlowchartPanX());
        assertEquals(0, state.getFlowchartPanY());
        assertEquals(1, state.getFlowchartZoom());
    }

    @Test
    void stateRevisionOnlyChangesForPersistedMutations() {
        assertEquals(0, state.getStateRevision());
        assertRevisionChange(() -> state.addFavorite(a));
        assertRevisionChange(() -> state.removeFavorite(a));
        assertRevisionChange(() -> state.pinTree(a, 5));
        assertRevisionChange(() -> state.setBatchSize(8));
        assertRevisionChange(() -> state.unpinTree());
        assertRevisionChange(() -> state.setDefaultRecipe(a, "recipe"));
        assertRevisionChange(() -> state.pinComparisonRecipe("recipe"));
        assertRevisionChange(() -> state.unpinComparisonRecipe("recipe"));
        assertRevisionChange(() -> state.pinComparisonRecipe("other"));
        assertRevisionChange(() -> state.clearComparisonRecipes());
        assertRevisionChange(() -> state.setMode(ViewerMode.WORKSPACE));
        assertRevisionChange(() -> state.setWorkspaceComparing(true));
        assertRevisionChange(() -> state.setFlowchartPan(12, 15));
        assertRevisionChange(() -> state.setFlowchartZoom(2));
        long revision = state.getStateRevision();
        state.removeFavorite(a);
        state.unpinTree();
        state.setBatchSize(8);
        state.setDefaultRecipe(a, "recipe");
        state.clearComparisonRecipes();
        state.setMode(ViewerMode.WORKSPACE);
        state.setWorkspaceComparing(true);
        state.setFlowchartPan(12, 15);
        state.setFlowchartZoom(2);
        state.setSearchQuery("query");
        state.pushHistory(b, true);
        state.restore(state.snapshot());
        assertThrows(IllegalArgumentException.class, () -> state.pinTree(b, 0));
        assertThrows(IllegalArgumentException.class, () -> state.setFlowchartPan(Double.POSITIVE_INFINITY, 0));
        assertThrows(IllegalArgumentException.class, () -> state.setFlowchartZoom(0));
        assertEquals(revision, state.getStateRevision());
        assertEquals(1, state.getDefaultRecipeRevision());
        assertRevisionChange(() -> state.restore(ViewerStateSnapshot.empty()));
        assertEquals(2, state.getDefaultRecipeRevision());
    }

    private void assertRevisionChange(Runnable mutation) {
        long before = state.getStateRevision();
        mutation.run();
        assertEquals(before + 1, state.getStateRevision());
    }
}
