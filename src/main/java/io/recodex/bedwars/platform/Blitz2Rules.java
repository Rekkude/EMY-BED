package io.recodex.bedwars.platform;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Pure-Java rules for BLITZ 2.0 "El Precio del Oro":
 * 3-charge beds, survival gold drain, bankruptcy grace, bounty [★],
 * independent shop pricing with per-player casino inflation, and Night Gold -35%.
 */
public final class Blitz2Rules {
    public enum Phase {
        CALMA(0, 45),
        BOVEDA_ABIERTA(45, 90),
        CAZA(90, 135),
        MUERTE_SUBITA(360, Integer.MAX_VALUE);

        public final int startSec;
        public final int endSec;

        Phase(int startSec, int endSec) {
            this.startSec = startSec;
            this.endSec = endSec;
        }
    }

    public static final int START_GOLD = 30;
    public static final int RESPAWN_LOAN_GOLD = 20;
    public static final int GRACE_SECONDS = 30;
    public static final long BANKRUPTCY_GRACE_MS = 5_000L;
    public static final int LOW_GOLD_WARNING = 15;
    public static final int BED_MAX_CHARGES = 3;
    public static final long BED_HIT_COOLDOWN_MS = 2_000L;
    public static final int BED_HIT_REWARD_GOLD = 20;
    public static final long BED_HIT_FREEZE_MS = 10_000L;
    public static final int BED_DESTROY_REWARD_GOLD = 40;
    public static final int BOUNTY_GOLD_THRESHOLD = 100;
    public static final int BOUNTY_STREAK_THRESHOLD = 3;
    public static final int BOUNTY_BONUS_GOLD = 20;
    public static final int MAX_LOAN_USES = 3;
    public static final int LOAN_GOLD = 40;
    public static final long LOAN_DOUBLE_DRAIN_MS = 30_000L;
    public static final int PILL_FREEZE_SECONDS = 15;
    public static final int INSURANCE_SAVE_GOLD = 25;
    public static final double NIGHT_GOLD_DISCOUNT = 0.35;

    private final Map<Integer, Integer> bedCharges = new HashMap<>();
    private final Map<Integer, Long> bedLastHitMs = new HashMap<>();
    private final Set<Integer> bedRepairedTeams = new HashSet<>();

    private final Map<UUID, Long> freezeUntilMs = new HashMap<>();
    private final Map<UUID, Long> doubleDrainUntilMs = new HashMap<>();
    private final Map<UUID, Long> bankruptcySinceMs = new HashMap<>();
    private final Set<UUID> insuranceActive = new HashSet<>();
    private final Map<UUID, Integer> loanUses = new HashMap<>();
    private final Map<UUID, Map<String, Integer>> inflationCount = new HashMap<>();

    public static Phase phaseAt(int matchSeconds) {
        if (matchSeconds >= Phase.MUERTE_SUBITA.startSec) return Phase.MUERTE_SUBITA;
        if (matchSeconds >= Phase.CAZA.startSec) return Phase.CAZA;
        if (matchSeconds >= Phase.BOVEDA_ABIERTA.startSec) return Phase.BOVEDA_ABIERTA;
        return Phase.CALMA;
    }

    public static int drainPer2Seconds(int matchSeconds, boolean doubleDrain) {
        if (matchSeconds < GRACE_SECONDS) return 0;
        Phase p = phaseAt(matchSeconds);
        int base = (p == Phase.CAZA || p == Phase.MUERTE_SUBITA) ? 2 : 1;
        return doubleDrain ? base * 2 : base;
    }

    public static boolean isSuicideBuy(int goldAfterPurchase) {
        return goldAfterPurchase < LOW_GOLD_WARNING;
    }

    public static boolean hasBounty(int currentGold, int killStreak) {
        return currentGold >= BOUNTY_GOLD_THRESHOLD || killStreak >= BOUNTY_STREAK_THRESHOLD;
    }

