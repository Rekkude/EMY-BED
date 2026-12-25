package io.recodex.bedwars.platform;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Pure-Java rules for CLASSIC votable Tactical EMY mode (1.8.8 & 1.21.4 safe).
 * Zero RNG, zero snowballs, deterministic cooldowns & channel cancellation.
 */
public final class TacticalEmyRules {
    public enum Variant {
        CLASSIC_PURE,
        TACTICAL_EMY
    }

    public static final int PULSE_FIRST_SEC = 150;   // 02:30
    public static final int PULSE_SECOND_SEC = 330;  // 05:30
    public static final int PULSE_WARN_SEC = 20;
    public static final long PULSE_CHANNEL_MS = 2500L;
    public static final int PULSE_REWARD_EMERALDS = 2;
    public static final int PULSE_SPEED_SECONDS = 15;

    public static final long RECALL_CHANNEL_MS = 3000L;
    public static final long RECALL_COOLDOWN_MS = 30_000L;
    public static final long TEMP_WALL_TTL_MS = 6_000L;
    public static final long TEMP_WALL_COOLDOWN_MS = 15_000L;
    public static final double KNOCK_PULSE_RADIUS = 3.0;
    public static final double KNOCK_PULSE_MAX_DAMAGE = 1.0; // 0.5 heart
    public static final long KNOCK_PULSE_COOLDOWN_MS = 12_000L;

    public enum TacticalItem {
        EMERGENCY_CRYSTAL(1, 2, 45_000L),
        BASE_RETURN(1, 3, 30_000L),
        TRACKER_COMPASS(1, 1, 0L),
        SOUND_DECOY(1, 3, 20_000L),
        BRIDGE_ANCHOR(1, 2, 25_000L);

        public final int maxInventory;
        public final int maxPerMatch;
        public final long cooldownMs;

        TacticalItem(int maxInventory, int maxPerMatch, long cooldownMs) {
            this.maxInventory = maxInventory;
            this.maxPerMatch = maxPerMatch;
            this.cooldownMs = cooldownMs;
        }
    }

    private final Map<UUID, Long> recallCooldowns = new HashMap<>();
    private final Map<UUID, Long> wallCooldowns = new HashMap<>();
    private final Map<UUID, Long> pulseCooldowns = new HashMap<>();
    private final Map<UUID, Map<TacticalItem, Integer>> matchPurchases = new HashMap<>();

    public boolean canBuyTactical(UUID id, TacticalItem item, int currentInInv) {
        if (id == null || item == null) return false;
        if (currentInInv >= item.maxInventory) return false;
        return purchasedCount(id, item) < item.maxPerMatch;
    }

    public boolean recordTacticalPurchase(UUID id, TacticalItem item, int currentInInv) {
        if (!canBuyTactical(id, item, currentInInv)) return false;
        Map<TacticalItem, Integer> m = matchPurchases.computeIfAbsent(id, k -> new HashMap<>());
        m.put(item, m.getOrDefault(item, 0) + 1);
        return true;
    }

    public int purchasedCount(UUID id, TacticalItem item) {
        if (id == null || item == null) return 0;
        Map<TacticalItem, Integer> m = matchPurchases.get(id);
        return m == null ? 0 : m.getOrDefault(item, 0);
    }

    public int remainingPurchases(UUID id, TacticalItem item) {
        if (item == null) return 0;
        return Math.max(0, item.maxPerMatch - purchasedCount(id, item));
    }

    public static Variant resolveVote(int pureVotes, int tacticalVotes) {
        return tacticalVotes > pureVotes ? Variant.TACTICAL_EMY : Variant.CLASSIC_PURE;
    }

    public static boolean isPulseWarning(int matchSeconds, int pulseTimeSec) {
        int delta = pulseTimeSec - matchSeconds;
        return delta > 0 && delta <= PULSE_WARN_SEC;
    }

    public static boolean canChannelContinue(boolean tookDamage, boolean moved) {
        return !tookDamage && !moved;
    }

    public static boolean isRecallComplete(long startedMs, long nowMs, boolean tookDamage, boolean moved) {
        if (!canChannelContinue(tookDamage, moved)) return false;
        return (nowMs - startedMs) >= RECALL_CHANNEL_MS;
    }

    public static boolean isPulseCaptureComplete(long startedMs, long nowMs, boolean tookDamage) {
        if (tookDamage) return false;
        return (nowMs - startedMs) >= PULSE_CHANNEL_MS;
    }

    public static double clampKnockPulseDamage(double rawDamage) {
        if (!Double.isFinite(rawDamage) || rawDamage <= 0.0) return 0.0;
        return Math.min(KNOCK_PULSE_MAX_DAMAGE, rawDamage);
    }

    public boolean tryUseRecall(UUID id, long nowMs) {
        return tryUseCooldown(recallCooldowns, id, nowMs, RECALL_COOLDOWN_MS);
    }

    public boolean tryUseTempWall(UUID id, long nowMs) {
        return tryUseCooldown(wallCooldowns, id, nowMs, TEMP_WALL_COOLDOWN_MS);
    }

    public boolean tryUseKnockPulse(UUID id, long nowMs) {
        return tryUseCooldown(pulseCooldowns, id, nowMs, KNOCK_PULSE_COOLDOWN_MS);
    }

    public long remainingCooldownMs(Map<UUID, Long> map, UUID id, long nowMs) {
        if (id == null) return 0L;
        Long ready = map.get(id);
        if (ready == null || nowMs >= ready) return 0L;
        return ready - nowMs;
    }

    private static boolean tryUseCooldown(Map<UUID, Long> map, UUID id, long nowMs, long cooldownMs) {
        if (id == null) return false;
        Long ready = map.get(id);
        if (ready != null && nowMs < ready) return false;
        map.put(id, nowMs + cooldownMs);
        return true;
    }

    public void clearPlayer(UUID id) {
        if (id == null) return;
        recallCooldowns.remove(id);
        wallCooldowns.remove(id);
        pulseCooldowns.remove(id);
    }

    public void clearAll() {
        recallCooldowns.clear();
        wallCooldowns.clear();
        pulseCooldowns.clear();
    }
}
