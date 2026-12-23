package io.recodex.bedwars.platform.shop;

import java.util.*;

/**
 * Clean-room MIT pure-Java state machine for EMY-BED CLASSIC group prelobby:
 * - Deterministic anti-stacking team selection & final assignment
 * - 1-vote-per-category voting (PURO/PLUS, FAST/TACTICAL) with 3s lock & deterministic tie-break
 * - Synchronized countdown transitions (20s standard, 10s when full, cancel if < minPlayers)
 */
public final class PrelobbyState {
    public static final String TEAMS_TITLE = "\u00a78EMY \u00a77\u25b8 \u00a7a\u00a7lEQUIPOS";
    public static final String VOTES_TITLE = "\u00a78EMY \u00a77\u25b8 \u00a7b\u00a7lVOTACIONES";

    public static final int STANDARD_COUNTDOWN_SEC = 20;
    public static final int FULL_COUNTDOWN_SEC = 10;
    public static final int VOTE_LOCK_SEC = 3;

    public enum SelectResult { OK, ALREADY_IN_TEAM, TEAM_FULL, UNBALANCED, INVALID_TEAM }
    public enum VoteResult { OK, LOCKED, INVALID }

    private final int teamCount;
    private final int teamSize;
    private final Map<UUID, Integer> manualTeam = new HashMap<>();
    private final Map<UUID, ClassicMechanics.ClassicProfile> modeVotes = new HashMap<>();
    private final Map<UUID, AlmaEmy.CombatProfile> combatVotes = new HashMap<>();

    public PrelobbyState(int teamCount, int teamSize) {
        if (teamCount < 2 || teamCount > 8) throw new IllegalArgumentException("teamCount out of range");
        if (teamSize < 1 || teamSize > 4) throw new IllegalArgumentException("teamSize out of range");
        this.teamCount = teamCount;
        this.teamSize = teamSize;
    }

    public int teamCount() { return teamCount; }
    public int teamSize() { return teamSize; }

    public Integer selectedTeam(UUID id) { return manualTeam.get(id); }

    public void selectRandom(UUID id) { manualTeam.remove(id); }

    public SelectResult trySelectTeam(UUID id, int team) {
        if (id == null || team < 0 || team >= teamCount) return SelectResult.INVALID_TEAM;
        Integer cur = manualTeam.get(id);
        if (cur != null && cur == team) return SelectResult.ALREADY_IN_TEAM;
        int[] counts = manualCounts(id);
        if (counts[team] >= teamSize) return SelectResult.TEAM_FULL;
        int newSize = counts[team] + 1;
        int minOther = Integer.MAX_VALUE;
        for (int i = 0; i < teamCount; i++) {
            if (i == team) continue;
            if (counts[i] < teamSize && counts[i] < minOther) minOther = counts[i];
        }
        if (minOther != Integer.MAX_VALUE && newSize - minOther >= 2) return SelectResult.UNBALANCED;
        manualTeam.put(id, team);
        return SelectResult.OK;
    }

    private int[] manualCounts(UUID exclude) {
        int[] c = new int[teamCount];
        for (Map.Entry<UUID, Integer> en : manualTeam.entrySet()) {
            if (exclude != null && exclude.equals(en.getKey())) continue;
            int t = en.getValue();
            if (t >= 0 && t < teamCount) c[t]++;
        }
        return c;
    }

    public List<UUID> membersOf(int team) {
        List<UUID> out = new ArrayList<>();
        for (Map.Entry<UUID, Integer> en : manualTeam.entrySet()) {
            if (en.getValue() == team) out.add(en.getKey());
        }
        return out;
    }

