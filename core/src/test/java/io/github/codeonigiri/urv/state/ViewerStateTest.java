package io.github.codeonigiri.urv.state;

import io.github.codeonigiri.urv.ir.EntryKey;
import org.junit.jupiter.api.Test;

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
}
