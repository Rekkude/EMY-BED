package io.recodex.bedwars.platform;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Rejoin window tracker (default 45s) + spectator flight speed cycler (1.8.8-safe, pure Java).
 */
public final class RejoinAndSpectatorService {
    public static final int DEFAULT_WINDOW_SECONDS = 45;
    public static final float SPEED_NORMAL = 0.1f;
    public static final float SPEED_FAST = 0.2f;
    public static final float SPEED_TURBO = 0.35f;

    public static final class Entry {
        public final String arenaId;
        public final int team;
        public final long expiresAtMs;

        Entry(String arenaId, int team, long expiresAtMs) {
            this.arenaId = arenaId;
            this.team = team;
            this.expiresAtMs = expiresAtMs;
        }
    }

    private final Map<UUID, Entry> entries = new HashMap<>();

    public void recordDisconnect(UUID playerId, String arenaId, int team, long nowMs, int windowSeconds) {
        if (playerId == null || arenaId == null) return;
        long ms = Math.max(1L, windowSeconds) * 1000L;
        entries.put(playerId, new Entry(arenaId, team, nowMs + ms));
    }

    public boolean canRejoin(UUID playerId, String arenaId, boolean objectiveAlive, long nowMs) {
        Entry e = entries.get(playerId);
        if (e == null || !objectiveAlive) return false;
        if (arenaId != null && !arenaId.equals(e.arenaId)) return false;
        return nowMs <= e.expiresAtMs;
    }

    public Entry consumeRejoin(UUID playerId, boolean objectiveAlive, long nowMs) {
        Entry e = entries.remove(playerId);
        if (e == null || !objectiveAlive || nowMs > e.expiresAtMs) return null;
        return e;
    }

    public void clearArena(String arenaId) {
        if (arenaId == null) return;
        entries.values().removeIf(e -> arenaId.equals(e.arenaId));
    }

    public void clearAll() {
        entries.clear();
    }

    public static float nextFlySpeed(float current) {
        if (current < SPEED_FAST - 0.01f) return SPEED_FAST;
        if (current < SPEED_TURBO - 0.01f) return SPEED_TURBO;
        return SPEED_NORMAL;
    }

    public static String flySpeedLabel(float speed) {
        if (speed >= SPEED_TURBO - 0.01f) return "Turbo";
        if (speed >= SPEED_FAST - 0.01f) return "R\u00e1pido";
        return "Normal";
    }
}
