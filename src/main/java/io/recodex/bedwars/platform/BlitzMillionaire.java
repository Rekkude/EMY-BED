package io.recodex.bedwars.platform;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Pure-Java engine for BLITZ 2.0 "El Millonario".
 * Stores ONLY UUIDs (never Player references) so it is leak-free and 100% unit-testable.
 * Dual 1.8.8 / 1.21.4 safe: no Bukkit dependencies.
 */
public final class BlitzMillionaire {
    public enum GoldSource {
        GENERATOR,
        ENEMY_KILL,
        BANK_DEPOSIT,
        BANK_WITHDRAW,
        REFUND,
        TRANSFER,
        PLAYER_DROP,
        DIVIDEND,
        SIEGE_BONUS,
        POOL_PAYOUT
    }

    public static final int START_DELAY_SEC = 40;
    public static final int RESELECTION_COOLDOWN_SEC = 25;
    public static final int CYCLE_SECONDS = 90;
    public static final int GRACE_SECONDS = 10;
    public static final long ATTRIBUTION_WINDOW_MS = 8_000L;
    public static final long MULTI_ATTACKER_WINDOW_MS = 3_000L;
    public static final int SHORT_LIFE_CAP_SEC = 15;
    public static final int BASE_BOUNTY_GOLD = 30;
    public static final int SHORT_LIFE_MAX_LOSS = 15;
    public static final int SIEGE_BONUS_PER_CHARGE = 15;
    public static final int MAX_BED_CHARGES = 3;
    public static final int MAX_DIVIDEND_GOLD = 25;
    public static final double DIVIDEND_RATE = 0.20;
    public static final double FRAGILITY_DAMAGE_MULT = 1.10;
    public static final double INSURANCE_HP_THRESHOLD = 0.40;
    public static final int MAX_POT_MULT = 3; // pot capped at 3 * BASE_BOUNTY_GOLD (90)
    public static final int MIN_POOL_FEED_GOLD = 10;
    public static final String TAG_BADGE = "\u00a76$";

    public static final class Resolution {
        public final boolean resolved;
        public final int killerGold;
        public final int assistGold;
        public final UUID assistId;
        public final int victimLoss;
        public final int poolAdded;
        public final boolean grandHeist;

        Resolution(boolean resolved, int killerGold, int assistGold, UUID assistId,
                   int victimLoss, int poolAdded, boolean grandHeist) {
            this.resolved = resolved;
            this.killerGold = killerGold;
            this.assistGold = assistGold;
            this.assistId = assistId;
            this.victimLoss = victimLoss;
            this.poolAdded = poolAdded;
            this.grandHeist = grandHeist;
        }

        public static Resolution noop() {
            return new Resolution(false, 0, 0, null, 0, 0, false);
        }
    }

    private static final class HitRecord {
        final UUID attacker;
        final long timeMs;

        HitRecord(UUID attacker, long timeMs) {
            this.attacker = attacker;
            this.timeMs = timeMs;
        }
    }

    private UUID currentId;
    private int currentTeam = -1;
    private UUID lastId;
    private int crownedAtSec = -1;
    private int nextEligibleSec = START_DELAY_SEC;
    private boolean insuranceUsedThisCycle = false;
    private boolean activeActivityThisCycle = false;
    private boolean deathResolvedThisCycle = false;
    private int potGold = 0;

    private final List<HitRecord> hits = new ArrayList<>();
    private final Set<Integer> bedChargesRewarded = new HashSet<>(); // encoded as team*10 + chargeIndex

    public UUID currentId() {
        return currentId;
    }

    public int currentTeam() {
        return currentTeam;
    }

    public UUID lastId() {
        return lastId;
    }

    public int potGold() {
        return potGold;
    }

    public int maxPotGold() {
        return BASE_BOUNTY_GOLD * MAX_POT_MULT;
    }

    public boolean isMillionaire(UUID id) {
        return id != null && id.equals(currentId);
    }

    public boolean isInGrace(int matchSeconds) {
        return currentId != null && (matchSeconds - crownedAtSec) < GRACE_SECONDS;
    }