    /**
     * Deterministic final team assignment:
     * 1. Keep valid manual selections.
     * 2. Assign remaining players (sorted by UUID) to the team with fewest players.
     * 3. Returns null if fewer than 2 teams end up occupied.
     */
    public Map<UUID, Integer> resolveFinalTeams(Collection<UUID> players) {
        Map<UUID, Integer> out = new LinkedHashMap<>();
        int[] counts = new int[teamCount];
        List<UUID> sorted = new ArrayList<>(players);
        sorted.sort(Comparator.comparing(UUID::toString));
        List<UUID> pending = new ArrayList<>();
        for (UUID id : sorted) {
            Integer m = manualTeam.get(id);
            if (m != null && m >= 0 && m < teamCount && counts[m] < teamSize) {
                out.put(id, m);
                counts[m]++;
            } else {
                pending.add(id);
            }
        }
        for (UUID id : pending) {
            int best = -1;
            int bestCount = Integer.MAX_VALUE;
            for (int t = 0; t < teamCount; t++) {
                if (counts[t] < teamSize && counts[t] < bestCount) {
                    best = t;
                    bestCount = counts[t];
                }
            }
            if (best < 0) return null;
            out.put(id, best);
            counts[best]++;
        }
        int occupied = 0;
        for (int c : counts) if (c > 0) occupied++;
        if (occupied < 2) return null;
        return out;
    }

    public VoteResult voteMode(UUID id, ClassicMechanics.ClassicProfile profile, int countdownRemaining) {
        if (id == null || profile == null) return VoteResult.INVALID;
        if (countdownRemaining >= 0 && countdownRemaining <= VOTE_LOCK_SEC) return VoteResult.LOCKED;
        modeVotes.put(id, profile);
        return VoteResult.OK;
    }

    public VoteResult voteCombat(UUID id, AlmaEmy.CombatProfile profile, int countdownRemaining) {
        if (id == null || profile == null) return VoteResult.INVALID;
        if (countdownRemaining >= 0 && countdownRemaining <= VOTE_LOCK_SEC) return VoteResult.LOCKED;
        combatVotes.put(id, profile);
        return VoteResult.OK;
    }

    public ClassicMechanics.ClassicProfile modeVoteOf(UUID id) { return modeVotes.get(id); }
    public AlmaEmy.CombatProfile combatVoteOf(UUID id) { return combatVotes.get(id); }

    public int countMode(ClassicMechanics.ClassicProfile p) {
        int n = 0; for (ClassicMechanics.ClassicProfile v : modeVotes.values()) if (v == p) n++; return n;
    }

    public int countCombat(AlmaEmy.CombatProfile p) {
        int n = 0; for (AlmaEmy.CombatProfile v : combatVotes.values()) if (v == p) n++; return n;
    }

    /** Deterministic tie-break: PURO wins ties. */
    public ClassicMechanics.ClassicProfile winningMode() {
        return countMode(ClassicMechanics.ClassicProfile.PLUS) > countMode(ClassicMechanics.ClassicProfile.PURO)
                ? ClassicMechanics.ClassicProfile.PLUS : ClassicMechanics.ClassicProfile.PURO;
    }

    /** Deterministic tie-break: FAST wins ties. */
    public AlmaEmy.CombatProfile winningCombat() {
        return countCombat(AlmaEmy.CombatProfile.TACTICAL) > countCombat(AlmaEmy.CombatProfile.FAST)
                ? AlmaEmy.CombatProfile.TACTICAL : AlmaEmy.CombatProfile.FAST;
    }

    /** Synchronized countdown transition rule. Returns -1 when paused in WAITING. */
    public static int nextCountdown(int currentSec, int players, int minPlayers, int maxPlayers) {
        if (players < minPlayers) return -1;
        if (currentSec < 0) return players >= maxPlayers ? FULL_COUNTDOWN_SEC : STANDARD_COUNTDOWN_SEC;
        if (players >= maxPlayers && currentSec > FULL_COUNTDOWN_SEC) return FULL_COUNTDOWN_SEC;
        return Math.max(0, currentSec);
    }

    public void removePlayer(UUID id) {
        manualTeam.remove(id);
        modeVotes.remove(id);
        combatVotes.remove(id);
    }

    public void clearAll() {
        manualTeam.clear();
        modeVotes.clear();
        combatVotes.clear();
    }
}
