package io.github.codeonigiri.urv.state;

import org.junit.jupiter.api.Test;

import java.util.Collections;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WorldScopeKeyTest {
    @Test
    void normalizesExplicitDefaultPortForHostsAndBracketedIpv6() {
        assertEquals(WorldScopeKey.multiplayer("example.com"), WorldScopeKey.multiplayer("Example.COM:25565"));
        assertEquals(WorldScopeKey.multiplayer("[::1]"), WorldScopeKey.multiplayer("[::1]:25565"));
        assertEquals(WorldScopeKey.multiplayer("[fe80::ab]"), WorldScopeKey.multiplayer("[FE80::AB]:25565"));
        assertNotEquals(WorldScopeKey.multiplayer("example.com"), WorldScopeKey.multiplayer("example.com:25566"));
        assertNotEquals(WorldScopeKey.multiplayer("[::1]"), WorldScopeKey.multiplayer("[::1]:25566"));
        assertNotEquals(WorldScopeKey.multiplayer("::abcd:25565"), WorldScopeKey.multiplayer("::abcd"));
    }

    @Test
    void namespacesWorldsAndNormalizesServerCaseAndWhitespace() {
        assertEquals("singleplayer_world-123", WorldScopeKey.singleplayer("world-123"));
        assertEquals("multiplayer_play.example.net", WorldScopeKey.multiplayer(" PLAY.example.NET "));
        assertEquals(WorldScopeKey.multiplayer("play.example.net:25566"),
                WorldScopeKey.multiplayer("PLAY.example.NET:25566"));
        assertNotEquals(WorldScopeKey.multiplayer("play.example.net:25565"),
                WorldScopeKey.multiplayer("play.example.net:25566"));
        assertNotEquals(WorldScopeKey.singleplayer("world"), WorldScopeKey.multiplayer("world"));
        assertNotEquals(WorldScopeKey.singleplayer("world"), WorldScopeKey.singleplayer("World"));
    }

    @Test
    void sanitizesUnsafeAndLongIdsWithoutConflatingThem() {
        String longId = String.join("", Collections.nCopies(300, "x"));
        String scoped = WorldScopeKey.singleplayer(longId);
        assertTrue(scoped.length() <= 200);
        assertNotEquals(scoped, WorldScopeKey.singleplayer(longId + "y"));
        assertNotEquals(WorldScopeKey.singleplayer("../saves/a"), WorldScopeKey.singleplayer(".._saves_a"));
        assertTrue(WorldScopeKey.singleplayer("../saves/a").matches("[a-z0-9._~-]+"));
        assertTrue(WorldScopeKey.multiplayer("[::1]:25565").matches("[a-z0-9._~-]+"));
    }

    @Test
    void missingWorldOrServerUsesTheDefaultScope() {
        assertEquals("default", WorldScopeKey.singleplayer(null));
        assertEquals("default", WorldScopeKey.singleplayer(" "));
        assertEquals("default", WorldScopeKey.multiplayer(null));
        assertEquals("default", WorldScopeKey.multiplayer(""));
    }
}
