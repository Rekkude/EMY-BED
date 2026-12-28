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
    public static final int GRACE_SECONDS = 35;
    public static final long BANKRUPTCY_GRACE_MS = 5_000L;
    public static final long ANTI_CAMPER_MS = 25_000L;
    public static final int LOW_GOLD_WARNING = 10;
    public static final int BED_MAX_CHARGES = 3;
    public static final long BED_HIT_COOLDOWN_MS = 2_500L;
    public static final int BED_HIT_REWARD_GOLD = 20;
    public static final int FIRST_BONUS_GOLD = 20;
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
    public static final int DEBT_FALL_LIMIT = 3;
    public static final int DEBT_RESET_GOLD = 15;
    private final Map<UUID, Integer> debtFalls = new HashMap<>();
    private final Set<Integer> clockAuraTeams = new HashSet<>();

    private final Map<UUID, Long> freezeUntilMs = new HashMap<>();
    private final Map<UUID, Long> doubleDrainUntilMs = new HashMap<>();
    private final Map<UUID, Long> bankruptcySinceMs = new HashMap<>();
    private final Map<UUID, Long> islandSinceMs = new HashMap<>();
    private final Map<UUID, Long> lastDrainAtMs = new HashMap<>();
    private boolean firstBloodClaimed = false;
    private boolean firstNexusHitClaimed = false;
    private final Set<UUID> insuranceActive = new HashSet<>();
    private final Map<UUID, Integer> loanUses = new HashMap<>();
    private final Map<UUID, Map<String, Integer>> inflationCount = new HashMap<>();

    public static Phase phaseAt(int matchSeconds) {
        if (matchSeconds >= Phase.MUERTE_SUBITA.startSec) return Phase.MUERTE_SUBITA;
        if (matchSeconds >= Phase.CAZA.startSec) return Phase.CAZA;
        if (matchSeconds >= Phase.BOVEDA_ABIERTA.startSec) return Phase.BOVEDA_ABIERTA;
        return Phase.CALMA;
    }

    /** Balanced v1.0 drain cadence: 0 in 0..35s, -1/4s normal, -1/2.5s CAZA, -2/2.5s MUERTE_SUBITA. */
    public static long drainIntervalMs(int matchSeconds) {
        Phase p = phaseAt(matchSeconds);
        return (p == Phase.CAZA || p == Phase.MUERTE_SUBITA) ? 2_500L : 4_000L;
    }

    public int pollDrain(UUID id, int matchSeconds, long nowMs, boolean doubleDrain, boolean antiCamper) {
        if (id == null || matchSeconds < GRACE_SECONDS) return 0;
        long interval = drainIntervalMs(matchSeconds);
        Long prev = lastDrainAtMs.get(id);
        if (prev != null && (nowMs - prev) < interval) return 0;
        lastDrainAtMs.put(id, nowMs);
        Phase p = phaseAt(matchSeconds);
        int base = (p == Phase.MUERTE_SUBITA) ? 2 : 1;
        if (doubleDrain) base *= 2;
        if (antiCamper) base = Math.max(base + 1, (int) Math.ceil(base * 1.5));
        return base;
    }

    public boolean updateIslandTimer(UUID id, boolean onOwnIsland, int matchSeconds, long nowMs) {
        if (id == null || !onOwnIsland || matchSeconds < GRACE_SECONDS) {
            if (id != null) islandSinceMs.remove(id);
            return false;
        }
        long start = islandSinceMs.computeIfAbsent(id, k -> nowMs);
        return (nowMs - start) > ANTI_CAMPER_MS;
    }

    public boolean claimFirstBlood() {
        if (firstBloodClaimed) return false;
        firstBloodClaimed = true;
        return true;
    }

    public boolean claimFirstNexusHit() {
        if (firstNexusHitClaimed) return false;
        firstNexusHitClaimed = true;
        return true;
    }

    public static int drainForSecond(int matchSeconds, boolean doubleDrain) {
        if (matchSeconds < GRACE_SECONDS) return 0;
        int sinceGrace = matchSeconds - GRACE_SECONDS;
        Phase p = phaseAt(matchSeconds);
        int interval = (p == Phase.CAZA || p == Phase.MUERTE_SUBITA) ? 3 : 4;
        if (sinceGrace % interval != 0) return 0;
        int base = (p == Phase.MUERTE_SUBITA) ? 2 : 1;
        return doubleDrain ? base * 2 : base;
    }

    /** Legacy helper retained for API compatibility: returns drain amount when a drain tick fires. */
    public static int drainPer2Seconds(int matchSeconds, boolean doubleDrain) {
        if (matchSeconds < GRACE_SECONDS) return 0;
        Phase p = phaseAt(matchSeconds);
        int base = (p == Phase.MUERTE_SUBITA) ? 2 : 1;
        return doubleDrain ? base * 2 : base;
    }

    /** Gold lost on death without a killer: 30% of current gold (min 5 if >=5, all if <5). */
    public static int fallLossAmount(int currentGold) {
        if (currentGold <= 0) return 0;
        if (currentGold < 5) return currentGold;
        return Math.min(currentGold, Math.max(5, (int) Math.round(currentGold * 0.30)));
    }

    public boolean isAntiCamper(UUID id, long nowMs) {
        if (id == null) return false;
        Long start = islandSinceMs.get(id);
        return start != null && (nowMs - start) > ANTI_CAMPER_MS;
    }

    public static String drainLabel(int matchSeconds, int currentGold, boolean frozen, boolean doubleDrain, boolean antiCamper) {
        if (currentGold <= 0) return "\u00a7c(QUIEBRA)";
        if (matchSeconds < GRACE_SECONDS) return "\u00a77(Neutral " + (GRACE_SECONDS - Math.max(0, matchSeconds)) + "s)";
        if (frozen) return "\u00a7b(Fijo)";
        Phase p = phaseAt(matchSeconds);
        if (doubleDrain || antiCamper || p == Phase.MUERTE_SUBITA) return "\u00a7c(\u2193\u2193)";
        return "\u00a77(\u2193)";
    }

    public static String drainLabel(int matchSeconds, boolean frozen, boolean doubleDrain) {
        return drainLabel(matchSeconds, 100, frozen, doubleDrain, false);
    }

    public static final int BANKRUPTCY_RESCUE_GOLD = 30;
    public static final String BANKRUPTCY_RESCUE_CHAT = "\u00a7c\u2716 \u00a7f\u00a1Quiebra! Perdiste \u00a7c1 vida de cama \u00a7fy recibiste \u00a76+30 Oro \u00a7fde rescate.";
    public static final String BANKRUPTCY_FINAL_CHAT = "\u00a7c\u2620 \u00a7f\u00a1Quiebra sin cama! \u00a7cEliminaci\u00f3n Final.";

    public enum BankruptcyOutcome { RESCUE_LIFE_LOST, FINAL_ELIMINATION }

    /**
     * Exact BLITZ bankruptcy rule ("Tu oro es vida"):
     * - Bed alive (lives > 0): lose 1 bed life + receive +30 Oro rescue loan.
     * - Bed gone (lives <= 0): immediate Final Elimination.
     */
    public static BankruptcyOutcome resolveBankruptcy(int bedLives) {
        return bedLives > 0 ? BankruptcyOutcome.RESCUE_LIFE_LOST : BankruptcyOutcome.FINAL_ELIMINATION;
    }

    public static String formatNexusCharges(int charges) {
        int c = Math.max(0, Math.min(BED_MAX_CHARGES, charges));
        if (c == 0) return "\u00a7c\u2717";
        StringBuilder sb = new StringBuilder();
        for (int i = 0; i < BED_MAX_CHARGES; i++) sb.append(i < c ? "\u00a7b\u25c6" : "\u00a78\u25c7");
        return sb.toString();
    }

    public long remainingCooldownMs(int team, long nowMs) {
        Long prev = bedLastHitMs.get(team);
        if (prev == null) return 0L;
        long elapsed = nowMs - prev;
        return elapsed >= BED_HIT_COOLDOWN_MS ? 0L : (BED_HIT_COOLDOWN_MS - elapsed);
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
        return hitBed(team, nowMs, 1);
    }

    /** Bed hit with configurable charge damage (e.g. 2 charges in CAZA when undefended). */
    public int hitBed(int team, long nowMs, int damage) {
        int cur = bedCharges.getOrDefault(team, BED_MAX_CHARGES);
        if (cur <= 0) return -1;
        Long prev = bedLastHitMs.get(team);
        if (prev != null && (nowMs - prev) < BED_HIT_COOLDOWN_MS) return -1;
        bedLastHitMs.put(team, nowMs);
        int next = Math.max(0, cur - Math.max(1, damage));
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

    public boolean hasClockAura(int team) {
        return clockAuraTeams.contains(team);
    }

    public boolean grantClockAura(int team) {
        return clockAuraTeams.add(team);
    }

    /** Vault freeze duration in ms (+3000ms when team owns Aura de Reloj). */
    public long vaultFreezeMs(int team) {
        return hasClockAura(team) ? 6_000L : 3_000L;
    }

    public static final int[] UPGRADE_PROT_COSTS = {70, 120};
    public static final int[] UPGRADE_HASTE_COSTS = {45, 90};
    public static final int UPGRADE_SHARP_COST = 50;
    public static final int UPGRADE_REPAIR_COST = 90;
    public static final int UPGRADE_ALARM_COST = 35;
    public static final int UPGRADE_CLOCK_AURA_COST = 60;

    public static final class ShopEntry {
        public final String key;
        public final int tab;
        public final int baseCost;
        public ShopEntry(String key, int tab, int baseCost) {
            this.key = key;
            this.tab = tab;
            this.baseCost = baseCost;
        }
    }

    public static java.util.List<ShopEntry> shopCatalog() {
        return java.util.Arrays.asList(
                new ShopEntry("wool", 0, 4), new ShopEntry("wood", 0, 8), new ShopEntry("ladder", 0, 10),
                new ShopEntry("end_stone", 0, 25), new ShopEntry("obsidian", 0, 140),
                new ShopEntry("shears", 0, 15), new ShopEntry("pickaxe", 0, 20), new ShopEntry("axe", 0, 20),
                new ShopEntry("tnt", 0, 25), new ShopEntry("fireball", 0, 20),
                new ShopEntry("sword_stone", 1, 30), new ShopEntry("sword_iron", 1, 75), new ShopEntry("sword_diamond", 1, 150),
                new ShopEntry("armor_chain", 1, 35), new ShopEntry("armor_iron", 1, 80), new ShopEntry("armor_diamond", 1, 160),
                new ShopEntry("gapple", 1, 20), new ShopEntry("bow", 1, 45),
                new ShopEntry("pill", 2, 18), new ShopEntry("insurance", 2, 30), new ShopEntry("loan", 2, 0),
                new ShopEntry("dice", 2, 25), new ShopEntry("express", 2, 20),
                new ShopEntry("tool_compass", 2, 35), new ShopEntry("tool_recall", 2, 25),
                new ShopEntry("tool_crystal", 2, 20), new ShopEntry("tool_decoy", 2, 20), new ShopEntry("tool_anchor", 2, 25),
                new ShopEntry("repair_bed", 3, 90), new ShopEntry("alarm", 3, 35),
                new ShopEntry("upg_sharp", 3, 50), new ShopEntry("upg_prot", 3, 70), new ShopEntry("upg_haste", 3, 120)
        );
    }

    public static java.util.List<ShopEntry> upgradeCatalog() {
        return java.util.Arrays.asList(
                new ShopEntry("sharp", 0, UPGRADE_SHARP_COST),
                new ShopEntry("prot", 0, UPGRADE_PROT_COSTS[0]),
                new ShopEntry("haste", 0, UPGRADE_HASTE_COSTS[0]),
                new ShopEntry("repair_nexus", 0, UPGRADE_REPAIR_COST),
                new ShopEntry("alarm", 0, UPGRADE_ALARM_COST),
                new ShopEntry("clock_aura", 0, UPGRADE_CLOCK_AURA_COST)
        );
    }

    public static boolean supportsTntAndFireball(io.recodex.bedwars.core.Match.Mode mode) {
        return mode == io.recodex.bedwars.core.Match.Mode.CLASSIC || mode == io.recodex.bedwars.core.Match.Mode.BLITZ;
    }

    /**
     * Records a fall/death without a killer while in red/bankruptcy (<10 Oro).
     * Returns 0 if gold >= 10, 1..2 while accumulating, or 3 when triggering -1 bed charge (and resets to 0).
     */
    public int recordDebtFall(UUID id, int goldBefore) {
        if (id == null || goldBefore >= LOW_GOLD_WARNING) return 0;
        int next = debtFalls.getOrDefault(id, 0) + 1;
        if (next >= DEBT_FALL_LIMIT) {
            debtFalls.remove(id);
            return DEBT_FALL_LIMIT;
        }
        debtFalls.put(id, next);
        return next;
    }

    public int getDebtFalls(UUID id) {
        return id == null ? 0 : debtFalls.getOrDefault(id, 0);
    }

    public void resetDebtFalls(UUID id) {
        if (id != null) debtFalls.remove(id);
    }

    public void maybeResetDebtOnGold(UUID id, int currentGold) {
        if (id != null && currentGold >= DEBT_RESET_GOLD) debtFalls.remove(id);
    }

    public static boolean allowPickupInMode(io.recodex.bedwars.core.Match.Mode mode, boolean hasEconomy, boolean isVisualItem) {
        if (isVisualItem) return false;
        return hasEconomy || mode == io.recodex.bedwars.core.Match.Mode.BLITZ;
    }

    /** Deducts 1 charge from own team's bed due to debt falls (bypasses hit cooldown). Returns remaining charges or -1 if already 0. */
    public int applyDebtBedPenalty(int team) {
        int cur = bedCharges.getOrDefault(team, BED_MAX_CHARGES);
        if (cur <= 0) return -1;
        int next = cur - 1;
        bedCharges.put(team, next);
        return next;
    }

    public void clearAll() {
        bedCharges.clear();
        bedLastHitMs.clear();
        bedRepairedTeams.clear();
        debtFalls.clear();
        clockAuraTeams.clear();
        freezeUntilMs.clear();
        doubleDrainUntilMs.clear();
        bankruptcySinceMs.clear();
        islandSinceMs.clear();
        lastDrainAtMs.clear();
        firstBloodClaimed = false;
        firstNexusHitClaimed = false;
        insuranceActive.clear();
        loanUses.clear();
        inflationCount.clear();
    }
}
