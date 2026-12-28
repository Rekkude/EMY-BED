package io.recodex.bedwars.platform;

import java.util.*;

/**
 * Pure-Java void fall safety & anti-double-death guard across all arena states.
 * Zero Bukkit dependencies for deterministic unit testing.
 */
public final class VoidGuard {
    public static final int DEFAULT_SAFE_VOID_Y = 38;
    public static final double PRELOBBY_FALL_MARGIN = 8.0;

    private final Map<UUID, Long> lastVoidTick = new HashMap<>();

    /** Computes a safe void-y threshold (minStructureY - 8, clamped >= 0). */
    public static int safeVoidY(int minStructureY) {
        return Math.max(0, minStructureY - 8);
    }

    public static boolean shouldRescueWaiting(double playerY, double prelobbyY, double voidY) {
        return playerY < (prelobbyY - PRELOBBY_FALL_MARGIN) || playerY <= voidY;
    }

    public static boolean shouldRescueSpectator(double playerY, double voidY) {
        return playerY <= voidY;
    }

    public static boolean isVoidFall(double playerY, double voidY) {
        return playerY <= voidY;
    }

    /** Ensures a player can trigger void death at most once per server tick. */
    public boolean tryTriggerVoidDeath(UUID id, long tick) {
        if (id == null) return false;
        Long prev = lastVoidTick.get(id);
        if (prev != null && prev == tick) return false;
        lastVoidTick.put(id, tick);
        return true;
    }

    public void clearPlayer(UUID id) {
        lastVoidTick.remove(id);
    }

    public void clearAll() {
        lastVoidTick.clear();
    }
}
