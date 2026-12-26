package io.recodex.bedwars.platform;

import java.util.Collection;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Pure-Java isolation and anti-spam rules for shared production hosts (e.g. ZentexGame 4 GB RAM,
 * Purpur 1.21.11 + Java 25 sharing a JVM with main Lobby and Survival worlds).
 * Zero Bukkit dependencies.
 */
public final class ZentexIsolation {
    public static final long DEFAULT_RATE_LIMIT_MS = 250L;

    private ZentexIsolation() {}

    /**
     * When standalone-lobby is false, PlayerJoinEvent must NEVER teleport, give hotbar items,
     * attach BossBar/Scoreboard, or modify join messages unless the player is reconnecting to an active match.
     */
    public static boolean shouldHandleLobbyJoin(boolean standaloneLobby, boolean hasActiveReconnectSession) {
        return standaloneLobby || hasActiveReconnectSession;
    }

    /**
     * Returns true only when a player/world event should be handled by EMY-BED.
     * In passive mode (standaloneLobby == false), players outside BedWars sessions,
     * arena worlds, and studio sessions are completely untouched.
     */
    public static boolean shouldHandlePlayerEvent(
            boolean standaloneLobby,
            boolean inBedWarsSession,
            boolean inArenaWorld,
            boolean isStudioEditor) {
        if (inBedWarsSession || inArenaWorld || isStudioEditor) return true;
        return standaloneLobby;
    }

    /**
     * Determines whether a world belongs to EMY-BED (registered rx_* arena world or explicit allowed-worlds entry).
     */
    public static boolean isBedWarsWorld(String worldName, Set<String> arenaWorldNames, Collection<String> allowedWorlds) {
        if (worldName == null || worldName.trim().isEmpty()) return false;
        String lower = worldName.trim().toLowerCase(Locale.ROOT);
        if (arenaWorldNames != null) {
            for (String aw : arenaWorldNames) {
                if (aw != null && aw.trim().toLowerCase(Locale.ROOT).equals(lower)) return true;
            }
        }
        if (lower.startsWith("rx_")) return true;
        if (allowedWorlds != null) {
            for (String wl : allowedWorlds) {
                if (wl != null && wl.trim().toLowerCase(Locale.ROOT).equals(lower)) return true;
            }
        }
        return false;
    }

    /**
     * If a player with an active BedWars session moves into a non-BedWars world
     * (via /lobby, /spawn, /mvtp, etc.), EMY-BED must cleanly leave their session and restore their snapshot.
     */
    public static boolean shouldExitSessionOnWorldChange(boolean inBedWarsSession, boolean targetIsBedWarsWorld) {
        return inBedWarsSession && !targetIsBedWarsWorld;
    }

    /** Unload idle arena worlds only when enabled, empty, not resetting, and currently loaded. */
    public static boolean shouldUnloadIdleArena(boolean unloadIdleEnabled, int activeMembers, boolean resetting, boolean worldLoaded) {
        return unloadIdleEnabled && activeMembers == 0 && !resetting && worldLoaded;
    }

    /** Per-player/per-action millisecond rate limiter to prevent spam/dupe clicks. */
    public static final class ActionRateLimiter {
        private final long windowMs;
        private final Map<UUID, Map<String, Long>> lastMs = new HashMap<>();

        public ActionRateLimiter() {
            this(DEFAULT_RATE_LIMIT_MS);
        }

        public ActionRateLimiter(long windowMs) {
            this.windowMs = Math.max(50L, windowMs);
        }

        public boolean allow(UUID playerId, String action, long nowMs) {
            if (playerId == null || action == null) return true;
            Map<String, Long> actions = lastMs.computeIfAbsent(playerId, k -> new HashMap<>());
            Long prev = actions.get(action);
            if (prev != null && nowMs - prev < windowMs) return false;
            actions.put(action, nowMs);
            return true;
        }

        public void clearPlayer(UUID playerId) {
            if (playerId != null) lastMs.remove(playerId);
        }

        public void clearAll() {
            lastMs.clear();
        }

        public int trackedPlayers() {
            return lastMs.size();
        }
    }
}
