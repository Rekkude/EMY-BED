package io.recodex.bedwars.platform;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Priority-ordered, anti-flicker ActionBar router (1.8.8 & 1.21.4 safe, pure Java).
 * No redundant persistent base line: returns "" when no alert is active.
 * Priorities: P1 (critical) > P2 (alerts) > P3 (info).
 */
public final class ActionBarRouter {
    public static final long DEFAULT_ALERT_TTL_MS = 1800L;
    public static final int P1_CRITICAL = 1;
    public static final int P2_ALERT = 2;
    public static final int P3_INFO = 3;

    public enum Channel {
        ACTIONBAR,
        CHAT
    }

    private static final class Alert {
        final String message;
        final int priority;
        final long expiresAtMs;

        Alert(String message, int priority, long expiresAtMs) {
            this.message = message;
            this.priority = priority;
            this.expiresAtMs = expiresAtMs;
        }
    }

    private final Map<UUID, Alert> alerts = new HashMap<>();
    private final Map<UUID, String> lastSent = new HashMap<>();

    public static Channel parseChannel(String raw) {
        if (raw == null) return Channel.ACTIONBAR;
        return "CHAT".equals(raw.trim().toUpperCase(Locale.ROOT)) ? Channel.CHAT : Channel.ACTIONBAR;
    }

    public void pushAlert(UUID playerId, String message, long nowMs, long ttlMs) {
        pushAlert(playerId, message, P2_ALERT, nowMs, ttlMs);
    }

    public void pushAlert(UUID playerId, String message, long nowMs) {
        pushAlert(playerId, message, P2_ALERT, nowMs, DEFAULT_ALERT_TTL_MS);
    }

    /** Pushes an alert only if no higher-priority alert is currently active. */
    public boolean pushAlert(UUID playerId, String message, int priority, long nowMs, long ttlMs) {
        if (playerId == null || message == null || message.isEmpty()) return false;
        int safePrio = Math.max(P1_CRITICAL, Math.min(P3_INFO, priority));
        Alert cur = alerts.get(playerId);
        if (cur != null && nowMs < cur.expiresAtMs && safePrio > cur.priority) {
            return false; // lower priority never overwrites higher active priority
        }
        long safeTtl = Math.max(250L, Math.min(5000L, ttlMs > 0L ? ttlMs : DEFAULT_ALERT_TTL_MS));
        alerts.put(playerId, new Alert(message, safePrio, nowMs + safeTtl));
        return true;
    }

    /** Returns active alert text, or "" if none is active (no redundant base line). */
    public String resolve(UUID playerId, long nowMs) {
        if (playerId == null) return "";
        Alert a = alerts.get(playerId);
        if (a != null) {
            if (nowMs < a.expiresAtMs) return a.message;
            alerts.remove(playerId);
        }
        return "";
    }

    public String resolve(UUID playerId, String ignoredBaseLine, long nowMs) {
        return resolve(playerId, nowMs);
    }

    /** Anti-spam: returns non-null only when there is a real change to send. */
    public String nextToSend(UUID playerId, long nowMs) {
        if (playerId == null) return null;
        String current = resolve(playerId, nowMs);
        String prev = lastSent.get(playerId);
        if (current.isEmpty()) {
            if (prev != null && !prev.isEmpty()) {
                lastSent.remove(playerId);
                return ""; // single clear packet when alert expires
            }
            return null;
        }
        if (current.equals(prev)) return null;
        lastSent.put(playerId, current);
        return current;
    }

    public boolean hasActiveAlert(UUID playerId, long nowMs) {
        if (playerId == null) return false;
        Alert a = alerts.get(playerId);
        if (a == null) return false;
        if (nowMs >= a.expiresAtMs) {
            alerts.remove(playerId);
            return false;
        }
        return true;
    }

    public void clearPlayer(UUID playerId) {
        if (playerId != null) {
            alerts.remove(playerId);
            lastSent.remove(playerId);
        }
    }

    public void clearAll() {
        alerts.clear();
        lastSent.clear();
    }
}
