package io.github.codeonigiri.urv.state;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Objects;

public final class ViewerStateStorage {
    private final Path baseDir;

    public ViewerStateStorage(Path baseDir) {
        this.baseDir = Objects.requireNonNull(baseDir, "baseDir");
    }

    public ViewerStateSnapshot load(String scopeKey) {
        try {
            byte[] data = Files.readAllBytes(resolve(scopeKey));
            return ViewerStateCodec.decode(StandardCharsets.UTF_8.newDecoder().decode(ByteBuffer.wrap(data)).toString());
        } catch (IOException | IllegalArgumentException | SecurityException unreadable) {
            return ViewerStateSnapshot.empty();
        }
    }

    public void save(String scopeKey, ViewerStateSnapshot snapshot) throws IOException {
        Path target = resolve(scopeKey);
        byte[] data = ViewerStateCodec.encode(snapshot).getBytes(StandardCharsets.UTF_8);
        Files.createDirectories(baseDir);
        Path temp = Files.createTempFile(baseDir, "viewer-state-", ".tmp");
        try {
            Files.write(temp, data);
            Files.move(temp, target, StandardCopyOption.ATOMIC_MOVE, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    private Path resolve(String scopeKey) {
        if (scopeKey == null || !scopeKey.matches("[a-z0-9_-][a-z0-9._~\\-]{0,199}")) {
            throw new IllegalArgumentException("Invalid world scope key");
        }
        return baseDir.resolve(scopeKey + ".json");
    }
}
