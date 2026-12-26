package io.recodex.bedwars.platform;

import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * Pure-Java 4-tier priority BossBar state engine with strict dirty-checking (1.8.8-safe).
 * Guarantees alerts expire cleanly back to BASE/START and tracks zero strong Player references.
 */
public final class BossBarService {
    public enum Priority {
        BASE(1),
        START(2),
        EVENT(3),
        CRITICAL(4);

        public final int weight;
        Priority(int weight) { this.weight = weight; }
    }

    public enum Color {
        RED, PURPLE, YELLOW, GREEN, BLUE, WHITE
    }

    public enum Style {
        SOLID, SEGMENTED_6, SEGMENTED_10
    }

    public static final class BarState {
        public final String title;
        public final double progress;
        public final Color color;
        public final Style style;
        public final Priority priority;
        public final long expiresAtMs;

        public BarState(String title, double progress, Color color, Style style, Priority priority, long expiresAtMs) {
            this.title = title == null ? "" : title;
            this.progress = Math.max(0.0, Math.min(1.0, progress));
            this.color = color == null ? Color.BLUE : color;
            this.style = style == null ? Style.SOLID : style;
            this.priority = priority == null ? Priority.BASE : priority;
            this.expiresAtMs = expiresAtMs;
        }

        public boolean sameVisual(BarState other) {
            if (other == null) return false;
            return this.title.equals(other.title)
                    && this.color == other.color
                    && this.style == other.style
                    && Math.abs(this.progress - other.progress) < 1e-4;
        }
    }

    private final Map<String, BarState> arenaBase = new HashMap<>();
    private final Map<String, BarState> arenaAlert = new HashMap<>();
    private final Map<UUID, BarState> playerOverride = new HashMap<>();
    private final Map<UUID, BarState> lastSent = new HashMap<>();

    public void setArenaBase(String arenaId, String title, double progress, Color color, Style style, Priority priority) {
        if (arenaId == null) return;
        Priority p = (priority == Priority.START || priority == Priority.BASE) ? priority : Priority.BASE;
        arenaBase.put(arenaId, new BarState(title, progress, color, style, p, 0L));
    }

    public void pushArenaAlert(String arenaId, String title, double progress, Color color, Style style, Priority priority, long nowMs, long ttlMs) {
        if (arenaId == null) return;
        Priority p = (priority == Priority.CRITICAL || priority == Priority.EVENT) ? priority : Priority.EVENT;
        long exp = nowMs + Math.max(500L, ttlMs);
        BarState cur = arenaAlert.get(arenaId);
        if (cur != null && cur.expiresAtMs > nowMs && cur.priority.weight > p.weight) return;
        arenaAlert.put(arenaId, new BarState(title, progress, color, style, p, exp));
    }

    public void setPlayerAlert(UUID playerId, String title, double progress, Color color, Style style, Priority priority, long nowMs, long ttlMs) {
        if (playerId == null) return;
        long exp = ttlMs <= 0L ? 0L : (nowMs + ttlMs);
        playerOverride.put(playerId, new BarState(title, progress, color, style, priority, exp));
    }

    /** Returns the highest-priority active bar for player in arena (or null if none). */
    public BarState activeFor(UUID playerId, String arenaId, long nowMs) {
        BarState best = null;
        if (arenaId != null) {
            BarState base = arenaBase.get(arenaId);
            if (base != null) best = base;
            BarState alert = arenaAlert.get(arenaId);
            if (alert != null) {
                if (alert.expiresAtMs > 0L && nowMs >= alert.expiresAtMs) {
                    arenaAlert.remove(arenaId);
                } else if (best == null || alert.priority.weight >= best.priority.weight) {
                    best = alert;
                }
            }
        }
        if (playerId != null) {
            BarState ov = playerOverride.get(playerId);
            if (ov != null) {
                if (ov.expiresAtMs > 0L && nowMs >= ov.expiresAtMs) {
                    playerOverride.remove(playerId);
                } else if (best == null || ov.priority.weight >= best.priority.weight) {
                    best = ov;
                }
            }
        }
        return best;
    }

    /**
     * Strict dirty-check resolver: returns the BarState ONLY when visually changed since the last send.
     * Returns null when identical (avoiding redundant packets on unchanged ticks).
     */
    public BarState resolveIfDirty(UUID playerId, String arenaId, long nowMs) {
        if (playerId == null) return null;
        BarState wanted = activeFor(playerId, arenaId, nowMs);
        BarState prev = lastSent.get(playerId);
        if (wanted == null) {
            if (prev == null) return null;
            lastSent.remove(playerId);
            return null;
        }
        if (wanted.sameVisual(prev)) return null;
        lastSent.put(playerId, wanted);
        return wanted;
    }

    public boolean hadPrevious(UUID playerId) {
        return lastSent.containsKey(playerId);
    }

    public void removePlayer(UUID playerId) {
        if (playerId == null) return;
        playerOverride.remove(playerId);
        lastSent.remove(playerId);
    }

    public void clearArena(String arenaId) {
        if (arenaId == null) return;
        arenaBase.remove(arenaId);
        arenaAlert.remove(arenaId);
    }

    public void pruneExpired(long nowMs) {
        Iterator<Map.Entry<String, BarState>> itA = arenaAlert.entrySet().iterator();
        while (itA.hasNext()) {
            BarState s = itA.next().getValue();
            if (s.expiresAtMs > 0L && nowMs >= s.expiresAtMs) itA.remove();
        }
        Iterator<Map.Entry<UUID, BarState>> itP = playerOverride.entrySet().iterator();
        while (itP.hasNext()) {
            BarState s = itP.next().getValue();
            if (s.expiresAtMs > 0L && nowMs >= s.expiresAtMs) itP.remove();
        }
    }

    public void clearAll() {
        arenaBase.clear();
        arenaAlert.clear();
        playerOverride.clear();
        lastSent.clear();
    }

    public int trackedPlayers() { return lastSent.size(); }
    public int trackedArenas() { return arenaBase.size() + arenaAlert.size(); }
}
