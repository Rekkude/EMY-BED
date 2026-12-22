package io.recodex.bedwars.platform;

import io.recodex.bedwars.core.Match;
import io.recodex.bedwars.platform.hud.*;
import java.util.*;

/**
 * Clean, lightweight HUD & state-presentation adapter bridging core match states
 * to EMY HUD Engine (HudDirector, SidebarRenderer, BossBarArbiter) without bloating
 * RecodexPlugin.java. Zero Bukkit dependency in snapshot logic for deterministic testing.
 */
public final class ExperienceService {
    private final Map<UUID, HudDirector> hudByPlayer = new HashMap<>();
    private final Map<String, BossBarArbiter> barByArena = new HashMap<>();

    public HudDirector directorFor(UUID playerId, int maxLineLength) {
        return hudByPlayer.computeIfAbsent(
                playerId,
                k -> new HudDirector(maxLineLength, VisualProfile.FULL));
    }

    public BossBarArbiter arbiterFor(String arenaId) {
        return barByArena.computeIfAbsent(arenaId, k -> new BossBarArbiter());
    }

    public void removePlayer(UUID playerId) {
        hudByPlayer.remove(playerId);
    }

    public void removeArena(String arenaId) {
        BossBarArbiter arbiter = barByArena.remove(arenaId);
        if (arbiter != null) arbiter.clearAll();
    }

    public int activePlayerCount() { return hudByPlayer.size(); }
    public int activeArenaCount() { return barByArena.size(); }

    /**
     * Build state-appropriate sidebar lines for WAITING, COUNTDOWN, LIVE, SPECTATOR, or FINISHED.
     * Detailed defense counts stay private to the player's own team.
     */
    public static List<String> buildSidebarLines(
            Match.Mode mode,
            Match.State state,
            int seconds,
            int countdown,
            int teamIndex,
            boolean teamBedAlive,
            boolean spectator,
            int kills,
            int credits,
            int winnerTeam) {
        List<String> lines = new ArrayList<>();
        lines.add("EMY BED · " + mode.name());
        if (state == Match.State.WAITING) {
            lines.add("Esperando...");
            lines.add("Modo: " + mode.name());
        } else if (state == Match.State.COUNTDOWN) {
            lines.add("Inicio: " + countdown + "s");
            lines.add("Equipo: " + (teamIndex + 1));
        } else if (state == Match.State.FINISHED) {
            lines.add(winnerTeam < 0 ? "Fin: Empate" : "Gano E" + (winnerTeam + 1));
            lines.add("Bajas: " + kills);
        } else if (spectator) {
            lines.add("ESPECTADOR");
            lines.add("Tiempo: " + formatTime(seconds));
        } else {
            lines.add("Tiempo: " + formatTime(seconds));
            lines.add("Equipo: " + (teamIndex + 1));
            lines.add("Cama: " + (teamBedAlive ? "ACTIVA" : "ROTA"));
            lines.add("Bajas: " + kills);
            lines.add("Creditos: " + credits);
        }
        return lines;
    }

    /** Public survival information only. No enemy location, resources or defense details. */
    public static List<String> classicSidebar(Match match,Match.Member viewer,int teams){
        List<String> lines=new ArrayList<>();
        lines.add("CLASSIC "+formatTime(match.seconds()));
        lines.add(viewer.alive()?"Tu equipo: "+(viewer.team+1):"ESPECTADOR");
        int[] alive=new int[Math.min(8,teams)];
        for(Match.Member member:match.members())if(member.alive()&&member.team<alive.length)alive[member.team]++;
        for(int i=0;i<alive.length;i++)lines.add("E"+(i+1)+" "+(match.team(i).anchor()?"\u2713":"\u2717")+" "+alive[i]+(viewer.team==i?" Tu":""));
        lines.add("Bajas: "+viewer.kills());
        lines.add("Fin: "+formatTime(Math.max(0,match.duration()-match.seconds())));
        lines.add("EMY NETWORK");
        return lines;
    }

    public static List<String> sidebar(Match match, Match.Member viewer, int teams, String arenaId) {
        return sidebar(match, viewer, teams, arenaId, null);
    }

    public static List<String> sidebar(Match match, Match.Member viewer, int teams, String arenaId, String generatorLine) {
        return sidebar(match, viewer, teams, arenaId, generatorLine, null);
    }

