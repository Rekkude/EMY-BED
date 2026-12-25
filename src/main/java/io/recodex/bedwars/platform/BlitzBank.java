package io.recodex.bedwars.platform;

import java.util.HashMap;
import java.util.Map;
import java.util.Random;
import java.util.UUID;

/**
 * Pure-Java engine for BLITZ 2.0 "La Banca" (Center casino NPC & Jackpot pool).
 * Zero Bukkit linkage — 1.8.8 & 1.21.4 safe, directly unit-testable.
 */
public final class BlitzBank {
    public static final int INITIAL_POOL = 50;
    public static final int MAX_POOL = 400;
    public static final int HIGH_POOL_THRESHOLD = 120;
    public static final int BANKRUPTCY_POOL_BONUS = 15;
    public static final long COOLDOWN_MS = 10_000L;
    public static final long JACKPOT_COOLDOWN_MS = 20_000L;

    public static final int COST_QUICK_ROLL = 15;
    public static final int COST_ALL_OR_NOTHING = 40;
    public static final int COST_JACKPOT_TICKET = 25;

    public enum BetType {
        QUICK_ROLL(COST_QUICK_ROLL),
        ALL_OR_NOTHING(COST_ALL_OR_NOTHING),
        JACKPOT_TICKET(COST_JACKPOT_TICKET);

        public final int cost;

        BetType(int cost) {
            this.cost = cost;
        }
    }

    public static final class Outcome {
        public final boolean allowed;
        public final String denyReason;
        public final int goldDelta;
        public final boolean jackpot;
        public final boolean grantPill;
        public final boolean grantBuff;
        public final int poolAfter;

        Outcome(boolean allowed, String denyReason, int goldDelta, boolean jackpot, boolean grantPill, boolean grantBuff, int poolAfter) {
            this.allowed = allowed;
            this.denyReason = denyReason;
            this.goldDelta = goldDelta;
            this.jackpot = jackpot;
            this.grantPill = grantPill;
            this.grantBuff = grantBuff;
            this.poolAfter = poolAfter;
        }
    }

    private int pool = INITIAL_POOL;
    private boolean highPoolAlerted = false;
    private final Map<UUID, Long> cooldowns = new HashMap<>();

    public int pool() {
        return pool;
    }

    public boolean consumeHighPoolAlert() {
        if (highPoolAlerted || pool < HIGH_POOL_THRESHOLD) return false;
        highPoolAlerted = true;
        return true;
    }

    public void addToPool(int amount) {
        if (amount <= 0) return;
        pool = Math.min(MAX_POOL, pool + amount);
    }

    public void resetPool() {
        pool = INITIAL_POOL;
    }

    public void clearAll() {
        pool = INITIAL_POOL;
        highPoolAlerted = false;
        cooldowns.clear();
    }

    public int remainingCooldownSec(UUID playerId, long nowMs) {
        if (playerId == null) return 0;
        Long ready = cooldowns.get(playerId);
        if (ready == null || nowMs >= ready) return 0;
        return (int) Math.max(1L, (ready - nowMs + 999L) / 1000L);
    }

    public boolean canBet(UUID playerId, int playerGold, BetType bet, long nowMs) {
        if (playerId == null || bet == null) return false;
        if (playerGold - bet.cost < 1) return false; // cannot leave player < 1 Oro
        Long ready = cooldowns.get(playerId);
        return ready == null || nowMs >= ready;
    }

    public Outcome placeBet(UUID playerId, int playerGold, BetType bet, long nowMs, Random rng) {
        if (playerId == null || bet == null) return new Outcome(false, "Apuesta inv\u00e1lida", 0, false, false, false, pool);
        if (playerGold - bet.cost < 1) return new Outcome(false, "Necesitas conservar al menos 1 Oro", 0, false, false, false, pool);
        Long ready = cooldowns.get(playerId);
        if (ready != null && nowMs < ready) return new Outcome(false, "Espera " + Math.max(1L, (ready - nowMs + 999L) / 1000L) + "s", 0, false, false, false, pool);

        cooldowns.put(playerId, nowMs + COOLDOWN_MS);
        addToPool(Math.max(1, (bet.cost * 20) / 100)); // 20% feeds the jackpot pool
        int roll = (rng == null ? new Random() : rng).nextInt(100);

        if (bet == BetType.QUICK_ROLL) {
            if (roll < 45) return new Outcome(true, null, -bet.cost, false, false, false, pool);
            if (roll < 85) return new Outcome(true, null, 30 - bet.cost, false, false, false, pool);
            return new Outcome(true, null, -bet.cost, false, true, false, pool);
        }
        if (bet == BetType.ALL_OR_NOTHING) {
            if (roll < 50) return new Outcome(true, null, -bet.cost, false, false, false, pool);
            if (roll < 85) return new Outcome(true, null, 90 - bet.cost, false, false, false, pool);
            return new Outcome(true, null, 60 - bet.cost, false, false, true, pool);
        }
        // JACKPOT_TICKET (~10% to win full pool; 20s cooldown on Jackpot win)
        if (roll < 10) {
            int won = pool;
            resetPool();
            cooldowns.put(playerId, nowMs + JACKPOT_COOLDOWN_MS);
            return new Outcome(true, null, won - bet.cost, true, false, false, pool);
        }
        return new Outcome(true, null, -bet.cost, false, false, false, pool);
    }
}
