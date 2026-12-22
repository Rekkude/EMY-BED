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

    public static String formatTime(int totalSeconds) {
        int s = Math.max(0, totalSeconds);
        return String.format(Locale.ROOT, "%02d:%02d", s / 60, s % 60);
    }
}
