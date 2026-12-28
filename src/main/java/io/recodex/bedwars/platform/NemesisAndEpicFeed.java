package io.recodex.bedwars.platform;

import java.util.*;

/**
 * Pure-Java Nemesis / Revenge (Rivalidad) tracker and Epic Moments Feed
 * for CLASSIC, BLITZ and FRACTURE.
 * Zero Bukkit dependencies for deterministic unit testing and dual 1.8.8 / 1.21.4 safety.
 */
public final class NemesisAndEpicFeed {
    public static final int RIVALRY_THRESHOLD = 2;
    public static final long REVENGE_REWARD_COINS = 15L;
    public static final long EPIC_FEED_COOLDOWN_MS = 5_000L;
    public static final long RAPID_KILL_WINDOW_MS = 8_000L;
    public static final double CLUTCH_BED_HP_THRESHOLD = 4.0;
    public static final long MIRACLE_REVIVE_REMAINING_MS = 4_000L;

    public static final class KillOrBedOutcome {
        public final boolean rivalryCreated;
        public final boolean revengeCompleted;
        public final String victimNotice;
        public final String roomBroadcast;
        public final long coinBonus;

        KillOrBedOutcome(boolean rivalryCreated, boolean revengeCompleted, String victimNotice, String roomBroadcast, long coinBonus) {
            this.rivalryCreated = rivalryCreated;
            this.revengeCompleted = revengeCompleted;
            this.victimNotice = victimNotice;
            this.roomBroadcast = roomBroadcast;
            this.coinBonus = coinBonus;
        }
    }

    // Per-arena state: arenaId -> (victimId -> lastAttackerId), streak count, active nemesis
    private final Map<String, Map<UUID, UUID>> lastAttackerByVictim = new HashMap<>();
    private final Map<String, Map<UUID, Integer>> streakByVictim = new HashMap<>();
    private final Map<String, Map<UUID, UUID>> nemesisByVictim = new HashMap<>();
    // Per-arena anti-spam cooldown for Epic Feed (max 1 line / 5s / arena)
    private final Map<String, Long> lastEpicFeedMs = new HashMap<>();
    // Per-arena recent kill timestamps per player for Double/Triple rapid kills
    private final Map<String, Map<UUID, Deque<Long>>> recentKills = new HashMap<>();
    // Per-arena bankruptcy comeback flag (player survived bankruptcy and can trigger REMONTADA once)
    private final Map<String, Set<UUID>> bankruptcySurvivors = new HashMap<>();

    /**
     * Records an elimination or bed break by attacker against victim.
     * - If victim's active nemesis IS attacker -> REVENGE completed (+15 Monedas, cleared).
     * - Else increments victim's consecutive hit streak from attacker; at 2 -> attacker becomes victim's nemesis.
     */
    public KillOrBedOutcome recordHostileAction(
            String arenaId, UUID attackerId, String attackerName,
            UUID victimId, String victimName) {
        if (arenaId == null || attackerId == null || victimId == null || attackerId.equals(victimId)) {
            return new KillOrBedOutcome(false, false, null, null, 0L);
        }
        Map<UUID, UUID> nemMap = nemesisByVictim.computeIfAbsent(arenaId, k -> new HashMap<>());
        Map<UUID, UUID> lastMap = lastAttackerByVictim.computeIfAbsent(arenaId, k -> new HashMap<>());
        Map<UUID, Integer> strMap = streakByVictim.computeIfAbsent(arenaId, k -> new HashMap<>());

        // 1. Check if attacker is taking REVENGE on their own active nemesis!
        UUID attNemesis = nemMap.get(attackerId);
        if (victimId.equals(attNemesis)) {
            nemMap.remove(attackerId);
            lastMap.remove(attackerId);
            strMap.remove(attackerId);
            String msg = "\u00a76\u2605 \u00a1VENGANZA! \u00a7f" + attackerName + " elimin\u00f3 a su rival \u00a7c" + victimName + "\u00a7f.";
            return new KillOrBedOutcome(false, true, null, msg, REVENGE_REWARD_COINS);
        }

        // 2. Otherwise track consecutive streak against victim
        UUID prevAtt = lastMap.get(victimId);
        int streak = attackerId.equals(prevAtt) ? (strMap.getOrDefault(victimId, 0) + 1) : 1;
        lastMap.put(victimId, attackerId);
        strMap.put(victimId, streak);

        if (streak >= RIVALRY_THRESHOLD && !attackerId.equals(nemMap.get(victimId))) {
            nemMap.put(victimId, attackerId);
            String vNotice = "\u00a7c\u2694 RIVALIDAD: \u00a7f" + attackerName + " es ahora tu rival. \u00a1V\u00e9ngate!";
            return new KillOrBedOutcome(true, false, vNotice, null, 0L);
        }
        return new KillOrBedOutcome(false, false, null, null, 0L);
    }

