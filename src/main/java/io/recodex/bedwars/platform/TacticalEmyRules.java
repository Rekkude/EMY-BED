package io.recodex.bedwars.platform;

import java.util.EnumMap;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Pure-Java rules for the 7 CLASSIC EMY tactical tools (1.8.8 & 1.21.4 safe).
 * Enabled by default in CLASSIC without requiring a prelobby vote.
 * Supports YAML overrides for max-per-match and shop cooldowns.
 */
public final class TacticalEmyRules {
    public enum Variant {
        CLASSIC_PURE,
        TACTICAL_EMY
    }

    public enum BuyStatus {
        OK,
        BED_ALIVE,
        INV_FULL,
        LIMIT_REACHED,
        COOLDOWN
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
        TRACKER_COMPASS("tracker", 1, 1, 0L, true),
        EMERGENCY_CRYSTAL("clutch_pad", 1, 2, 45_000L, false),
        BASE_RETURN("recall", 1, 2, 60_000L, false),
        RETENTION_NET("trap_web", 1, 5, 35_000L, false),
        SLIME_PAD("slime_pad", 1, 3, 30_000L, false),
        BRIDGE_ANCHOR("bridge_anchor", 1, 3, 35_000L, false),
        SOUND_DECOY("decoy_bell", 1, 3, 30_000L, false);

        public final String shopId;
        public final int maxInventory;
        public final int maxPerMatch;
        public final long cooldownMs;
        public final boolean requiresBedDestroyed;

        TacticalItem(String shopId, int maxInventory, int maxPerMatch, long cooldownMs, boolean requiresBedDestroyed) {
            this.shopId = shopId;
            this.maxInventory = maxInventory;
            this.maxPerMatch = maxPerMatch;
            this.cooldownMs = cooldownMs;
            this.requiresBedDestroyed = requiresBedDestroyed;
        }

        public static TacticalItem byShopId(String id) {
            if (id == null) return null;
            for (TacticalItem t : values()) if (t.shopId.equalsIgnoreCase(id)) return t;
            return null;
        }
    }

    private final Map<UUID, Long> recallCooldowns = new HashMap<>();
    private final Map<UUID, Long> wallCooldowns = new HashMap<>();
    private final Map<UUID, Long> pulseCooldowns = new HashMap<>();
    private final Map<UUID, Map<TacticalItem, Integer>> matchPurchases = new HashMap<>();
    private final Map<UUID, Map<TacticalItem, Long>> shopCooldowns = new HashMap<>();
    private final Map<TacticalItem, Integer> maxOverrides = new EnumMap<>(TacticalItem.class);
    private final Map<TacticalItem, Long> cooldownOverridesMs = new EnumMap<>(TacticalItem.class);

    public void setRuleOverride(TacticalItem item, int maxPerMatch, long cooldownMs) {
        if (item == null) return;
        if (maxPerMatch > 0) maxOverrides.put(item, maxPerMatch);
        if (cooldownMs >= 0L) cooldownOverridesMs.put(item, cooldownMs);
    }

    public void clearRuleOverrides() {
        maxOverrides.clear();
        cooldownOverridesMs.clear();
    }

    public int maxPerMatch(TacticalItem item) {
        if (item == null) return 0;
        Integer ov = maxOverrides.get(item);
        return ov != null ? ov : item.maxPerMatch;
    }

    public long shopCooldownMs(TacticalItem item) {
        if (item == null) return 0L;
        Long ov = cooldownOverridesMs.get(item);
        return ov != null ? ov : item.cooldownMs;
    }

    public long remainingShopCooldownMs(UUID id, TacticalItem item, long nowMs) {
        if (id == null || item == null) return 0L;
        Map<TacticalItem, Long> m = shopCooldowns.get(id);
        if (m == null) return 0L;
        Long ready = m.get(item);
        if (ready == null || nowMs >= ready) return 0L;
        return ready - nowMs;
    }

    public long remainingShopCooldownSec(UUID id, TacticalItem item, long nowMs) {
        long ms = remainingShopCooldownMs(id, item, nowMs);
        return ms <= 0L ? 0L : (ms + 999L) / 1000L;
    }

    public BuyStatus checkBuy(UUID id, TacticalItem item, int currentInInv, long nowMs, boolean ownBedAlive) {
        if (id == null || item == null) return BuyStatus.LIMIT_REACHED;
        if (item.requiresBedDestroyed && ownBedAlive) return BuyStatus.BED_ALIVE;
        if (purchasedCount(id, item) >= maxPerMatch(item)) return BuyStatus.LIMIT_REACHED;
        if (currentInInv >= item.maxInventory) return BuyStatus.INV_FULL;
        if (remainingShopCooldownMs(id, item, nowMs) > 0L) return BuyStatus.COOLDOWN;
        return BuyStatus.OK;
    }

    /** Backwards-compatible helper ignoring shop cooldown and bed status. */
    public boolean canBuyTactical(UUID id, TacticalItem item, int currentInInv) {
        return checkBuy(id, item, currentInInv, Long.MAX_VALUE, false) == BuyStatus.OK;
    }

    public boolean recordTacticalPurchase(UUID id, TacticalItem item, int currentInInv) {
        return recordTacticalPurchase(id, item, currentInInv, 0L, false) == BuyStatus.OK;
    }

    public BuyStatus recordTacticalPurchase(UUID id, TacticalItem item, int currentInInv, long nowMs, boolean ownBedAlive) {
        BuyStatus st = checkBuy(id, item, currentInInv, nowMs, ownBedAlive);
        if (st != BuyStatus.OK) return st;
        matchPurchases.computeIfAbsent(id, k -> new EnumMap<>(TacticalItem.class))
                .put(item, purchasedCount(id, item) + 1);
        long cd = shopCooldownMs(item);
        if (cd > 0L && nowMs > 0L) {
            shopCooldowns.computeIfAbsent(id, k -> new EnumMap<>(TacticalItem.class))
                    .put(item, nowMs + cd);
        }
        return BuyStatus.OK;
    }

    public int purchasedCount(UUID id, TacticalItem item) {
        if (id == null || item == null) return 0;
        Map<TacticalItem, Integer> m = matchPurchases.get(id);
        return m == null ? 0 : m.getOrDefault(item, 0);
    }

    public int remainingPurchases(UUID id, TacticalItem item) {
        if (item == null) return 0;
        return Math.max(0, maxPerMatch(item) - purchasedCount(id, item));
    }

    /**
     * Pure storage guard: allows buying in plugin menus and moving inside player's own inventory;
     * blocks only moving a tactical tool into an external chest / ender chest / container.
     */
    public static boolean shouldBlockTacticalStorage(
            boolean isPluginMenu,
            boolean isExternalContainer,
            boolean clickedTopInventory,
            boolean isShiftClick,
            boolean hasTacticalCurrent,
            boolean hasTacticalCursor) {
        if (isPluginMenu || !isExternalContainer) return false;
        if (clickedTopInventory && (hasTacticalCursor || hasTacticalCurrent)) return true;
        if (isShiftClick && hasTacticalCurrent) return true;
        return false;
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
        matchPurchases.remove(id);
        shopCooldowns.remove(id);
    }

    public void clearAll() {
        recallCooldowns.clear();
        wallCooldowns.clear();
        pulseCooldowns.clear();
        matchPurchases.clear();
        shopCooldowns.clear();
    }
}