    public static String formatBedHearts(int charges) {
        int c = Math.max(0, Math.min(BED_MAX_CHARGES, charges));
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < BED_MAX_CHARGES; i++) sb.append(i < c ? '\u2665' : '\u2661');
        return sb.toString();
    }

    /** Bed hit result: -1 = cooldown/already 0, 0 = destroyed, 1..2 = remaining charges. */
    public int hitBed(int team, long nowMs) {
        int cur = bedCharges.getOrDefault(team, BED_MAX_CHARGES);
        if (cur <= 0) return -1;
        Long prev = bedLastHitMs.get(team);
        if (prev != null && (nowMs - prev) < BED_HIT_COOLDOWN_MS) return -1;
        bedLastHitMs.put(team, nowMs);
        int next = cur - 1;
        bedCharges.put(team, next);
        return next;
    }

    public int getBedCharges(int team) {
        return bedCharges.getOrDefault(team, BED_MAX_CHARGES);
    }

    public boolean repairBed(int team) {
        if (bedRepairedTeams.contains(team)) return false;
        int cur = getBedCharges(team);
        if (cur <= 0 || cur >= BED_MAX_CHARGES) return false;
        bedRepairedTeams.add(team);
        bedCharges.put(team, cur + 1);
        return true;
    }

    public void freezeDrain(UUID id, long nowMs, long durationMs) {
        if (id != null) freezeUntilMs.put(id, nowMs + Math.max(0L, durationMs));
    }

    public boolean isDrainFrozen(UUID id, long nowMs) {
        Long u = freezeUntilMs.get(id);
        return u != null && nowMs < u;
    }

    public boolean isDoubleDrain(UUID id, long nowMs) {
        Long u = doubleDrainUntilMs.get(id);
        return u != null && nowMs < u;
    }

    public void grantInsurance(UUID id) {
        if (id != null) insuranceActive.add(id);
    }

    public boolean consumeInsurance(UUID id) {
        return id != null && insuranceActive.remove(id);
    }

    public boolean tryTakeLoan(UUID id, long nowMs) {
        if (id == null) return false;
        int used = loanUses.getOrDefault(id, 0);
        if (used >= MAX_LOAN_USES) return false;
        loanUses.put(id, used + 1);
        doubleDrainUntilMs.put(id, nowMs + LOAN_DOUBLE_DRAIN_MS);
        return true;
    }

    public int checkBankruptcy(UUID id, int currentGold, long nowMs) {
        if (currentGold > 0) {
            bankruptcySinceMs.remove(id);
            return 0; // healthy
        }
        if (consumeInsurance(id)) {
            bankruptcySinceMs.remove(id);
            return INSURANCE_SAVE_GOLD; // saved with 25 Oro
        }
        Long start = bankruptcySinceMs.computeIfAbsent(id, k -> nowMs);
        if ((nowMs - start) >= BANKRUPTCY_GRACE_MS) {
            bankruptcySinceMs.remove(id);
            return -1; // execute bankruptcy death
        }
        return 0; // still in 5s grace
    }

    public int inflatedPrice(UUID id, String key, int basePrice) {
        if (id == null || key == null) return basePrice;
        Map<String, Integer> m = inflationCount.get(id);
        int count = m == null ? 0 : m.getOrDefault(key.toLowerCase(Locale.ROOT), 0);
        return basePrice + count * 10;
    }

    public void recordInflatedBuy(UUID id, String key) {
        if (id == null || key == null) return;
        inflationCount.computeIfAbsent(id, k -> new HashMap<>())
                .merge(key.toLowerCase(Locale.ROOT), 1, Integer::sum);
    }

    public static int nightGold2Price(int basePrice, String itemKey) {
        if (basePrice <= 0) return basePrice;
        if (itemKey == null) return Math.max(1, (int) Math.round(basePrice * (1.0 - NIGHT_GOLD_DISCOUNT)));
        String k = itemKey.toLowerCase(Locale.ROOT);
        if (k.contains("obsidian") || k.contains("pill") || k.contains("insurance") || k.contains("loan")
                || k.contains("dice") || k.contains("express") || k.contains("repair") || k.contains("upgrade")) {
            return basePrice;
        }
        return Math.max(1, (int) Math.round(basePrice * (1.0 - NIGHT_GOLD_DISCOUNT)));
    }

    public void clearAll() {
        bedCharges.clear();
        bedLastHitMs.clear();
        bedRepairedTeams.clear();
        freezeUntilMs.clear();
        doubleDrainUntilMs.clear();
        bankruptcySinceMs.clear();
        insuranceActive.clear();
        loanUses.clear();
        inflationCount.clear();
    }
}