    /**
     * Unified sidebar with a common EMY-BED identity and a per-mode body.
     * Only public team survival plus the viewer's own private data is shown.
     * generatorLine is an optional, already bounded summary of the viewer's base.
     * incursionPhase is an optional real BLITZ Incursion phase (null when disabled).
     */
    public static List<String> sidebar(
            Match match,
            Match.Member viewer,
            int teams,
            String arenaId,
            String generatorLine,
            io.recodex.bedwars.core.Incursion.Phase incursionPhase) {
        List<String> lines = new ArrayList<>();
        lines.add("\u00a78> \u00a77" + modeName(match.mode()) + " \u00a78| \u00a77" + arenaId + (match.test() ? " \u00a7cTEST" : ""));
        Match.State state = match.state();
        if (state == Match.State.WAITING) {
            lines.add(row("Estado", "Esperando"));
            lines.add(row("Equipos", String.valueOf(teams)));
            lines.add(row("En sala", String.valueOf(match.members().size())));
            lines.add("\u00a78> \u00a77Entra con \u00a7f/bed jugar " + arenaId);
        } else if (state == Match.State.COUNTDOWN) {
            lines.add(row("Inicio", match.countdown() + "s"));
            lines.add(row("Equipo", "E" + (viewer.team + 1)));
        } else if (state == Match.State.FINISHED) {
            lines.add("\u00a78> " + (match.winner() < 0 ? "\u00a7eEmpate" : "\u00a7aGana el equipo " + (match.winner() + 1)));
            lines.add(row("Tus bajas", String.valueOf(viewer.kills())));
            lines.add("\u00a78> \u00a77Regresa con \u00a7f/bed salir");
        } else if (!viewer.alive()) {
            lines.add("\u00a78> \u00a7cESPECTADOR");
            lines.add(row("Tiempo", formatTime(match.seconds())));
            lines.add(row("Vivos", aliveSummary(match, teams)));
            lines.add("\u00a78> \u00a77Salir: \u00a7f/bed salir");
        } else {
            switch (match.mode()) {
                case CLASSIC: classicBody(lines, match, viewer, teams, generatorLine); break;
                case BLITZ: blitzBody(lines, match, viewer, incursionPhase); break;
                case FRACTURE: fractureBody(lines, match, viewer); break;
                default: evolutionBody(lines, match, viewer); break;
            }
        }
        lines.add("\u00a78EMY NETWORK");
        return lines;
    }

    /**
     * Build the CLASSIC BossBar entry directly from real Match state and Endgame phase.
     * Uses a single channel ("classic") so transitions replace stale bars cleanly.
     */
    public static BossBarArbiter.Entry classicBossBar(Match match) {
        switch (match.state()) {
            case COUNTDOWN:
                return new BossBarArbiter.Entry(
                        "classic", 20,
                        "CLASSIC | Inicio en " + match.countdown() + "s",
                        match.countdown() / 12.0);
            case LIVE: {
                int remaining = Math.max(0, match.duration() - match.seconds());
                String clock = formatTime(remaining);
                Match.ClassicPhase phase = match.classicPhase();
                if (phase == Match.ClassicPhase.FINAL) {
                    return new BossBarArbiter.Entry(
                            "classic", 50,
                            "CLASSIC | Fase final (" + clock + ")",
                            Math.min(1.0, remaining / 30.0));
                }
                if (phase == Match.ClassicPhase.SHRINKING) {
                    return new BossBarArbiter.Entry(
                            "classic", 40,
                            "CLASSIC | Borde cerrando (" + clock + ")",
                            match.classicBorderScale());
                }
                if (phase == Match.ClassicPhase.NO_RESPAWN) {
                    return new BossBarArbiter.Entry(
                            "classic", 30,
                            "CLASSIC | Sin reaparicion (" + clock + ")",
                            (double) remaining / Math.max(1, match.duration()));
                }
                return new BossBarArbiter.Entry(
                        "classic", 10,
                        "CLASSIC | " + clock + " restantes",
                        (double) remaining / Math.max(1, match.duration()));
            }
            case FINISHED:
                return new BossBarArbiter.Entry(
                        "classic", 90,
                        match.winner() < 0 ? "CLASSIC | Empate" : "CLASSIC | Victoria del equipo " + (match.winner() + 1),
                        1.0);
            default:
                return null;
        }
    }

