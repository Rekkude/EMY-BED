package io.recodex.bedwars.platform;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * 2-layer priority ActionBar router (1.8.8 & 1.21.4 safe, pure Java).
 * Layer 1 (base): persistent match telemetry every 20 ticks.
 * Layer 2 (alert): temporary TTL alert (1.5-2.0s) that suppresses base & chat spam.
 */
public final class ActionBarRouter {
    public static final long DEFAULT_ALERT_TTL_MS = 1800L;

    public enum Channel {
        ACTIONBAR,
        CHAT
    }

    private static final class Alert {
        final String message;
        final long expiresAtMs;

        Alert(String message, long expiresAtMs) {
            this.message = message;
            this.expiresAtMs = expiresAtMs;
        }
    }

    private final Map<UUID, Alert> alerts = new HashMap<>();

    public static Channel parseChannel(String raw) {
        if (raw == null) return Channel.ACTIONBAR;
        return "CHAT".equals(raw.trim().toUpperCase(Locale.ROOT)) ? Channel.CHAT : Channel.ACTIONBAR;
    }

    public void pushAlert(UUID playerId, String message, long nowMs, long ttlMs) {
        if (playerId == null || message == null || message.isEmpty()) return;
        long safeTtl = Math.max(250L, Math.min(5000L, ttlMs > 0L ? ttlMs : DEFAULT_ALERT_TTL_MS));
        alerts.put(playerId, new Alert(message, nowMs + safeTtl));
    }

    public void pushAlert(UUID playerId, String message, long nowMs) {
        pushAlert(playerId, message, nowMs, DEFAULT_ALERT_TTL_MS);
    }

    public String resolve(UUID playerId, String baseLine, long nowMs) {
        if (playerId == null) return baseLine == null ? "" : baseLine;
        Alert a = alerts.get(playerId);
        if (a != null) {
            if (nowMs < a.expiresAtMs) return a.message;
            alerts.remove(playerId);
        }
        return baseLine == null ? "" : baseLine;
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
        if (playerId != null) alerts.remove(playerId);
    }

    public void clearAll() {
        alerts.clear();
    }

    public static String formatBaseLine(String mapName, int kills, int finals, int aliveTeams, int alivePlayers) {
        String map = (mapName == null || mapName.trim().isEmpty()) ? "Arena" : mapName.trim();
        return "\u00a7f" + map + " \u00a78\u2022 \u00a77Bajas: \u00a7b" + Math.max(0, kills)
                + " \u00a78\u2022 \u00a77Finales: \u00a7e" + Math.max(0, finals)
                + " \u00a78\u2022 \u00a77Equipos: \u00a7a" + Math.max(0, aliveTeams)
                + " \u00a78(" + Math.max(0, alivePlayers) + ")";
    }
}
