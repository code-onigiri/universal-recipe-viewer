package io.github.codeonigiri.urv.mc.platform;

import io.github.codeonigiri.urv.state.ViewerState;
import io.github.codeonigiri.urv.state.ViewerStateSnapshot;
import io.github.codeonigiri.urv.state.ViewerStateStorage;
import io.github.codeonigiri.urv.state.WorldScopeKey;
import net.minecraft.client.Minecraft;
import net.minecraft.world.level.storage.LevelResource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.TimeUnit;

final class WorldPersistence {
    private static final Logger LOGGER = LoggerFactory.getLogger(WorldPersistence.class);
    private static final long RETRY_DELAY = TimeUnit.SECONDS.toNanos(5);

    private final ViewerState state;
    private final ViewerStateStorage storage;
    private final Map<String, ViewerStateSnapshot> pending = new LinkedHashMap<>();
    private String scope;
    private long scopeRevision;
    private long recordedRevision;
    private boolean retryDelayed;
    private long retryAt;

    WorldPersistence(Path gameDirectory, ViewerState state) {
        this.state = state;
        storage = new ViewerStateStorage(gameDirectory.resolve("config").resolve("universal_recipe_viewer").resolve("worlds"));
    }

    static String scopeKey(Minecraft minecraft) {
        if (minecraft.level == null) return WorldScopeKey.DEFAULT;
        var server = minecraft.getSingleplayerServer();
        if (server != null) {
            return scopeKey(minecraft.gameDirectory.toPath(), server.getWorldPath(LevelResource.ROOT), null);
        }
        var remote = minecraft.getCurrentServer();
        return scopeKey(minecraft.gameDirectory.toPath(), null, remote == null ? null : remote.ip);
    }

    static String scopeKey(Path gameDirectory, Path worldDirectory, String serverAddress) {
        if (worldDirectory == null) return WorldScopeKey.multiplayer(serverAddress);
        Path game = gameDirectory.toAbsolutePath().normalize();
        Path world = worldDirectory.toAbsolutePath().normalize();
        return WorldScopeKey.singleplayer((world.startsWith(game) ? game.relativize(world) : world)
                .toString().replace(world.getFileSystem().getSeparator(), "/"));
    }

    long scopeRevision() { return scopeRevision; }

    void update(String nextScope) {
        Objects.requireNonNull(nextScope, "scope");
        boolean switched = !nextScope.equals(scope);
        recordDirtyState();
        if (!pending.isEmpty() && (switched || !retryDelayed || System.nanoTime() - retryAt >= 0)) savePending();
        if (!switched) return;
        scope = nextScope;
        ViewerStateSnapshot snapshot = pending.get(scope);
        state.restore(snapshot == null ? storage.load(scope) : snapshot);
        state.clearHistory();
        recordedRevision = state.getStateRevision();
        scopeRevision++;
    }

    void flush() {
        recordDirtyState();
        if (!pending.isEmpty()) savePending();
    }

    private void recordDirtyState() {
        long revision = state.getStateRevision();
        if (scope != null && recordedRevision != revision) {
            pending.put(scope, state.snapshot());
            recordedRevision = revision;
        }
    }

    private void savePending() {
        var iterator = pending.entrySet().iterator();
        while (iterator.hasNext()) {
            var entry = iterator.next();
            try {
                storage.save(entry.getKey(), entry.getValue());
                iterator.remove();
            } catch (IOException | SecurityException error) {
                LOGGER.warn("Could not save URV world state", error);
            }
        }
        retryDelayed = !pending.isEmpty();
        retryAt = System.nanoTime() + RETRY_DELAY;
    }
}