    private static void classicBody(List<String> lines, Match match, Match.Member viewer, int teams, String generatorLine) {
        lines.add(row("Tiempo", formatTime(match.seconds())));
        lines.add(row("Fase", classicPhase(match.classicPhase())));
        lines.add(row("Tu equipo", "E" + (viewer.team + 1) + " " + anchor(match.team(viewer.team).anchor())));
        if (generatorLine != null && !generatorLine.isEmpty()) lines.add(row("Gen", generatorLine));
        int shown = Math.min(8, teams);
        for (int i = 0; i < shown; i++) {
            int alive = 0;
            for (Match.Member member : match.members()) if (member.alive() && member.team == i) alive++;
            lines.add("\u00a7" + (i == viewer.team ? "f" : "7") + "E" + (i + 1) + " "
                    + anchor(match.team(i).anchor()) + " \u00a77" + alive);
        }
        lines.add(row("Tus bajas", viewer.kills() + " \u00a78| \u00a77Creditos \u00a7f" + viewer.credits()));
    }

    private static void blitzBody(
            List<String> lines,
            Match match,
            Match.Member viewer,
            io.recodex.bedwars.core.Incursion.Phase incursionPhase) {
        lines.add(row("Tiempo", formatTime(match.seconds())));
        lines.add(row("Flujo", fluxName(match.flux())));
        String inc = incursionLabel(incursionPhase);
        if (inc != null) lines.add(row("Evento", inc));
        lines.add(row("Tu nexo", anchor(match.team(viewer.team).anchor())));
        lines.add(row("Tus bajas", viewer.kills() + " \u00a78| \u00a77Creditos \u00a7f" + viewer.credits()));
    }

    private static void fractureBody(List<String> lines, Match match, Match.Member viewer) {
        lines.add(row("Tiempo", formatTime(match.seconds())));
        io.recodex.bedwars.core.Fracture fracture = match.fracture();
        if (fracture != null) {
            io.recodex.bedwars.core.LivingCore core = fracture.core(viewer.team);
            lines.add(row("Fase", fracturePhaseName(fracture.phase())));
            lines.add(row("Nucleo", core.integrity() + "/" + core.maxIntegrity() + " " + core.state()));
            lines.add(row("Socket", String.valueOf(core.socket() + 1)));
            lines.add(row("Nivel", String.valueOf(fracture.level(viewer.team))));
            String card = activeFractureCard(match, viewer.id);
            if (card != null) lines.add(row("Poder", card));
        }
        lines.add(row("Tus bajas", viewer.kills() + " \u00a78| \u00a77Creditos \u00a7f" + viewer.credits()));
    }

    private static String incursionLabel(io.recodex.bedwars.core.Incursion.Phase phase) {
        if (phase == null) return null;
        switch (phase) {
            case WARNING: return "\u00a7eIncursion!";
            case ACTIVE: return "\u00a7cIncursion";
            case RETREAT: return "\u00a76Retirada";
            default: return null;
        }
    }

    private static String fracturePhaseName(io.recodex.bedwars.core.Fracture.Phase phase) {
        switch (phase) {
            case FRACTURE: return "Fractura";
            case COLLAPSE: return "Colapso";
            default: return "Inicial";
        }
    }

    private static String activeFractureCard(Match match, UUID viewerId) {
        for (io.recodex.bedwars.core.PowerDraft.Card c : io.recodex.bedwars.core.PowerDraft.Card.values()) {
            if (match.card(viewerId, c)) return c.title;
        }
        return null;
    }

    private static void evolutionBody(List<String> lines, Match match, Match.Member viewer) {
        lines.add(row("Tiempo", formatTime(match.seconds())));
        lines.add(row("Tu nexo", anchor(match.team(viewer.team).anchor())));
        lines.add(row("Flujo", fluxName(match.flux())));
        lines.add(row("Tus bajas", viewer.kills() + " \u00a78| \u00a77Creditos \u00a7f" + viewer.credits()));
    }

    private static String aliveSummary(Match match, int teams) {
        StringBuilder summary = new StringBuilder();
        for (int i = 0; i < Math.min(8, teams); i++) {
            int alive = 0;
            for (Match.Member member : match.members()) if (member.alive() && member.team == i) alive++;
            if (summary.length() > 0) summary.append(" \u00a78| ");
            summary.append("\u00a77E").append(i + 1).append(' ').append(alive);
        }
        return summary.toString();
    }

