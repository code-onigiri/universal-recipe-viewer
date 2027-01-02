package io.github.codeonigiri.urv.mc.platform;

import io.github.codeonigiri.urv.ir.EntryKey;
import io.github.codeonigiri.urv.state.ViewerMode;
import io.github.codeonigiri.urv.state.ViewerState;
import io.github.codeonigiri.urv.state.WorldScopeKey;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WorldPersistenceTest {
    @TempDir Path game;
    private final EntryKey item = EntryKey.item("test:favorite", 1);

    @Test
    void derivesKeysFromSavePathsOrNormalizedServerAddresses() {
        String a = WorldPersistence.scopeKey(game, game.resolve("saves/first"), "irrelevant");
        String b = WorldPersistence.scopeKey(game, game.resolve("saves/second"), null);
        assertTrue(a.startsWith("singleplayer_"));
        assertNotEquals(a, b);
        assertEquals(a, WorldPersistence.scopeKey(game, game.resolve("saves/other/../first"), null));
        assertEquals(a, WorldPersistence.scopeKey(game.resolve("moved"), game.resolve("moved/saves/first"), null));
        assertEquals(WorldScopeKey.multiplayer("example.org:25565"),
                WorldPersistence.scopeKey(game, null, " Example.Org:25565 "));
        assertEquals(WorldScopeKey.DEFAULT, WorldPersistence.scopeKey(game, null, null));
    }

    @Test
    void savesDirtyStateOnTicksAndSwitchesAndRestoresWithoutLeakingOtherState() {
        ViewerState state = new ViewerState();
        WorldPersistence persistence = new WorldPersistence(game, state);
        String world = WorldScopeKey.singleplayer("first");
        String server = WorldScopeKey.multiplayer("example.org");
        persistence.update(world);
        long scopeRevision = persistence.scopeRevision();
        assertFalse(Files.exists(path(world)));
        state.addFavorite(item);
        state.pinTree(item, 8);
        state.setDefaultRecipe(item, "test:default");
        state.pinComparisonRecipe("test:comparison");
        state.setMode(ViewerMode.WORKSPACE);
        state.setWorkspaceComparing(true);
        state.setFlowchartPan(-14.5, 20);
        state.setFlowchartZoom(2);
        state.pushHistory(item, false);
        persistence.update(world);
        assertEquals(scopeRevision, persistence.scopeRevision());
        assertTrue(Files.exists(path(world)));
        state.setBatchSize(16);
        persistence.update(server);
        assertEquals(scopeRevision + 1, persistence.scopeRevision());
        assertTrue(state.getFavorites().isEmpty());
        assertNull(state.getPinnedTarget());
        assertNull(state.getCurrentVisit());
        assertEquals(ViewerMode.EMI_LIKE, state.getMode());
        assertFalse(state.isWorkspaceComparing());
        assertEquals(1, state.getFlowchartZoom());

        state.addFavorite(EntryKey.fluid("test:water", 1));
        persistence.flush();
        assertTrue(Files.exists(path(server)));
        ViewerState reloaded = new ViewerState();
        WorldPersistence next = new WorldPersistence(game, reloaded);
        next.update(world);
        assertEquals(List.of(item), reloaded.getFavorites());
        assertEquals(item, reloaded.getPinnedTarget());
        assertEquals(16, reloaded.getBatchSize());
        assertEquals("test:default", reloaded.getDefaultRecipe(item));
        assertEquals(List.of("test:comparison"), reloaded.getComparisonRecipes());
        assertEquals(ViewerMode.WORKSPACE, reloaded.getMode());
        assertTrue(reloaded.isWorkspaceComparing());
        assertEquals(-14.5, reloaded.getFlowchartPanX());
        assertEquals(20, reloaded.getFlowchartPanY());
        assertEquals(2, reloaded.getFlowchartZoom());
        next.update(server);
        assertEquals(List.of(EntryKey.fluid("test:water", 1)), reloaded.getFavorites());
    }

    @Test
    void retainsAnUnsavedScopeThroughADiskFailureAndRetriesOnFlush() throws Exception {
        ViewerState state = new ViewerState();
        var persistence = new WorldPersistence(game, state);
        String world = WorldScopeKey.singleplayer("world");
        Path blocked = path(world);
        Files.createDirectories(blocked);
        Files.createFile(blocked.resolve("existing"));
        persistence.update(world);
        state.addFavorite(item);
        persistence.update(WorldScopeKey.DEFAULT);
        assertTrue(state.getFavorites().isEmpty());
        persistence.update(world);
        assertEquals(List.of(item), state.getFavorites());
        Files.delete(blocked.resolve("existing"));
        Files.delete(blocked);
        persistence.flush();
        assertTrue(Files.isRegularFile(blocked));
        ViewerState reloaded = new ViewerState();
        new WorldPersistence(game, reloaded).update(world);
        assertEquals(List.of(item), reloaded.getFavorites());
    }

    private Path path(String key) {
        return game.resolve("config/universal_recipe_viewer/worlds").resolve(key + ".json");
    }
}
