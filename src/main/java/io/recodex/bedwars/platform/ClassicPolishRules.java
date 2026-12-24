package io.recodex.bedwars.platform;

import java.util.Locale;
import java.util.Queue;

/**
 * Pure-Java rules for final BedWars CLASSIC polish (1.8.8 & 1.21.4 parity).
 * Zero Bukkit linkage — directly unit-testable.
 */
public final class ClassicPolishRules {
    public static final double MAX_SELF_EXPLOSION_DAMAGE = 2.5;
    public static final long DEFAULT_TRAP_COOLDOWN_MS = 3000L;

    private ClassicPolishRules() {}

    /** Pickaxe/Axe drop 1 tier on death, never below Tier 1 if already purchased. */
    public static int downgradeToolTier(int currentTier) {
        if (currentTier <= 0) return 0;
        return Math.max(1, currentTier - 1);
    }

    /** Permanent gear kept across death (shears & purchased armor tiers). */
    public static boolean isPermanentGear(String matName) {
        if (matName == null) return false;
        String m = matName.trim().toUpperCase(Locale.ROOT);
        if ("SHEARS".equals(m)) return true;
        return m.startsWith("CHAINMAIL_") || m.startsWith("IRON_") || m.startsWith("DIAMOND_");
    }

    /** Blast-proof glass blocks explosions & protects blocks behind them. */
    public static boolean isBlastProofGlass(String matName) {
        if (matName == null) return false;
        String m = matName.trim().toUpperCase(Locale.ROOT);
        return "GLASS".equals(m) || m.endsWith("_STAINED_GLASS") || "STAINED_GLASS".equals(m);
    }

    /** Caps self-damage from Fireball/TNT jumping so players can jump safely. */
    public static double capSelfExplosionDamage(double rawDamage) {
        if (!Double.isFinite(rawDamage) || rawDamage <= 0.0) return 0.0;
        return Math.min(MAX_SELF_EXPLOSION_DAMAGE, rawDamage);
    }

    /** Removes invisibility immediately when hit by an enemy player. */
    public static boolean shouldRevealInvisibilityOnDamage(boolean victimInvisible, boolean attackerIsEnemy) {
        return victimInvisible && attackerIsEnemy;
    }

    /** Consumes the oldest island trap in FIFO order if outside cooldown. */
    public static String consumeTrapFifo(Queue<String> queue, long nowMs, long lastTriggerMs, long cooldownMs) {
        if (queue == null || queue.isEmpty()) return null;
        if (lastTriggerMs > 0L && (nowMs - lastTriggerMs) < Math.max(0L, cooldownMs)) return null;
        return queue.poll();
    }
}