    private static String row(String label, String value) {
        return "\u00a78> \u00a77" + label + ": \u00a7f" + value;
    }

    private static String anchor(boolean active) {
        return active ? "\u00a7aACTIVO" : "\u00a7cCAIDO";
    }

    private static String modeName(Match.Mode mode) {
        switch (mode) {
            case CLASSIC: return "CLASSIC";
            case BLITZ: return "BLITZ";
            case FRACTURE: return "FRACTURE";
            default: return "EVOLUTION";
        }
    }

    private static String fluxName(Match.Flux flux) {
        switch (flux) {
            case FOUNDRY: return "Fundicion";
            case RELAY: return "Relevo";
            case ASCENSION: return "Ascension";
            default: return "Calma";
        }
    }

    private static String classicPhase(Match.ClassicPhase phase) {
        switch (phase) {
            case NO_RESPAWN: return "Sin reaparicion";
            case SHRINKING: return "Borde cerrando";
            case FINAL: return "Final";
            default: return "Normal";
        }
    }

    private static final String[] LOBBY_TITLES = {
        "\u00a7b\u00a7lE\u00a7f\u00a7lMY \u00a73\u00a7lBEDWARS",
        "\u00a7f\u00a7lE\u00a7b\u00a7lM\u00a7f\u00a7lY \u00a7b\u00a7lBEDWARS",
        "\u00a73\u00a7lEM\u00a7b\u00a7lY \u00a7f\u00a7lB\u00a7b\u00a7lEDWARS",
        "\u00a7b\u00a7lEMY \u00a7f\u00a7lBE\u00a7b\u00a7lDWARS",
        "\u00a7b\u00a7lEMY \u00a73\u00a7lBED\u00a7f\u00a7lWARS",
        "\u00a73\u00a7lEMY \u00a7b\u00a7lBEDWARS"
    };

    private static final String[] PULSE_FRAMES = {
        "\u00a7a\u25cf",
        "\u00a72\u25cf",
        "\u00a7a\u25cb",
        "\u00a7b\u25cf"
    };

    /** Subtle zero-allocation wave title animation driven by the shared 1s scheduler. */
    public static String lobbyTitle(long tick) {
        int idx = (int) (Math.abs(tick) % LOBBY_TITLES.length);
        return LOBBY_TITLES[idx];
    }

    /** Subtle activity indicator symbol driven by the shared 1s scheduler. */
    public static String activityPulse(long tick) {
        int idx = (int) (Math.abs(tick) % PULSE_FRAMES.length);
        return PULSE_FRAMES[idx];
    }

    /** Lobby identity sidebar built only from real counts (no invented stats). */
    public static List<String> lobbySidebar(int online, int classic, int blitz, int fracture) {
        return lobbySidebar(online, classic, blitz, fracture, 0L);
    }

    /** Lobby identity sidebar with optional centralized pulse frame (zero extra tasks). */
    public static List<String> lobbySidebar(int online, int classic, int blitz, int fracture, long tick) {
        int total = classic + blitz + fracture;
        String pulse = activityPulse(tick);
        List<String> lines = new ArrayList<>();
        lines.add("\u00a78\u00a7m\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500");
        lines.add(pulse + " \u00a77Estado: \u00a7a" + (total > 0 ? "DISPONIBLE" : "PREPARANDO"));
        lines.add("\u00a78\u25aa \u00a77Jugadores: \u00a7f" + online);
        lines.add("\u00a78\u25aa \u00a77Arenas: \u00a7f" + total);
        lines.add("  \u00a7a\u25cf \u00a77CLASSIC: \u00a7f" + classic);
        lines.add("  \u00a7e\u25cf \u00a77BLITZ: \u00a7f" + blitz);
        lines.add("  \u00a7d\u25cf \u00a77FRACTURE: \u00a7f" + fracture);
        lines.add("\u00a78\u00a7m\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500\u2500 ");
        lines.add("\u00a7f/bed \u00a77menu principal");
        lines.add("\u00a7f/bed jugar \u00a77<arena>");
        lines.add("\u00a7b\u00a7lEMY NETWORK");
        return lines;
    }

    public static String formatTime(int totalSeconds) {        int s = Math.max(0, totalSeconds);
        return String.format(Locale.ROOT, "%02d:%02d", s / 60, s % 60);
    }
}