    public UUID nemesisOf(String arenaId, UUID victimId) {
        Map<UUID, UUID> m = nemesisByVictim.get(arenaId);
        return (m == null || victimId == null) ? null : m.get(victimId);
    }

    public boolean tryClaimEpicCooldown(String arenaId, long nowMs) {
        if (arenaId == null) return false;
        long prev = lastEpicFeedMs.getOrDefault(arenaId, 0L);
        if (nowMs - prev < EPIC_FEED_COOLDOWN_MS) return false;
        lastEpicFeedMs.put(arenaId, nowMs);
        return true;
    }

    /** Tracks rapid kills within 8s window. Returns epic message on 2nd (doble) or 3rd+ (triple) kill if cooldown allows. */
    public String recordRapidKill(String arenaId, UUID killerId, String killerName, long nowMs) {
        if (arenaId == null || killerId == null) return null;
        Deque<Long> dq = recentKills
                .computeIfAbsent(arenaId, k -> new HashMap<>())
                .computeIfAbsent(killerId, k -> new ArrayDeque<>());
        while (!dq.isEmpty() && (nowMs - dq.peekFirst()) > RAPID_KILL_WINDOW_MS) {
            dq.pollFirst();
        }
        dq.addLast(nowMs);
        int count = dq.size();
        if (count < 2) return null;
        if (!tryClaimEpicCooldown(arenaId, nowMs)) return null;
        String label = count == 2 ? "una baja doble" : "una baja triple";
        return "\u00a76\ud83d\udd25 \u00a1RACHA! \u00a7f" + killerName + " consigui\u00f3 " + label + ".";
    }

    /** Clutch bed break at <= 4.0 HP (2 hearts or less). */
    public String checkClutchBedBreak(String arenaId, String playerName, String teamName, double hp, long nowMs) {
        if (hp > CLUTCH_BED_HP_THRESHOLD) return null;
        if (!tryClaimEpicCooldown(arenaId, nowMs)) return null;
        return "\u00a7e\u26a1 \u00a1AL L\u00cdMITE! \u00a7f" + playerName + " rompi\u00f3 la cama " + teamName + " a punto de caer.";
    }

    /** Marks a player as having survived bankruptcy in BLITZ so their next kill/bed break triggers REMONTADA. */
    public void markBankruptcySurvivor(String arenaId, UUID playerId) {
        if (arenaId == null || playerId == null) return;
        bankruptcySurvivors.computeIfAbsent(arenaId, k -> new HashSet<>()).add(playerId);
    }

    public String consumeBankruptcyComeback(String arenaId, UUID playerId, String playerName, String targetTeamName, long nowMs) {
        Set<UUID> s = bankruptcySurvivors.get(arenaId);
        if (s == null || !s.remove(playerId)) return null;
        if (!tryClaimEpicCooldown(arenaId, nowMs)) return null;
        return "\u00a76$ \u00a1REMONTADA! \u00a7f" + playerName + " volvi\u00f3 de la quiebra y golpe\u00f3 a " + targetTeamName + ".";
    }

    /** FRACTURE miracle revive when <= 4s bleed-out remained. */
    public String checkMiracleRevive(String arenaId, String rescuerName, String allyName, long remainingMs, long nowMs) {
        if (remainingMs > MIRACLE_REVIVE_REMAINING_MS || remainingMs < 0L) return null;
        if (!tryClaimEpicCooldown(arenaId, nowMs)) return null;
        return "\u00a7d\u2726 \u00a1MILAGRO! \u00a7f" + rescuerName + " reanim\u00f3 a " + allyName + " en el \u00faltimo segundo.";
    }

    public void clearArena(String arenaId) {
        lastAttackerByVictim.remove(arenaId);
        streakByVictim.remove(arenaId);
        nemesisByVictim.remove(arenaId);
        lastEpicFeedMs.remove(arenaId);
        recentKills.remove(arenaId);
        bankruptcySurvivors.remove(arenaId);
    }

    public void clearAll() {
        lastAttackerByVictim.clear();
        streakByVictim.clear();
        nemesisByVictim.clear();
        lastEpicFeedMs.clear();
        recentKills.clear();
        bankruptcySurvivors.clear();
    }
}
