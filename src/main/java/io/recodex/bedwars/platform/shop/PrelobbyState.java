package io.recodex.bedwars.platform.shop;

import java.util.*;

/**
 * Clean-room MIT pure-Java state machine for EMY-BED CLASSIC group prelobby:
 * - Deterministic anti-stacking team selection & final assignment
 * - Phase A voting (1 vote/player/category, 3s lock, deterministic tie-break to defaults):
 *   1) MatchPace: NORMAL (default) | FAST | FRENETIC
 *   2) FragileBridges: OFF (default) | ON
 *   3) VisualAtmosphere: MAP_DEFAULT (default) | DAY | SUNSET | NIGHT | STORM
 * - Legacy mode/combat votes retained for backward compatibility with existing tests.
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

    public enum MatchPace {
        NORMAL("Normal", 1.0, 1.0, 1.0),
        FAST("R\u00e1pido", 1.5, 0.75, 0.70),
        FRENETIC("Fren\u00e9tico", 2.0, 0.55, 0.55);

        public final String displayName;
        /** Multiplier for base Iron/Gold forge speed (higher = faster). */
        public final double forgeSpeedMult;
        /** Multiplier for Diamond/Emerald drop intervals (lower = faster). */
        public final double midDropFactor;
        /** Multiplier for global phase timestamps/durations (lower = shorter). */
        public final double phaseTimeFactor;

        MatchPace(String displayName, double forgeSpeedMult, double midDropFactor, double phaseTimeFactor) {
            this.displayName = displayName;
            this.forgeSpeedMult = forgeSpeedMult;
            this.midDropFactor = midDropFactor;
            this.phaseTimeFactor = phaseTimeFactor;
        }
    }

    public enum FragileBridges {
        OFF("Desactivado"),
        ON("Activado");

        public final String displayName;
        FragileBridges(String displayName) { this.displayName = displayName; }
    }

    public enum VisualAtmosphere {
        MAP_DEFAULT("Mapa", -1L, false),
        DAY("D\u00eda", 6000L, false),
        SUNSET("Atardecer", 12500L, false),
        NIGHT("Noche", 18000L, false),
        STORM("Tormenta visual", 18000L, true);

        public final String displayName;
        /** World/player time tick, or -1 to respect the map's native time. */
        public final long timeTick;
        /** Cosmetic rain only (no lightning damage, no fire/TNT extinguishing). */
        public final boolean storm;

        VisualAtmosphere(String displayName, long timeTick, boolean storm) {
            this.displayName = displayName;
            this.timeTick = timeTick;
            this.storm = storm;
        }
    }

    public enum GameModifier {
        NORMAL("Normal", 1.0, 1.0),
        DOUBLE_GEN("Doble Generador", 2.0, 1.0),
        FAST_EVENTS("Eventos R\u00e1pidos", 1.0, 0.65);

        public final String displayName;
        /** Multiplier for base generator speed (2.0 for DOUBLE_GEN). */
        public final double generatorSpeedMult;
        /** Multiplier for rotating event interval (0.65 for FAST_EVENTS). */
        public final double eventIntervalFactor;

        GameModifier(String displayName, double generatorSpeedMult, double eventIntervalFactor) {
            this.displayName = displayName;
            this.generatorSpeedMult = generatorSpeedMult;
            this.eventIntervalFactor = eventIntervalFactor;
        }
    }

    private final int teamCount;
    private final int teamSize;
    private final Map<UUID, Integer> manualTeam = new HashMap<>();
    private final Map<UUID, ClassicMechanics.ClassicProfile> modeVotes = new HashMap<>();
    private final Map<UUID, AlmaEmy.CombatProfile> combatVotes = new HashMap<>();
    private final Map<UUID, MatchPace> paceVotes = new HashMap<>();
    private final Map<UUID, FragileBridges> fragileVotes = new HashMap<>();
    private final Map<UUID, VisualAtmosphere> atmosphereVotes = new HashMap<>();
    private final Map<UUID, GameModifier> modifierVotes = new HashMap<>();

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

    // --- Phase A Votes ---
    public VoteResult votePace(UUID id, MatchPace pace, int countdownRemaining) {
        if (id == null || pace == null) return VoteResult.INVALID;
        if (countdownRemaining >= 0 && countdownRemaining <= VOTE_LOCK_SEC) return VoteResult.LOCKED;
        paceVotes.put(id, pace);
        return VoteResult.OK;
    }

    public VoteResult voteFragile(UUID id, FragileBridges fragile, int countdownRemaining) {
        if (id == null || fragile == null) return VoteResult.INVALID;
        if (countdownRemaining >= 0 && countdownRemaining <= VOTE_LOCK_SEC) return VoteResult.LOCKED;
        fragileVotes.put(id, fragile);
        return VoteResult.OK;
    }

    public VoteResult voteAtmosphere(UUID id, VisualAtmosphere atm, int countdownRemaining) {
        if (id == null || atm == null) return VoteResult.INVALID;
        if (countdownRemaining >= 0 && countdownRemaining <= VOTE_LOCK_SEC) return VoteResult.LOCKED;
        atmosphereVotes.put(id, atm);
        return VoteResult.OK;
    }

    public MatchPace paceVoteOf(UUID id) { return paceVotes.get(id); }
    public FragileBridges fragileVoteOf(UUID id) { return fragileVotes.get(id); }
    public VisualAtmosphere atmosphereVoteOf(UUID id) { return atmosphereVotes.get(id); }

    public int countPace(MatchPace p) {
        int n = 0; for (MatchPace v : paceVotes.values()) if (v == p) n++; return n;
    }

    public int countFragile(FragileBridges f) {
        int n = 0; for (FragileBridges v : fragileVotes.values()) if (v == f) n++; return n;
    }

    public int countAtmosphere(VisualAtmosphere a) {
        int n = 0; for (VisualAtmosphere v : atmosphereVotes.values()) if (v == a) n++; return n;
    }

    /** Deterministic tie-break: NORMAL wins ties (order NORMAL -> FAST -> FRENETIC). */
    public MatchPace winningPace() {
        MatchPace best = MatchPace.NORMAL;
        int bestCount = countPace(MatchPace.NORMAL);
        for (MatchPace p : new MatchPace[]{MatchPace.FAST, MatchPace.FRENETIC}) {
            int c = countPace(p);
            if (c > bestCount) { best = p; bestCount = c; }
        }
        return best;
    }

    /** Deterministic tie-break: OFF wins ties. */
    public FragileBridges winningFragile() {
        return countFragile(FragileBridges.ON) > countFragile(FragileBridges.OFF)
                ? FragileBridges.ON : FragileBridges.OFF;
    }

    /** Deterministic tie-break: MAP_DEFAULT wins ties (order MAP_DEFAULT -> DAY -> SUNSET -> NIGHT -> STORM). */
    public VisualAtmosphere winningAtmosphere() {
        VisualAtmosphere best = VisualAtmosphere.MAP_DEFAULT;
        int bestCount = countAtmosphere(VisualAtmosphere.MAP_DEFAULT);
        for (VisualAtmosphere a : VisualAtmosphere.values()) {
            if (a == VisualAtmosphere.MAP_DEFAULT) continue;
            int c = countAtmosphere(a);
            if (c > bestCount) { best = a; bestCount = c; }
        }
        return best;
    }

    public static String summaryLine(MatchPace pace, FragileBridges fragile, VisualAtmosphere atm) {
        MatchPace p = pace == null ? MatchPace.NORMAL : pace;
        FragileBridges f = fragile == null ? FragileBridges.OFF : fragile;
        VisualAtmosphere a = atm == null ? VisualAtmosphere.MAP_DEFAULT : atm;
        return "\u00a7bRitmo: \u00a7f" + p.displayName
                + " \u00a78\u2022 \u00a7bPuentes fr\u00e1giles: \u00a7f" + f.displayName
                + " \u00a78\u2022 \u00a7bAmbiente: \u00a7f" + a.displayName;
    }

    public VoteResult voteModifier(UUID id, GameModifier mod, int countdownRemaining) {
        if (id == null || mod == null) return VoteResult.INVALID;
        if (countdownRemaining >= 0 && countdownRemaining <= VOTE_LOCK_SEC) return VoteResult.LOCKED;
        modifierVotes.put(id, mod);
        return VoteResult.OK;
    }

    public GameModifier modifierVoteOf(UUID id) { return modifierVotes.get(id); }

    public int countModifier(GameModifier m) {
        int n = 0; for (GameModifier v : modifierVotes.values()) if (v == m) n++; return n;
    }

    /** Deterministic tie-break: NORMAL wins ties (order NORMAL -> DOUBLE_GEN -> FAST_EVENTS). */
    public GameModifier winningModifier() {
        GameModifier best = GameModifier.NORMAL;
        int bestCount = countModifier(GameModifier.NORMAL);
        for (GameModifier m : new GameModifier[]{GameModifier.DOUBLE_GEN, GameModifier.FAST_EVENTS}) {
            int c = countModifier(m);
            if (c > bestCount) { best = m; bestCount = c; }
        }
        return best;
    }

    public static String summaryLineWithModifier(VisualAtmosphere atm, GameModifier mod) {
        VisualAtmosphere a = atm == null ? VisualAtmosphere.MAP_DEFAULT : atm;
        GameModifier m = mod == null ? GameModifier.NORMAL : mod;
        return "\u00a7bHorario: \u00a7f" + a.displayName
                + " \u00a78\u2022 \u00a7bModificador: \u00a7f" + m.displayName;
    }

    // --- Legacy votes (kept for backward compatibility) ---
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

    public ClassicMechanics.ClassicProfile winningMode() {
        return countMode(ClassicMechanics.ClassicProfile.PLUS) > countMode(ClassicMechanics.ClassicProfile.PURO)
                ? ClassicMechanics.ClassicProfile.PLUS : ClassicMechanics.ClassicProfile.PURO;
    }

    public AlmaEmy.CombatProfile winningCombat() {
        return countCombat(AlmaEmy.CombatProfile.TACTICAL) > countCombat(AlmaEmy.CombatProfile.FAST)
                ? AlmaEmy.CombatProfile.TACTICAL : AlmaEmy.CombatProfile.FAST;
    }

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
        paceVotes.remove(id);
        fragileVotes.remove(id);
        atmosphereVotes.remove(id);
        modifierVotes.remove(id);
    }

    public void clearAll() {
        manualTeam.clear();
        modeVotes.clear();
        combatVotes.clear();
        paceVotes.clear();
        fragileVotes.clear();
        atmosphereVotes.clear();
        modifierVotes.clear();
    }
}
