package io.recodex.bedwars.platform;

import java.util.*;

/**
 * Pure-Java state tracker for "La Bóveda del Cielo" waiting activities:
 * - Parkour del Balcón Dorado timer & 5s anti-spam cooldown
 * - Fiebre del Oro cosmetic waiting score (discarded completely on PLAYING)
 * - Containment guard (radio > 11 or Y < 94)
 * Zero Bukkit dependencies for deterministic unit testing.
 */
public final class VaultActivitiesRules {
    public static final double VAULT_CONTAIN_RADIUS = 11.0;
    public static final double VAULT_MIN_Y = 94.0;
    public static final long PARKOUR_COOLDOWN_MS = 5_000L;

    private final Map<UUID, Long> parkourStartMs = new HashMap<>();
    private final Map<UUID, Long> parkourCooldownMs = new HashMap<>();
    private final Map<UUID, Integer> waitGold = new HashMap<>();

    public static boolean shouldRescueFromVault(double x, double y, double z) {
        return Math.hypot(x - 0.5, z - 0.5) > VAULT_CONTAIN_RADIUS || y < VAULT_MIN_Y;
    }

    public void startParkour(UUID id, long nowMs) {
        if (id == null) return;
        parkourStartMs.put(id, nowMs);
    }

    /** Returns formatted completion line if not on cooldown, or null if spam-throttled. */
    public String finishParkour(UUID id, String playerName, long nowMs) {
        if (id == null) return null;
        if (nowMs < parkourCooldownMs.getOrDefault(id, 0L)) return null;
        Long start = parkourStartMs.remove(id);
        double secs = start == null ? 0.0 : Math.max(0.1, (nowMs - start) / 1000.0);
        parkourCooldownMs.put(id, nowMs + PARKOUR_COOLDOWN_MS);
        return String.format(Locale.ROOT, "\u00a76\u2726 \u00a7f%s complet\u00f3 el Parkour de la B\u00f3veda en \u00a7e%.1fs\u00a7f.", playerName, secs);
    }

    public int collectWaitGold(UUID id) {
        if (id == null) return 0;
        int next = waitGold.getOrDefault(id, 0) + 1;
        waitGold.put(id, next);
        return next;
    }

    public int waitGoldOf(UUID id) {
        return id == null ? 0 : waitGold.getOrDefault(id, 0);
    }

    public static String formatWaitGoldActionBar(int score) {
        return "\u00a76\u2726 Oro de Espera: \u00a7e" + score + " \u00a78| \u00a77Iniciando...";
    }

    public void clearPlayer(UUID id) {
        if (id == null) return;
        parkourStartMs.remove(id);
        parkourCooldownMs.remove(id);
        waitGold.remove(id);
    }

    public void clearAll() {
        parkourStartMs.clear();
        parkourCooldownMs.clear();
        waitGold.clear();
    }
}
