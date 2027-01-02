package io.github.codeonigiri.urv.state;

import io.github.codeonigiri.urv.ir.EntryKey;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.Set;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ViewerStateStorageTest {
    @TempDir
    Path temp;

    @Test
    void atomicallyReplacesOneScopeOnlyAndLeavesNoTempFiles() throws IOException {
        Path baseDir = temp.resolve("scopes");
        ViewerStateStorage storage = new ViewerStateStorage(baseDir);
        String world = WorldScopeKey.singleplayer("my world");
        String server = WorldScopeKey.multiplayer("[::1]:25566");
        EntryKey item = EntryKey.item("test:item", 1);
        ViewerState state = new ViewerState();
        state.addFavorite(item);
        storage.save(world, state.snapshot());
        state.removeFavorite(item);
        state.pinTree(item, 14);
        storage.save(server, state.snapshot());
        state.setWorkspaceComparing(true);
        storage.save(server, state.snapshot());

        assertEquals(Collections.singletonList(item), storage.load(world).getFavorites());
        assertNull(storage.load(world).getPinnedTarget());
        ViewerStateSnapshot loaded = storage.load(server);
        assertTrue(loaded.getFavorites().isEmpty());
        assertEquals(item, loaded.getPinnedTarget());
        assertEquals(14, loaded.getBatchSize());
        assertTrue(loaded.isWorkspaceComparing());
        assertEquals(ViewerStateCodec.encode(loaded),
                new String(Files.readAllBytes(baseDir.resolve(server + ".json")), StandardCharsets.UTF_8));
        assertEquals(Arrays.asList(server + ".json", world + ".json").stream().collect(Collectors.toSet()),
                filenames(baseDir));
    }

    @Test
    void returnsDefaultsForMissingCorruptAndInvalidScopes() throws IOException {
        ViewerStateStorage storage = new ViewerStateStorage(temp);
        assertTrue(storage.load(WorldScopeKey.DEFAULT).getFavorites().isEmpty());
        Files.write(temp.resolve("default.json"), "{broken".getBytes(StandardCharsets.UTF_8));
        assertEquals(ViewerMode.EMI_LIKE, storage.load(WorldScopeKey.DEFAULT).getMode());
        Files.write(temp.resolve("default.json"), new byte[] { (byte) 0xff });
        assertEquals(1, storage.load(WorldScopeKey.DEFAULT).getBatchSize());

        assertFalse(storage.load("../escape").isWorkspaceComparing());
        assertThrows(IllegalArgumentException.class, () -> storage.save("../escape", ViewerStateSnapshot.empty()));
        assertEquals(Collections.singleton("default.json"), filenames(temp));
    }

    @Test
    void removesTemporaryFileWhenAtomicMoveFails() throws IOException {
        ViewerStateStorage storage = new ViewerStateStorage(temp);
        Path blocked = Files.createDirectory(temp.resolve("default.json"));
        Files.createFile(blocked.resolve("existing"));
        assertThrows(IOException.class, () -> storage.save(WorldScopeKey.DEFAULT, ViewerStateSnapshot.empty()));
        assertTrue(Files.exists(blocked.resolve("existing")));
        assertEquals(Collections.singleton("default.json"), filenames(temp));
    }

    private Set<String> filenames(Path dir) throws IOException {
        try (Stream<Path> files = Files.list(dir)) {
            return files.map(path -> path.getFileName().toString()).collect(Collectors.toSet());
        }
    }
}
