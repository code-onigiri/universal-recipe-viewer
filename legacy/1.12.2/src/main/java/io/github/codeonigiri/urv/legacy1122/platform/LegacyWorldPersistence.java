package io.github.codeonigiri.urv.legacy1122.platform;

import io.github.codeonigiri.urv.state.ViewerState;
import io.github.codeonigiri.urv.state.ViewerStateSnapshot;
import io.github.codeonigiri.urv.state.ViewerStateStorage;
import io.github.codeonigiri.urv.state.WorldScopeKey;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ServerData;
import net.minecraft.server.integrated.IntegratedServer;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

import java.io.IOException;
import java.net.SocketAddress;
import java.util.Iterator;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.TimeUnit;

final class LegacyWorldPersistence {
    private static final Logger LOGGER = LogManager.getLogger(LegacyWorldPersistence.class);
    private static final long SAVE_DELAY = TimeUnit.SECONDS.toNanos(5);

    private final ViewerState state;
    private final ViewerStateStorage storage;
    private final Map<String, ViewerStateSnapshot> pending = new LinkedHashMap<>();
    private String scope;
    private long recordedRevision;
    private long nextSave;

    LegacyWorldPersistence(ViewerState state, ViewerStateStorage storage) {
        this.state = state;
        this.storage = storage;
    }

    static String scopeKey(Minecraft minecraft) {
        if (minecraft.world == null) return WorldScopeKey.DEFAULT;
        IntegratedServer integrated = minecraft.getIntegratedServer();
        if (integrated != null) return WorldScopeKey.singleplayer(integrated.getFolderName());
        ServerData remote = minecraft.getCurrentServerData();
        if (remote != null) return WorldScopeKey.multiplayer(remote.serverIP);
        if (minecraft.getConnection() == null) return WorldScopeKey.DEFAULT;
        SocketAddress address = minecraft.getConnection().getNetworkManager().getRemoteAddress();
        return WorldScopeKey.multiplayer(address == null ? null : address.toString());
    }

    void update(String nextScope) {
        boolean changed = !nextScope.equals(scope);
        if (changed) {
            flush();
            scope = nextScope;
            ViewerStateSnapshot snapshot = pending.get(scope);
            state.restore(snapshot == null ? storage.load(scope) : snapshot);
            state.clearHistory();
            recordedRevision = state.getStateRevision();
        } else if (System.nanoTime() - nextSave >= 0) {
            flush();
        }
    }

    void flush() {
        if (scope != null && recordedRevision != state.getStateRevision()) {
            pending.put(scope, state.snapshot());
            recordedRevision = state.getStateRevision();
        }
        Iterator<Map.Entry<String, ViewerStateSnapshot>> iterator = pending.entrySet().iterator();
        while (iterator.hasNext()) {
            Map.Entry<String, ViewerStateSnapshot> entry = iterator.next();
            try {
                storage.save(entry.getKey(), entry.getValue());
                iterator.remove();
            } catch (IOException | SecurityException error) {
                LOGGER.warn("Could not save legacy URV world state", error);
            }
        }
        nextSave = System.nanoTime() + SAVE_DELAY;
    }
}
