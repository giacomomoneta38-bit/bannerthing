package com.example.bannerimages;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Holds the original download for players who are in the editor (the "gui" option), so the final
 * crop can be rendered from full quality rather than from the small preview.
 * One session per player; it expires after a few minutes.
 */
public final class EditSessions {
    private static final long TTL_MS = 10 * 60 * 1000L;
    private static final Map<UUID, Session> SESSIONS = new ConcurrentHashMap<>();

    public record Session(String id, byte[] source, String url, ProductRequest request, long createdMs) {}

    private EditSessions() {}

    public static String open(UUID player, byte[] source, String url, ProductRequest request) {
        purgeExpired();
        String id = UUID.randomUUID().toString();
        SESSIONS.put(player, new Session(id, source, url, request, System.currentTimeMillis()));
        return id;
    }

    /** Removes and returns the session if it is this player's current, unexpired one. */
    public static Session take(UUID player, String id) {
        Session s = SESSIONS.get(player);
        if (s == null || !s.id().equals(id)) return null;
        SESSIONS.remove(player, s);
        if (System.currentTimeMillis() - s.createdMs() > TTL_MS) return null;
        return s;
    }

    public static void drop(UUID player) {
        SESSIONS.remove(player);
    }

    public static void clear() {
        SESSIONS.clear();
    }

    private static void purgeExpired() {
        long now = System.currentTimeMillis();
        SESSIONS.values().removeIf(s -> now - s.createdMs() > TTL_MS);
    }
}
