package io.github.codeonigiri.urv.state;

import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Locale;

public final class WorldScopeKey {
    public static final String DEFAULT = "default";
    private static final String HEX = "0123456789abcdef";

    private WorldScopeKey() {
    }

    public static String singleplayer(String worldId) {
        if (worldId == null || worldId.trim().isEmpty()) return DEFAULT;
        return scoped("singleplayer_", worldId);
    }

    public static String multiplayer(String serverAddress) {
        if (serverAddress == null || serverAddress.trim().isEmpty()) return DEFAULT;
        String address = serverAddress.trim().toLowerCase(Locale.ROOT);
        if (address.endsWith(":25565")) {
            int portSeparator = address.lastIndexOf(':');
            if (portSeparator > 0 && (address.indexOf(':') == portSeparator
                    || address.startsWith("[") && address.indexOf(']') == portSeparator - 1)) {
                address = address.substring(0, portSeparator);
            }
        }
        return scoped("multiplayer_", address);
    }

    private static String scoped(String prefix, String id) {
        String safe = id.toLowerCase(Locale.ROOT).replaceAll("[^a-z0-9._-]", "_");
        if (safe.equals(id) && safe.length() <= 96) return prefix + safe;
        return prefix + safe.substring(0, Math.min(safe.length(), 96)) + "~" + digest(id);
    }

    private static String digest(String id) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            for (int i = 0; i < id.length(); i++) {
                char value = id.charAt(i);
                digest.update((byte) (value >>> 8));
                digest.update((byte) value);
            }
            byte[] bytes = digest.digest();
            StringBuilder hex = new StringBuilder(bytes.length * 2);
            for (byte value : bytes) hex.append(HEX.charAt((value & 0xff) >>> 4)).append(HEX.charAt(value & 0xf));
            return hex.toString();
        } catch (NoSuchAlgorithmException impossible) {
            throw new IllegalStateException(impossible);
        }
    }
}