    public boolean canAssignNow(int matchSeconds, int aliveCount, boolean testMode) {
        if (currentId != null) return false;
        if (matchSeconds < nextEligibleSec) return false;
        return testMode ? aliveCount >= 1 : aliveCount >= 2;
    }

    public UUID pickCandidate(Collection<UUID> aliveIds, int matchSeconds, boolean testMode, long seed) {
        if (!canAssignNow(matchSeconds, aliveIds == null ? 0 : aliveIds.size(), testMode)) return null;
        List<UUID> pool = new ArrayList<>();
        for (UUID id : aliveIds) {
            if (id != null) pool.add(id);
        }
        if (pool.isEmpty()) return null;
        if (pool.size() > 1 && lastId != null) {
            pool.remove(lastId);
        }
        int idx = Math.floorMod((int) seed, pool.size());
        return pool.get(idx);
    }

    public void crown(UUID id, int team, int matchSeconds) {
        if (id == null) return;
        this.currentId = id;
        this.currentTeam = team;
        this.crownedAtSec = matchSeconds;
        this.insuranceUsedThisCycle = false;
        this.activeActivityThisCycle = false;
        this.deathResolvedThisCycle = false;
        this.hits.clear();
    }

    public void release(int matchSeconds) {
        if (currentId != null) {
            lastId = currentId;
        }
        currentId = null;
        currentTeam = -1;
        crownedAtSec = -1;
        insuranceUsedThisCycle = false;
        activeActivityThisCycle = false;
        deathResolvedThisCycle = false;
        hits.clear();
        nextEligibleSec = matchSeconds + RESELECTION_COOLDOWN_SEC;
    }

    /** Strict x2 filter: ONLY real generator pickups and enemy kills are doubled. */
    public int applyMultiplier(UUID id, GoldSource source, int baseAmount) {
        if (baseAmount <= 0) return 0;
        if (!isMillionaire(id) || source == null) return baseAmount;
        if (source == GoldSource.GENERATOR || source == GoldSource.ENEMY_KILL) {
            return baseAmount * 2;
        }
        return baseAmount;
    }

    public void markActivity(UUID id) {
        if (isMillionaire(id)) activeActivityThisCycle = true;
    }

    public boolean hasActivityThisCycle() {
        return activeActivityThisCycle;
    }

    /** Team dividend (~20% bounded) only if alive with bed standing and active (non-AFK). */
    public int collectCycleDividend(int matchSeconds, boolean bedAlive, int earnedGoldReference) {
        if (currentId == null) return 0;
        if ((matchSeconds - crownedAtSec) < CYCLE_SECONDS) return 0;
        if (!bedAlive || !activeActivityThisCycle) return 0;
        int div = (int) Math.round(Math.max(0, earnedGoldReference) * DIVIDEND_RATE);
        activeActivityThisCycle = false;
        insuranceUsedThisCycle = false;
        crownedAtSec = matchSeconds; // roll into next cycle
        return Math.min(MAX_DIVIDEND_GOLD, Math.max(0, div));
    }

    /** Fragility (+10%) outside grace window, excluding void/self/radiation damage. */
    public double adjustIncomingDamage(UUID victim, double rawDamage, int matchSeconds,
                                       boolean voidOrSelfOrRadiation) {
        if (rawDamage <= 0.0 || !isMillionaire(victim)) return rawDamage;
        if (voidOrSelfOrRadiation || isInGrace(matchSeconds)) return rawDamage;
        return rawDamage * FRAGILITY_DAMAGE_MULT;
    }

    public void recordEnemyHit(UUID victim, UUID attacker, boolean sameTeam, long nowMs) {
        if (victim == null || attacker == null || sameTeam || victim.equals(attacker)) return;
        if (!isMillionaire(victim)) return;
        hits.add(new HitRecord(attacker, nowMs));
        pruneOldHits(nowMs);
    }

    private void pruneOldHits(long nowMs) {
        Iterator<HitRecord> it = hits.iterator();
        while (it.hasNext()) {
            HitRecord hr = it.next();
            if ((nowMs - hr.timeMs) > ATTRIBUTION_WINDOW_MS) {
                it.remove();
            }
        }
    }

