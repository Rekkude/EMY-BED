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

    private static volatile String serverIp = "play.emy.lat";
    public static String serverIp() { return serverIp; }
    public static void setServerIp(String ip) {
        if (ip != null && !ip.trim().isEmpty()) serverIp = ip.trim();
    }

    /** Bold per-mode scoreboard titles (<= 28 chars incl. color codes, 1.8.8 & 1.21.4 safe). */
    public static String modeTitle(Match.Mode mode) {
        if (mode == null) return "\u00a7b\u00a7lBEDWARS";
        switch (mode) {
            case FRACTURE: return "\u00a7b\u00a7lBEDWARS \u00a78- \u00a7d\u00a7lFRACTURE";
            case BLITZ:    return "\u00a7b\u00a7lBEDWARS \u00a78- \u00a76\u00a7lBLITZ";
            case CLASSIC:  return "\u00a7b\u00a7lBEDWARS \u00a78- \u00a7a\u00a7lCLASSIC";
            default:       return "\u00a7b\u00a7lBEDWARS";
        }
    }

    public static String shortMapLabel(String arenaId) {
        if (arenaId == null || arenaId.trim().isEmpty()) return "Arena";
        String low = arenaId.toLowerCase(Locale.ROOT);
        if (low.contains("casino")) return "Casino";
        if (low.contains("citadel") || low.contains("ciudadela")) return "Ciudadela";
        if (low.contains("rift")) return "Grieta";
        if (low.contains("seasons") || low.contains("estaciones")) return "Estaciones";
        if (low.contains("fallout")) return "Refugio 77";
        return prettyArenaName(arenaId);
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
        return sidebar(match, viewer, teams, arenaId, generatorLine, incursionPhase, 0);
    }

    public static List<String> sidebar(
            Match match,
            Match.Member viewer,
            int teams,
            String arenaId,
            String generatorLine,
            io.recodex.bedwars.core.Incursion.Phase incursionPhase,
            int maxPlayers) {
        return sidebar(match, viewer, teams, arenaId, generatorLine, incursionPhase, maxPlayers, false);
    }

    public static List<String> sidebar(
            Match match,
            Match.Member viewer,
            int teams,
            String arenaId,
            String generatorLine,
            io.recodex.bedwars.core.Incursion.Phase incursionPhase,
            int maxPlayers,
            boolean compact188) {
        return sidebar(match, viewer, teams, arenaId, generatorLine, incursionPhase, maxPlayers, compact188, null);
    }

    public static List<String> sidebar(
            Match match,
            Match.Member viewer,
            int teams,
            String arenaId,
            String generatorLine,
            io.recodex.bedwars.core.Incursion.Phase incursionPhase,
            int maxPlayers,
            boolean compact188,
            String fractureEventLine) {
        List<String> lines = new ArrayList<>();
        String footer = "\u00a7e" + serverIp;
        String header = arenaHeader(match.mode(), arenaId);
        Match.State state = match.state();
        if (state == Match.State.WAITING) {
            int count = match.members().size();
            int missing = Math.max(0, 2 - count);
            String playersText = maxPlayers > 0 ? (count + "/" + maxPlayers) : String.valueOf(count);
            lines.add("\u00a77" + header);
            lines.add("\u00a71");
            lines.add("\u00a7fEstado: \u00a7eEsperando");
            lines.add("\u00a7fJugadores: \u00a7a" + playersText);
            lines.add("\u00a7fInicio: \u00a7e" + (missing == 0 ? "Listo" : ("Falta " + missing)));
            lines.add("\u00a72");
            lines.add("\u00a7fEquipo: " + teamBadge(viewer.team));
            lines.add("\u00a77Salir: \u00a7f/leave");
            lines.add("\u00a73");
        } else if (state == Match.State.COUNTDOWN) {
            int count = match.members().size();
            String playersText = maxPlayers > 0 ? (count + "/" + maxPlayers) : String.valueOf(count);
            lines.add("\u00a77" + header);
            lines.add("\u00a71");
            lines.add("\u00a7fInicia en: \u00a7a" + match.countdown() + "s");
            lines.add("\u00a7fJugadores: \u00a7a" + playersText);
            lines.add("\u00a7fEquipo: " + teamBadge(viewer.team));
            lines.add("\u00a72");
            lines.add("\u00a77Salir: \u00a7f/leave");
            lines.add("\u00a73");
        } else if (state == Match.State.FINISHED) {
            lines.add("\u00a77" + header);
            lines.add("\u00a71");
            lines.add(match.winner() < 0 ? "\u00a7eEmpate" : "\u00a7aGana " + teamBadge(match.winner()));
            lines.add("\u00a7fEliminaciones: \u00a7a" + viewer.kills());
            lines.add("\u00a72");
            lines.add("\u00a77Partida finalizada");
            lines.add("\u00a73");
        } else if (!viewer.alive()) {
            lines.add("\u00a7cESPECTADOR \u00a78\u2022 \u00a7f" + formatTime(match.seconds()));
            lines.add("\u00a71");
            String alive = aliveSummary(match, teams);
            lines.add((teams <= 4 ? "\u00a77Vivos: \u00a7f" : "\u00a7f") + alive);
            lines.add("\u00a72");
            lines.add("\u00a77Observando la partida");
            lines.add("\u00a73");
        } else {
            String date = shortDate();
            lines.add("\u00a77" + date + " \u00a78\u00b7 \u00a77" + shortMapLabel(arenaId));
            switch (match.mode()) {
                case CLASSIC: classicBody(lines, match, viewer, teams, compact188); break;
                case BLITZ: blitzBody(lines, match, viewer, incursionPhase); break;
                case FRACTURE: fractureBody(lines, match, viewer, teams, compact188, fractureEventLine); break;
                default: evolutionBody(lines, match, viewer); break;
            }
            if (match.mode() != Match.Mode.CLASSIC || Math.min(8, teams) <= 4) lines.add("\u00a74");
        }
        lines.add(footer);
        return lines;
    }

    private static String arenaHeader(Match.Mode mode, String arenaId) {
        String modeLabel = prettyMode(mode);
        String arenaLabel = prettyArenaName(arenaId);
        if (arenaLabel.equalsIgnoreCase(modeLabel)) return modeLabel;
        return modeLabel + " \u00a78\u00b7 \u00a7f" + arenaLabel;
    }

    /**
     * Build the CLASSIC BossBar entry directly from real Match state and Endgame phase.
     * Uses a single channel ("classic") so transitions replace stale bars cleanly.
     */
    public static BossBarArbiter.Entry classicBossBar(Match match) {
        return classicBossBar(match, false);
    }

    public static BossBarArbiter.Entry classicBossBar(Match match, boolean alwaysVisible) {
        switch (match.state()) {
            case WAITING: {
                int count = match.members().size();
                return new BossBarArbiter.Entry(
                        "classic", 10,
                        "\u00a7e\u23f3 Esperando jugadores \u00b7 \u00a7f" + count,
                        Math.min(1.0, Math.max(0.1, count / 2.0)));
            }
            case COUNTDOWN: {
                int cd = match.countdown();
                String col = cd <= 3 ? "\u00a7c" : (cd <= 6 ? "\u00a7e" : "\u00a7a");
                return new BossBarArbiter.Entry(
                        "classic", 20,
                        col + "\u25b6 Iniciando en " + cd + "s",
                        Math.max(0.0, Math.min(1.0, cd / 10.0)));
            }
            case LIVE: {
                int elapsed = Math.max(0, match.seconds());
                int remaining = Math.max(0, match.duration() - elapsed);
                String clock = formatTime(remaining);
                Match.ClassicPhase phase = match.classicPhase();
                if (phase == Match.ClassicPhase.FINAL) {
                    return new BossBarArbiter.Entry(
                            "classic", 50,
                            "\u00a7c\u00a7l\u25c6 DUELO FINAL \u00a78| \u00a7f" + clock,
                            Math.min(1.0, remaining / 30.0));
                }
                if (phase == Match.ClassicPhase.SHRINKING) {
                    return new BossBarArbiter.Entry(
                            "classic", 40,
                            "\u00a7c\u00a7l\u25c6 WORLDBORDER \u00a78| \u00a7f" + clock,
                            match.classicBorderScale());
                }
                if (phase == Match.ClassicPhase.NO_RESPAWN) {
                    return new BossBarArbiter.Entry(
                            "classic", 30,
                            "\u00a7c\u00a7l\u25c6 RADAR UAV \u00a78| \u00a7f" + clock,
                            Math.min(1.0, (double) remaining / 300.0));
                }
                // Hidden during normal phases unless bossbar-always-visible=true; shown in final 45s before Bed Destruction.
                int bedsAt = Math.max(0, match.duration() - 300);
                int toBeds = bedsAt - elapsed;
                if (toBeds > 0 && toBeds <= 45) {
                    return new BossBarArbiter.Entry(
                            "classic", 20,
                            "\u00a7e\u00a7l\u25c6 DESTRUCCI\u00d3N DE CAMAS \u00a78| \u00a7fEn \u00a7e" + formatTime(toBeds),
                            (double) toBeds / 45.0);
                }
                if (alwaysVisible) {
                    int step = Math.max(30, (int) Math.round(240 * Math.max(0.25, match.classicPaceFactor())));
                    int phaseIdx = elapsed / step;
                    int phaseStart = phaseIdx * step;
                    int left = Math.max(0, (phaseStart + step) - elapsed);
                    String label = phaseIdx == 0 ? "DIAMANTE II" : phaseIdx == 1 ? "ESMERALDA II" : phaseIdx == 2 ? "DIAMANTE III" : phaseIdx == 3 ? "ESMERALDA III" : "CAMAS";
                    return new BossBarArbiter.Entry(
                            "classic", 10,
                            "\u00a7b\u00a7l\u25c6 " + label + " \u00a78| \u00a7fEn \u00a7b" + formatTime(left),
                            (double) left / step);
                }
                return null;
            }
            case FINISHED:
                return new BossBarArbiter.Entry(
                        "classic", 90,
                        match.winner() < 0 ? "EMPATE" : "VICTORIA \u00b7 " + teamName(match.winner()),
                        1.0);
            default:
                return null;
        }
    }

    public static String teamName(int team) {
        switch (team) {
            case 0: return "Rojo";
            case 1: return "Azul";
            case 2: return "Verde";
            case 3: return "Amarillo";
            case 4: return "Aqua";
            case 5: return "Blanco";
            case 6: return "Rosa";
            default: return "Gris";
        }
    }

    private static String teamBadge(int team) {
        switch (team) {
            case 0: return "\u00a7c\u00a7lR \u00a7fRojo";
            case 1: return "\u00a79\u00a7lA \u00a7fAzul";
            case 2: return "\u00a7a\u00a7lV \u00a7fVerde";
            case 3: return "\u00a7e\u00a7lA \u00a7fAmarillo";
            case 4: return "\u00a7b\u00a7lA \u00a7fAqua";
            case 5: return "\u00a7f\u00a7lB \u00a7fBlanco";
            case 6: return "\u00a7d\u00a7lR \u00a7fRosa";
            default: return "\u00a78\u00a7lG \u00a77Gris";
        }
    }

    /** 4-block progress bar (legacy helper kept for compatibility). */
    public static String miniBar(int left, int total, String activeColor) {
        return eventBar(left, total, activeColor, false);
    }

    /** Clean 10-segment progress bar without brackets, placed on its own line below the event. */
    public static String eventBar(int left, int total, String activeColor, boolean compact188) {
        int safeTotal = Math.max(1, total);
        double done = Math.max(0.0, Math.min(1.0, (double) (safeTotal - Math.max(0, left)) / safeTotal));
        int filled = (int) Math.round(done * 10.0);
        char fillChar = compact188 ? '-' : '\u25b0';
        char emptyChar = compact188 ? '-' : '\u25b1';
        StringBuilder sb = new StringBuilder(14);
        sb.append(activeColor);
        for (int i = 0; i < filled; i++) sb.append(fillChar);
        sb.append("\u00a78");
        for (int i = filled; i < 10; i++) sb.append(emptyChar);
        return sb.toString();
    }

    private static void addEventLines(List<String> lines, Match match, boolean compact188) {
        int elapsed = Math.max(0, match.seconds());
        int remaining = Math.max(0, match.duration() - elapsed);
        if (match.classicPhase() != Match.ClassicPhase.NORMAL) {
            lines.add("\u00a7e\u25b8 Radar \u00a77\u00b7 \u00a7c" + formatTime(remaining));
            return;
        }
        String label;
        int left;
        if (elapsed < 240) {
            label = "Diam. II"; left = 240 - elapsed;
        } else if (elapsed < 480) {
            label = "Esm. II"; left = 480 - elapsed;
        } else if (elapsed < 720) {
            label = "Diam. III"; left = 720 - elapsed;
        } else if (elapsed < 960) {
            label = "Esm. III"; left = 960 - elapsed;
        } else {
            label = "Camas"; left = Math.max(0, 1200 - elapsed);
        }
        String timeColor = left < 5 ? "\u00a7c" : (left < 15 ? "\u00a7e" : "\u00a7f");
        lines.add("\u00a7e\u25b8 " + label + "  " + timeColor + formatTime(left));
    }

    private static void classicBody(List<String> lines, Match match, Match.Member viewer, int teams, boolean compact188) {
        int shown = Math.min(8, teams);
        lines.add("\u00a71");
        addEventLines(lines, match, compact188);
        lines.add("\u00a72");
        for (int i = 0; i < shown; i++) {
            boolean hasMember = false;
            int alive = 0;
            for (Match.Member member : match.members()) {
                if (member.team == i) {
                    hasMember = true;
                    if (member.alive()) alive++;
                }
            }
            boolean hasBed = hasMember && match.team(i).anchor();
            String status = hasBed ? " \u00a7a\u2713" : (alive > 0 ? (" \u00a7e" + alive) : " \u00a7c\u2717");
            String selfTag = i == viewer.team ? (compact188 ? " \u00a77(T\u00da)" : " \u00a77\u2022 T\u00da") : "";
            lines.add(teamBadge(i) + status + selfTag);
        }
        lines.add("\u00a73");
        lines.add("\u00a7fBajas: \u00a7a" + viewer.kills() + " \u00a78\u00b7 \u00a7fFin: \u00a7b" + viewer.finals());
    }

    /** Color-code-safe 1.8.8 splitter ensuring prefix <= 16 and suffix <= 16. */
    public static String[] splitLegacy188(String line) {
        if (line == null) return new String[]{"", ""};
        if (line.length() <= 16) return new String[]{line, ""};
        int split = 16;
        if (line.charAt(split - 1) == '\u00a7') {
            split = 15;
        }
        String pre = line.substring(0, split);
        String carry = lastColors(pre);
        String rest = carry + line.substring(split);
        if (rest.length() > 16) {
            int cut = 16;
            if (rest.charAt(cut - 1) == '\u00a7') cut = 15;
            rest = rest.substring(0, cut);
        }
        return new String[]{pre, rest};
    }

    private static String lastColors(String text) {
        String color = "";
        String format = "";
        for (int i = 0; i < text.length() - 1; i++) {
            if (text.charAt(i) != '\u00a7') continue;
            char code = Character.toLowerCase(text.charAt(i + 1));
            if (code == 'r') {
                color = "";
                format = "";
            } else if ((code >= '0' && code <= '9') || (code >= 'a' && code <= 'f')) {
                color = "\u00a7" + code;
                format = "";
            } else if (code == 'k' || code == 'l' || code == 'm' || code == 'n' || code == 'o') {
                format = format + "\u00a7" + code;
            }
            i++;
        }
        return color + format;
    }

    /** Animated title for BLITZ 2.0 scoreboard (1.8.8 & 1.21.4 safe, zero flicker via display name update). */
    public static String blitzAnimatedTitle(long frame, Blitz2Rules.Phase phase, boolean bankrupt, boolean nightGold) {
        int idx = (int) Math.floorMod(frame, 4L);
        if (bankrupt || phase == Blitz2Rules.Phase.MUERTE_SUBITA) {
            String[] frames = {
                    "\u00a7c\u00a7lEMY \u00a78\u2022 \u00a76\u00a7lBEDWARS",
                    "\u00a76\u00a7lEMY \u00a78\u2022 \u00a7c\u00a7lBEDWARS",
                    "\u00a7c\u00a7lEMY \u00a78\u2022 \u00a7e\u00a7lBEDWARS",
                    "\u00a7e\u00a7lEMY \u00a78\u2022 \u00a7c\u00a7lBEDWARS"
            };
            return frames[idx];
        }
        if (nightGold) {
            String[] frames = {
                    "\u00a7b\u00a7lEMY \u00a78\u2022 \u00a7e\u00a7lBEDWARS",
                    "\u00a7e\u00a7lEMY \u00a78\u2022 \u00a7b\u00a7lBEDWARS",
                    "\u00a7f\u00a7lEMY \u00a78\u2022 \u00a7b\u00a7lBEDWARS",
                    "\u00a7b\u00a7lEMY \u00a78\u2022 \u00a76\u00a7lBEDWARS"
            };
            return frames[idx];
        }
        String[] frames = {
                "\u00a76\u00a7lEMY \u00a78\u2022 \u00a7e\u00a7lBEDWARS",
                "\u00a7e\u00a7lEMY \u00a78\u2022 \u00a7f\u00a7lBEDWARS",
                "\u00a7f\u00a7lEMY \u00a78\u2022 \u00a7b\u00a7lBEDWARS",
                "\u00a7e\u00a7lEMY \u00a78\u2022 \u00a76\u00a7lBEDWARS"
        };
        return frames[idx];
    }

    /** Dedicated BLITZ 2.0 sidebar restoring EMY • BEDWARS identity & play.emy.lat footer. */
    public static List<String> blitz2Sidebar(
            Match match,
            Match.Member viewer,
            int teams,
            int bankPool,
            String drainTag,
            int[] nexusCharges,
            int streak,
            boolean compact188) {
        return blitz2Sidebar(match, viewer, teams, bankPool, drainTag, nexusCharges, streak, compact188, null);
    }

    public static List<String> blitz2Sidebar(
            Match match,
            Match.Member viewer,
            int teams,
            int bankPool,
            String drainTag,
            int[] nexusCharges,
            int streak,
            boolean compact188,
            String arenaId) {
        List<String> lines = new ArrayList<>();
        int shown = Math.min(8, teams);
        boolean compactTeams = shown > 4;
        lines.add("\u00a77" + shortDate() + " \u00a78\u00b7 \u00a77" + shortMapLabel(arenaId));
        if (!compactTeams) lines.add("\u00a70");
        int elapsed = Math.max(0, match.seconds());
        Blitz2Rules.Phase ph = Blitz2Rules.phaseAt(elapsed);
        int left = BlitzMessages.secondsToNextPhase(elapsed);
        String phLabel = BlitzMessages.phaseColor(ph) + BlitzMessages.phaseShort(ph)
                + (left > 0 ? (" " + (ph == Blitz2Rules.Phase.CALMA ? "\u00a7b" : "\u00a7f") + formatTime(left)) : "");
        lines.add(phLabel);
        if (!compactTeams) lines.add("\u00a71");
        int bal = viewer.credits();
        boolean inDebt = bal == 0 || (drainTag != null && (drainTag.contains("QUIEBRA") || drainTag.contains("\u2193\u2193")));
        String oroVal = inDebt ? ("\u00a7c" + bal) : (bal < Blitz2Rules.LOW_GOLD_WARNING ? ("\u00a7c" + bal) : ("\u00a76" + bal));
        if (compactTeams) {
            lines.add("\u00a7fOro: " + oroVal + " \u00a78\u00b7 \u00a7fPozo: \u00a76" + bankPool + (inDebt ? " \u00a7c\u26a0" : ""));
        } else {
            lines.add("\u00a7fOro: " + oroVal + " " + (drainTag == null ? "\u00a77(Neutral)" : drainTag));
            lines.add("\u00a7fPozo: \u00a76" + bankPool + (inDebt ? " \u00a7c\u26a0" : ""));
        }
        if (!compactTeams) lines.add("\u00a72");
        for (int i = 0; i < shown; i++) {
            boolean hasMember = false;
            int alive = 0;
            for (Match.Member member : match.members()) {
                if (member.team == i) {
                    hasMember = true;
                    if (member.alive()) alive++;
                }
            }
            int ch = (!hasMember || !match.team(i).anchor()) ? 0 : (nexusCharges != null && i < nexusCharges.length ? nexusCharges[i] : Blitz2Rules.BED_MAX_CHARGES);
            String status;
            if (arenaId != null) {
                if (ch >= 3) status = " \u00a7a\u25cf\u25cf\u25cf";
                else if (ch == 2) status = " \u00a7e\u25cf\u25cf\u00a77\u25cb";
                else if (ch == 1) status = " \u00a7c\u25cf\u00a77\u25cb\u25cb";
                else status = " \u00a7c\u2718";
            } else {
                status = ch > 0 ? (" " + Blitz2Rules.formatNexusCharges(ch)) : (alive > 0 ? (" \u00a7e" + alive) : " \u00a7c\u2717");
            }
            String selfTag = i == viewer.team ? " \u00a77(T\u00fa)" : "";
            lines.add(teamBadge(i) + status + selfTag);
        }
        lines.add("\u00a73");
        lines.add("\u00a7fBajas: \u00a7a" + viewer.kills() + " \u00a78\u00b7 \u00a7fFin: \u00a7b" + viewer.finals());
        if (!compactTeams) lines.add("\u00a74");
        lines.add("\u00a7e" + serverIp);
        return lines;
    }

    private static void blitzBody(
            List<String> lines,
            Match match,
            Match.Member viewer,
            io.recodex.bedwars.core.Incursion.Phase incursionPhase) {
        int elapsed = Math.max(0, match.seconds());
        Blitz2Rules.Phase ph = Blitz2Rules.phaseAt(elapsed);
        int left = BlitzMessages.secondsToNextPhase(elapsed);
        lines.add("\u00a71");
        lines.add(BlitzMessages.phaseColor(ph) + BlitzMessages.phaseShort(ph) + (left > 0 ? "  \u00a7b" + formatTime(left) : ""));
        lines.add("\u00a72");
        int teams = match.teamCount();
        int shown = Math.min(8, teams);
        for (int i = 0; i < shown; i++) {
            boolean hasMember = false;
            int alive = 0;
            for (Match.Member member : match.members()) {
                if (member.team == i) {
                    hasMember = true;
                    if (member.alive()) alive++;
                }
            }
            boolean hasBed = hasMember && match.team(i).anchor();
            String status = hasBed ? " \u00a7b\u25c6\u25c6\u25c6" : (alive > 0 ? (" \u00a7e" + alive) : " \u00a7c\u2717");
            String selfTag = i == viewer.team ? " \u00a77\u2022 T\u00da" : "";
            lines.add(teamBadge(i) + status + selfTag);
        }
        lines.add("\u00a73");
        String oroCol=viewer.credits()==0?"\u00a74[QUIEBRA]":(viewer.credits()<Blitz2Rules.LOW_GOLD_WARNING?"\u00a7c":"\u00a7e")+viewer.credits();
        lines.add("\u00a7fBajas: \u00a7a" + viewer.kills() + (match.mode() == Match.Mode.BLITZ ? "  \u00a7fOro: " + oroCol : "  \u00a7fCre: \u00a7e" + viewer.credits()));
    }

    private static void fractureBody(List<String> lines, Match match, Match.Member viewer, int teams, boolean compact188, String fractureEventLine) {
        if (match.bedAnchors()) {
            lines.add("\u00a71");
            lines.add(fractureEventLine != null && !fractureEventLine.isEmpty() ? fractureEventLine : "\u00a77Evento: \u00a7e" + formatTime(match.seconds()));
            lines.add("\u00a72");
            int shown = Math.min(8, teams);
            for (int i = 0; i < shown; i++) {
                boolean hasMember = false;
                int alive = 0;
                for (Match.Member member : match.members()) {
                    if (member.team == i) {
                        hasMember = true;
                        if (member.alive()) alive++;
                    }
                }
                boolean hasAnchor = hasMember && match.team(i).anchor();
                String okMark = compact188 ? "\u00a7a+" : "\u00a7a\u2714";
                String deadMark = compact188 ? "\u00a7cx" : "\u00a7c\u2718";
                String status = hasAnchor ? (" " + okMark) : (alive > 0 ? (" \u00a7e" + alive) : (" " + deadMark));
                String selfTag = i == viewer.team ? " \u00a77(T\u00fa)" : "";
                lines.add(teamBadge(i) + status + selfTag);
            }
            lines.add("\u00a73");
            lines.add("\u00a7fBajas: \u00a7a" + viewer.kills() + " \u00a78\u00b7 \u00a7fFin: \u00a7b" + viewer.finals());
            return;
        }
        lines.add("\u00a7b\u25c6 \u00a77Objetivo: \u00a7fN\u00facleo vivo");
        lines.add(fractureEventLine != null && !fractureEventLine.isEmpty() ? fractureEventLine : row("Tiempo", formatTime(match.seconds())));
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
            if (summary.length() > 0) summary.append(' ');
            summary.append('E').append(i + 1).append(':').append(alive);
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

    private static String prettyMode(Match.Mode mode) {
        switch (mode) {
            case CLASSIC: return "Cl\u00e1sico";
            case BLITZ: return "Blitz";
            case FRACTURE: return "Fractura";
            default: return "Evoluci\u00f3n";
        }
    }

    /** Convert internal arena IDs (e.g. demo_classic) into clean display names. */
    public static String prettyArenaName(String arenaId) {
        if (arenaId == null || arenaId.trim().isEmpty()) return "Arena";
        String clean = arenaId.trim();
        if (clean.startsWith("demo_")) clean = clean.substring(5);
        clean = clean.replace('_', ' ').replace('-', ' ').trim();
        if (clean.isEmpty()) return "Arena";
        String lower = clean.toLowerCase(Locale.ROOT);
        if (lower.equals("classic")) return "Cl\u00e1sico";
        if (lower.equals("blitz")) return "Blitz";
        if (lower.equals("fracture")) return "Fractura";
        if (lower.startsWith("fracture rift") || lower.equals("rift")) return "Grieta";
        StringBuilder out = new StringBuilder(clean.length());
        boolean cap = true;
        for (int i = 0; i < clean.length(); i++) {
            char ch = clean.charAt(i);
            if (ch == ' ') { out.append(ch); cap = true; }
            else { out.append(cap ? Character.toUpperCase(ch) : Character.toLowerCase(ch)); cap = false; }
        }
        return out.toString();
    }

    private static final String[] LOBBY_TITLES = {
        "\u00a7b\u00a7lEMY \u00a7f\u00b7 \u00a7b\u00a7lBEDWARS",
        "\u00a7f\u00a7lEMY \u00a7b\u00b7 \u00a7b\u00a7lBEDWARS",
        "\u00a7b\u00a7lEMY \u00a7e\u00b7 \u00a7f\u00a7lBEDWARS",
        "\u00a7b\u00a7lEMY \u00a7f\u00b7 \u00a7f\u00a7lBEDWARS",
        "\u00a7f\u00a7lEMY \u00a7e\u00b7 \u00a7b\u00a7lBEDWARS",
        "\u00a7b\u00a7lEMY \u00a7f\u00b7 \u00a7e\u00a7lBEDWARS"
    };

    private static final String[] PULSE_FRAMES = {
        "\u00a7b\u25c6",
        "\u00a7f\u25c6",
        "\u00a73\u25c7",
        "\u00a7b\u25c7",
        "\u00a7b\u25c6",
        "\u00a73\u25c7"
    };

    /** Subtle zero-allocation coordinated EMY title wave driven by the shared 1s scheduler. */
    public static String lobbyTitle(long tick) {
        int idx = (int) (Math.abs(tick) % LOBBY_TITLES.length);
        return LOBBY_TITLES[idx];
    }

    /** Subtle diamond accent synchronized with the title wave. */
    public static String activityPulse(long tick) {
        int idx = (int) (Math.abs(tick) % PULSE_FRAMES.length);
        return PULSE_FRAMES[idx];
    }

    /** Lobby identity sidebar built only from real counts (no commands, no technical mode lists). */
    public static List<String> lobbySidebar(int online, int classic, int blitz, int fracture) {
        return lobbySidebar(online, classic, blitz, fracture, 0L, 0L, 0L);
    }

    /** Coordinated EMY Scoreboard V4 lobby layout (zero extra tasks, zero commands). */
    public static List<String> lobbySidebar(int online, int classic, int blitz, int fracture, long tick) {
        return lobbySidebar(online, classic, blitz, fracture, tick, 0L, 0L);
    }

    /** Coordinated EMY Scoreboard V4 lobby layout with real personal stats (O(1) memory lookup). */
    public static List<String> lobbySidebar(int online, int classic, int blitz, int fracture, long tick, long wins, long kills) {
        int total = classic + blitz + fracture;
        int frame = (int) (Math.abs(tick) % LOBBY_TITLES.length);
        String accent = PULSE_FRAMES[frame];
        List<String> lines = new ArrayList<>();
        lines.add("\u00a78        \u00b7 v0.3");
        lines.add("\u00a71");
        lines.add(accent + " \u00a7fEstado: " + (total > 0 ? "\u00a7aActivo" : "\u00a7ePreparando"));
        lines.add("\u00a7fEn l\u00ednea: \u00a7a" + online);
        lines.add("\u00a7fSalas: \u00a7b" + total);
        lines.add("\u00a72");
        lines.add("\u00a7fVictorias: \u00a7a" + wins);
        lines.add("\u00a7fEliminaciones: \u00a7a" + kills);
        lines.add("\u00a73");
        lines.add("\u00a7e" + serverIp);
        return lines;
    }

    public static String shortDate() {
        return new java.text.SimpleDateFormat("dd/MM/yy", Locale.ROOT).format(new Date());
    }

    public static String formatTime(int totalSeconds) {        int s = Math.max(0, totalSeconds);
        return String.format(Locale.ROOT, "%02d:%02d", s / 60, s % 60);
    }
}
