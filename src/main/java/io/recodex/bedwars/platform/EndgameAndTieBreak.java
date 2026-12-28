package io.recodex.bedwars.platform;

import io.recodex.bedwars.core.Match;
import java.util.*;

/**
 * Pure-Java endgame rules for CLASSIC, BLITZ and FRACTURE:
 * - Sudden Death (last 90s): beds fall + center pressure zone (r <= 22, 10s grace, 1.0 HP / 2s)
 * - Deterministic tie-breaker (zero draws possible)
 * - Independent Grand Final / Win / Loss templates per mode
 * Zero Bukkit dependencies for deterministic unit testing and dual 1.8.8 / 1.21.4 safety.
 */
public final class EndgameAndTieBreak {
    public static final int SUDDEN_DEATH_WINDOW_SEC = 90;
    public static final String SUDDEN_DEATH_CHAT = "\u00a7c\u2620 \u00a7f\u00a1Muerte S\u00fabita! Todas las camas han ca\u00eddo. \u00a1Al centro!";
    public static final double CENTER_PRESSURE_RADIUS = 22.0;
    public static final int OUTSIDE_GRACE_SEC = 10;
    public static final int OUTSIDE_DAMAGE_INTERVAL_SEC = 2;
    public static final double OUTSIDE_DAMAGE_HP = 1.0;
    public static final String OUTSIDE_ACTION_BAR = "\u00a7c\u00a1Ac\u00e9rcate al centro!";

    public static final class TeamSnapshot {
        public final int teamId;
        public final boolean activeBed;
        public final int bedLives;
        public final int alivePlayers;
        public final int totalGold;
        public final int finalKills;
        public final int totalKills;
        public final double totalHp;

        public TeamSnapshot(int teamId, boolean activeBed, int bedLives, int alivePlayers,
                            int totalGold, int finalKills, int totalKills, double totalHp) {
            this.teamId = teamId;
            this.activeBed = activeBed;
            this.bedLives = Math.max(0, bedLives);
            this.alivePlayers = Math.max(0, alivePlayers);
            this.totalGold = Math.max(0, totalGold);
            this.finalKills = Math.max(0, finalKills);
            this.totalKills = Math.max(0, totalKills);
            this.totalHp = Math.max(0.0, totalHp);
        }
    }

    public static final class TieBreakResult {
        public final int winnerTeam;
        public final String reason;

        public TieBreakResult(int winnerTeam, String reason) {
            this.winnerTeam = winnerTeam;
            this.reason = reason;
        }
    }

    public static boolean isSuddenDeathTime(int seconds, int duration) {
        return duration > 0 && seconds >= Math.max(0, duration - SUDDEN_DEATH_WINDOW_SEC);
    }

    /**
     * Deterministic tie-breaker: NEVER returns a draw when at least 1 team is present.
     * Order:
     * 1. Active bed (in BLITZ, highest bedLives)
     * 2. Most alive players
     * 3. BLITZ: highest totalGold; CLASSIC/FRACTURE: most finalKills -> most totalKills
     * 4. Highest sum of current HP of alive players (lowest teamId as absolute final deterministic guard)
     */
    public static TieBreakResult resolveTieBreak(Match.Mode mode, List<TeamSnapshot> snapshots) {
        if (snapshots == null || snapshots.isEmpty()) return new TieBreakResult(0, "supervivencia");
        TeamSnapshot best = snapshots.get(0);
        String reason = "supervivencia";
        for (int i = 1; i < snapshots.size(); i++) {
            TeamSnapshot cand = snapshots.get(i);
            int c1;
            if (mode == Match.Mode.BLITZ) {
                int bestL = best.activeBed ? best.bedLives : 0;
                int candL = cand.activeBed ? cand.bedLives : 0;
                c1 = Integer.compare(candL, bestL);
                if (c1 != 0) { if (c1 > 0) best = cand; reason = "m\u00e1s vidas de cama"; continue; }
            } else {
                c1 = Boolean.compare(cand.activeBed, best.activeBed);
                if (c1 != 0) { if (c1 > 0) best = cand; reason = "cama activa"; continue; }
            }
            int c2 = Integer.compare(cand.alivePlayers, best.alivePlayers);
            if (c2 != 0) { if (c2 > 0) best = cand; reason = "m\u00e1s jugadores vivos"; continue; }
            if (mode == Match.Mode.BLITZ) {
                int c3 = Integer.compare(cand.totalGold, best.totalGold);
                if (c3 != 0) { if (c3 > 0) best = cand; reason = "m\u00e1s Oro"; continue; }
            } else {
                int c3a = Integer.compare(cand.finalKills, best.finalKills);
                if (c3a != 0) { if (c3a > 0) best = cand; reason = "m\u00e1s bajas finales"; continue; }
                int c3b = Integer.compare(cand.totalKills, best.totalKills);
                if (c3b != 0) { if (c3b > 0) best = cand; reason = "m\u00e1s bajas"; continue; }
            }
            int c4 = Double.compare(cand.totalHp, best.totalHp);
            if (c4 != 0) { if (c4 > 0) best = cand; reason = "mayor vida restante"; continue; }
            // Absolute deterministic fallback: lowest teamId wins (zero draws ever).
            if (cand.teamId < best.teamId) { best = cand; reason = "desempate final"; }
        }
        return new TieBreakResult(best.teamId, reason);
    }