    public int recentDistinctEnemyCount(long nowMs) {
        Set<UUID> uniq = new HashSet<>();
        for (HitRecord hr : hits) {
            if ((nowMs - hr.timeMs) <= MULTI_ATTACKER_WINDOW_MS) {
                uniq.add(hr.attacker);
            }
        }
        return uniq.size();
    }

    /**
     * Emergency Insurance: max 1 use per cycle, disabled in Sudden Death / no beds left.
     * Never triggered by self/void/radiation damage.
     */
    public boolean shouldTriggerInsurance(UUID victim, double hpRatioAfterHit,
                                          boolean selfVoidOrRadiation,
                                          boolean suddenDeathOrNoBeds,
                                          long nowMs) {
        if (!isMillionaire(victim) || insuranceUsedThisCycle) return false;
        if (selfVoidOrRadiation || suddenDeathOrNoBeds) return false;
        pruneOldHits(nowMs);
        boolean lowHp = hpRatioAfterHit <= INSURANCE_HP_THRESHOLD;
        boolean ganked = recentDistinctEnemyCount(nowMs) >= 2;
        if (lowHp || ganked) {
            insuranceUsedThisCycle = true;
            return true;
        }
        return false;
    }

    public boolean isInsuranceUsedThisCycle() {
        return insuranceUsedThisCycle;
    }

    /** Siege bonus: max 1 payment per real enemy bed charge destroyed (up to 3 per bed). */
    public int claimSiegeBonus(int targetTeam, int remainingChargesAfterHit,
                               boolean sameTeam, boolean validHit) {
        if (!validHit || sameTeam || targetTeam < 0) return 0;
        if (remainingChargesAfterHit < 0 || remainingChargesAfterHit >= MAX_BED_CHARGES) return 0;
        int key = targetTeam * 10 + remainingChargesAfterHit;
        if (!bedChargesRewarded.add(key)) return 0;
        return SIEGE_BONUS_PER_CHARGE;
    }

    /**
     * Resolves Millionaire death (idempotent via deathResolvedThisCycle flag),
     * handling 70/30 killer+assist split, short-life loss cap (< 15s),
     * carried-only x2 loss (never touching bank balance), and pot cap.
     */
    public Resolution resolveDeath(UUID victim, int carriedGold, int matchSeconds,
                                   UUID directKiller, boolean sameTeamKiller,
                                   boolean bedDestroyedOrFinal, long nowMs) {
        if (!isMillionaire(victim) || deathResolvedThisCycle) return Resolution.noop();
        deathResolvedThisCycle = true;

        int lifeSec = Math.max(0, matchSeconds - crownedAtSec);
        int safeCarried = Math.max(0, carriedGold);
        int baseLoss = Math.min(safeCarried, (int) Math.round(safeCarried * 0.40));
        int victimLoss = Math.min(safeCarried, baseLoss * 2);
        if (lifeSec < SHORT_LIFE_CAP_SEC) {
            victimLoss = Math.min(victimLoss, SHORT_LIFE_MAX_LOSS);
        }

        pruneOldHits(nowMs);
        UUID killer = (directKiller != null && !sameTeamKiller && !directKiller.equals(victim)) ? directKiller : null;
        if (killer == null && !hits.isEmpty()) {
            killer = hits.get(hits.size() - 1).attacker;
        }

        UUID assist = null;
        if (killer != null) {
            for (int i = hits.size() - 1; i >= 0; i--) {
                UUID cand = hits.get(i).attacker;
                if (!cand.equals(killer)) {
                    assist = cand;
                    break;
                }
            }
        }

        int killerGold = 0;
        int assistGold = 0;
        int poolAdded = 0;

        if (killer != null) {
            int totalBounty = BASE_BOUNTY_GOLD + Math.min(victimLoss, BASE_BOUNTY_GOLD);
            if (bedDestroyedOrFinal) {
                totalBounty = (int) Math.round(totalBounty * 1.5);
            }
            if (assist != null) {
                killerGold = (int) Math.round(totalBounty * 0.70);
                assistGold = totalBounty - killerGold;
            } else {
                killerGold = totalBounty;
            }
        } else {
            // Environmental death feeds La Banca pot (capped, skip tiny/short-life feed)
            if (lifeSec >= SHORT_LIFE_CAP_SEC && safeCarried >= MIN_POOL_FEED_GOLD) {
                int add = Math.min(victimLoss, BASE_BOUNTY_GOLD);
                int space = Math.max(0, maxPotGold() - potGold);
                poolAdded = Math.min(add, space);
                potGold += poolAdded;
            }
        }

        release(matchSeconds);
        return new Resolution(true, killerGold, assistGold, assist, victimLoss, poolAdded, bedDestroyedOrFinal && killer != null);
    }