    public static String formatTieBreakLine(String teamName, String reason) {
        return "\u00a76\u2605 \u00a7fVictoria por desempate: \u00a7a" + teamName + " \u00a77(" + reason + ")";
    }

    /** Mode-specific Grand Final, Win and Loss copy (zero generic shared text). */
    public static final class EndMessages {
        public final String grandFinalTitle;
        public final String grandFinalSubtitleTemplate;
        public final String winTitle;
        public final String winSubtitle;
        public final String loseTitle;
        public final String loseSubtitleTemplate;

        EndMessages(String grandFinalTitle, String grandFinalSubtitleTemplate,
                    String winTitle, String winSubtitle,
                    String loseTitle, String loseSubtitleTemplate) {
            this.grandFinalTitle = grandFinalTitle;
            this.grandFinalSubtitleTemplate = grandFinalSubtitleTemplate;
            this.winTitle = winTitle;
            this.winSubtitle = winSubtitle;
            this.loseTitle = loseTitle;
            this.loseSubtitleTemplate = loseSubtitleTemplate;
        }

        public String grandFinalSubtitle(String teamA, String teamB) {
            return grandFinalSubtitleTemplate.replace("<A>", teamA).replace("<B>", teamB);
        }

        public String loseSubtitle(String winnerTeam) {
            return loseSubtitleTemplate.replace("<Equipo>", winnerTeam);
        }
    }

    private static final EndMessages CLASSIC_END = new EndMessages(
        "\u00a7a\u2605 \u00a1LA GRAN FINAL!",
        "\u00a7fSolo quedan <A> \u00a77vs <B>\u00a7f. \u00a1Que gane el mejor!",
        "\u00a7a\u00a7l\u00a1GANASTE!",
        "\u00a7fCampe\u00f3n de \u00a7aCLASSIC",
        "\u00a7c\u00a7l\u00a1PERDISTE!",
        "\u00a77Gan\u00f3 <Equipo> \u00a78\u00b7 \u00a7f\u00a1Buen intento!"
    );

    private static final EndMessages BLITZ_END = new EndMessages(
        "\u00a76\u2605 \u00a1MESA FINAL \u00b7 ALL-IN!",
        "\u00a7f<A> \u00a77vs <B>\u00a7f. \u00a1El ganador se lleva la banca!",
        "\u00a76\u00a7l\u00a1GANASTE!",
        "\u00a7e\u00a1Te llevaste toda la Banca!",
        "\u00a7c\u00a7l\u00a1PERDISTE!",
        "\u00a77La casa gan\u00f3 esta vez \u00a78\u00b7 \u00a7fGan\u00f3 <Equipo>"
    );

    private static final EndMessages FRACTURE_END = new EndMessages(
        "\u00a7d\u2726 \u00a1DUELO DE LA GRIETA!",
        "\u00a7f<A> \u00a77vs <B>\u00a7f. \u00a1Solo uno sobrevive a la anomal\u00eda!",
        "\u00a7d\u00a7l\u00a1GANASTE!",
        "\u00a7f\u00a1Sobreviviste a la \u00a7dGrieta\u00a7f!",
        "\u00a7c\u00a7l\u00a1PERDISTE!",
        "\u00a77La grieta te consumi\u00f3 \u00a78\u00b7 \u00a7fGan\u00f3 <Equipo>"
    );

    public static EndMessages messagesFor(Match.Mode mode) {
        if (mode == Match.Mode.BLITZ) return BLITZ_END;
        if (mode == Match.Mode.FRACTURE) return FRACTURE_END;
        return CLASSIC_END;
    }

    /** Per-second tracker for Sudden Death center pressure zone (r <= 22). */
    public static final class OutsideZoneTracker {
        private final Map<UUID, Integer> outsideSeconds = new HashMap<>();

        /** Returns true if player should take 1.0 HP damage on this tick. */
        public boolean tickPlayer(UUID id, boolean outside) {
            if (id == null) return false;
            if (!outside) { outsideSeconds.remove(id); return false; }
            int sec = outsideSeconds.getOrDefault(id, 0) + 1;
            outsideSeconds.put(id, sec);
            if (sec <= OUTSIDE_GRACE_SEC) return false;
            return ((sec - OUTSIDE_GRACE_SEC) % OUTSIDE_DAMAGE_INTERVAL_SEC) == 0;
        }

        public int secondsOutside(UUID id) {
            return id == null ? 0 : outsideSeconds.getOrDefault(id, 0);
        }

        public void clear(UUID id) {
            if (id != null) outsideSeconds.remove(id);
        }

        public void clearAll() {
            outsideSeconds.clear();
        }
    }

    /** Mode-specific team broadcast for BLITZ Caja Fuerte claims. */
    public static String formatSafeChestTeamMsg(String playerName, String rewardShort) {
        return "\u00a76\u2726 \u00a7e" + playerName + " \u00a7freclam\u00f3 la Caja Fuerte: \u00a7a" + rewardShort + " \u00a77(para todo el equipo)";
    }

    private EndgameAndTieBreak() {}
}