    /** Grand Heist when Millionaire's bed is completely destroyed (even while respawning). */
    public int resolveBedDestroyedWhileRespawning(int teamDestroyed, int matchSeconds) {
        if (currentId == null || teamDestroyed != currentTeam || deathResolvedThisCycle) return 0;
        deathResolvedThisCycle = true;
        int reward = (int) Math.round(BASE_BOUNTY_GOLD * 1.5);
        release(matchSeconds);
        return reward;
    }

    /**
     * PlayerQuitEvent handler:
     * - Combat-log (<= 8s after enemy hit): applies x2 loss on carried gold + bounty/pot + releases crown.
     * - Peaceful quit: releases crown with zero penalty.
     */
    public Resolution handleQuit(UUID id, int carriedGold, int matchSeconds, long nowMs) {
        if (!isMillionaire(id)) return Resolution.noop();
        pruneOldHits(nowMs);
        if (!hits.isEmpty()) {
            return resolveDeath(id, carriedGold, matchSeconds, null, false, false, nowMs);
        }
        release(matchSeconds);
        return Resolution.noop();
    }

    public void resetArena() {
        currentId = null;
        currentTeam = -1;
        lastId = null;
        crownedAtSec = -1;
        nextEligibleSec = START_DELAY_SEC;
        insuranceUsedThisCycle = false;
        activeActivityThisCycle = false;
        deathResolvedThisCycle = false;
        potGold = 0;
        hits.clear();
        bedChargesRewarded.clear();
    }

    public static String shortSidebarName(String name) {
        if (name == null || name.isEmpty()) return "?";
        return name.length() <= 12 ? name : name.substring(0, 12);
    }

    public static String[] crownChatLines(String name, int bounty) {
        String safe = (name == null || name.isEmpty()) ? "?" : name;
        return new String[]{
            "\u00a78\u00a7m--------------------------------",
            "\u00a76\u00a7l\u2605 EL MILLONARIO \u00a77\u2022 \u00a7e" + safe + " \u00a76" + TAG_BADGE,
            "\u00a7fGana \u00a7a\u00d72 Oro \u00a77| \u00a7fPierde \u00a7c\u00d72 al morir \u00a77| \u00a76Caza: +" + Math.max(0, bounty) + " Oro"
        };
    }

    public static String crownTitle() {
        return "\u00a76\u00a7l\u2605 EL MILLONARIO \u2605";
    }

    public static String crownSubtitle(String name, int bounty) {
        return "\u00a7e" + ((name == null || name.isEmpty()) ? "?" : name) + " \u00a77\u2022 \u00a76+" + Math.max(0, bounty) + " Oro";
    }

    public static String bossBarText(String name, int bounty, int remainingSec, int potGold) {
        int s = Math.max(0, remainingSec);
        String mmss = String.format("%02d:%02d", s / 60, s % 60);
        String base = TAG_BADGE + " \u00a7e" + shortSidebarName(name) + " \u00a77\u2022 \u00a76Bono: +" + Math.max(0, bounty) + " Oro \u00a77\u2022 \u00a7f" + mmss;
        return potGold > 0 ? base + " \u00a78| \u00a76Pozo: " + potGold : base;
    }

    public int remainingCycleSeconds(int matchSeconds) {
        if (currentId == null) return 0;
        return Math.max(0, CYCLE_SECONDS - Math.max(0, matchSeconds - crownedAtSec));
    }
}
