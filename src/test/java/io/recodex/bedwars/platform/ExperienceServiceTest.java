package io.recodex.bedwars.platform;

import io.recodex.bedwars.core.Match;
import io.recodex.bedwars.platform.hud.*;
import java.util.*;

/** Regression tests for ExperienceService state-specific sidebars, arbiters, and cleanup. */
public final class ExperienceServiceTest {
    private static int assertions;

    private static void check(boolean cond, String msg) {
        assertions++;
        if (!cond) throw new AssertionError("FAIL: " + msg);
    }

    public static void main(String[] args) {
        ExperienceService svc = new ExperienceService();
        UUID p1 = UUID.randomUUID();
        UUID p2 = UUID.randomUUID();

        // 1. State-specific sidebars
        List<String> waiting = ExperienceService.buildSidebarLines(Match.Mode.CLASSIC, Match.State.WAITING, 0, 0, 0, true, false, 0, 0, -1);
        check(waiting.get(1).contains("Esperando"), "WAITING sidebar");

        List<String> countdown = ExperienceService.buildSidebarLines(Match.Mode.CLASSIC, Match.State.COUNTDOWN, 0, 10, 0, true, false, 0, 0, -1);
        check(countdown.get(1).contains("10s"), "COUNTDOWN sidebar");

        List<String> live = ExperienceService.buildSidebarLines(Match.Mode.CLASSIC, Match.State.LIVE, 125, 0, 0, true, false, 3, 24, -1);
        check(live.contains("Tiempo: 02:05"), "LIVE formatted clock");
        check(live.contains("Cama: ACTIVA"), "LIVE bed status");
        check(live.contains("Bajas: 3"), "LIVE kills");

        List<String> spec = ExperienceService.buildSidebarLines(Match.Mode.CLASSIC, Match.State.LIVE, 125, 0, -1, false, true, 0, 0, -1);
        check(spec.contains("ESPECTADOR"), "SPECTATOR sidebar");
        check(!spec.contains("Creditos: 0"), "SPECTATOR hides private team economy");

        List<String> fin = ExperienceService.buildSidebarLines(Match.Mode.CLASSIC, Match.State.FINISHED, 300, 0, 0, true, false, 4, 0, 0);
        check(fin.get(1).contains("Gano E1"), "FINISHED winner sidebar");

        // 2. Differential rendering via ExperienceService
        HudDirector d1 = svc.directorFor(p1, 32);
        SidebarRenderer.Diff first = d1.updateSidebar(live);
        check(first.changedCount == live.size(), "initial sidebar diff");
        SidebarRenderer.Diff second = d1.updateSidebar(live);
        check(second.changedCount == 0, "identical sidebar emits zero diffs");

        // 3. BossBar arbitration per arena
        BossBarArbiter bar = svc.arbiterFor("classic_demo");
        bar.put(new BossBarArbiter.Entry("timer", 10, "Tiempo 02:05", 0.5));
        bar.put(new BossBarArbiter.Entry("alert", 90, "Cama bajo ataque", 1.0));
        check("alert".equals(bar.active().channel), "critical alert preempts timer");
        bar.clear("alert");
        check("timer".equals(bar.active().channel), "fallback to timer");

        // 4. Deterministic cleanup
        svc.directorFor(p2, 32);
        check(svc.activePlayerCount() == 2 && svc.activeArenaCount() == 1, "tracked counts");
        svc.removePlayer(p1);
        svc.removePlayer(p2);
        svc.removeArena("classic_demo");
        check(svc.activePlayerCount() == 0 && svc.activeArenaCount() == 0, "zero leaked state");

        // 4b. Per-arena arbitrers stay isolated
        BossBarArbiter arenaA = svc.arbiterFor("arena_a");
        BossBarArbiter arenaB = svc.arbiterFor("arena_b");
        arenaA.put(new BossBarArbiter.Entry("timer", 10, "A", 0.5));
        check(arenaA.active().channel.equals("timer") && arenaB.active() == null, "per-arena bossbar isolation");
        svc.removeArena("arena_a");
        check(arenaB.active() == null && svc.activeArenaCount() == 1, "arena removal does not leak");

        for(int teams:new int[]{2,4,8}){
            Match match=new Match(teams,2,Match.Mode.CLASSIC,1L);
            for(int i=0;i<teams*2;i++)match.join(UUID.randomUUID());
            Match.Member viewer=match.members().iterator().next();
            List<String> publicLines=ExperienceService.classicSidebar(match,viewer,teams);
            check(publicLines.size()<=15,"client row limit");
            check(publicLines.size()==teams+5,"all public teams are present");
            for(String line:publicLines)check(!line.contains("Creditos")&&!line.contains("Defensa"),"no enemy private data");
        }

        // 5. Unified sidebar identity: header, mode, map and state-specific body
        Match classic = new Match(2, 2, Match.Mode.CLASSIC, 7L);
        UUID id1 = UUID.randomUUID(), id2 = UUID.randomUUID();
        classic.join(id1);
        Match.Member viewer = classic.member(id1);
        List<String> waitingUnified = ExperienceService.sidebar(classic, viewer, 2, "demo_classic_2");
        check(waitingUnified.get(0).contains("Cl\u00e1sico") && !waitingUnified.get(0).contains("demo_"), "V4 hides internal demo_ id");
        check(waitingUnified.stream().anyMatch(l -> l.contains("Esperando")), "unified WAITING body");
        classic.join(id2);
        check(classic.state() == Match.State.COUNTDOWN, "classic countdown");
        List<String> countdownUnified = ExperienceService.sidebar(classic, viewer, 2, "demo_classic_2");
        check(countdownUnified.stream().anyMatch(l -> l.contains("Inicia en")), "unified COUNTDOWN body");
        classic.start();
        check(classic.state() == Match.State.LIVE, "classic live");
        List<String> classicLive = ExperienceService.sidebar(classic, viewer, 2, "demo_classic_2");
        check(classicLive.stream().anyMatch(l -> l.contains("Cl\u00e1sico")), "classic identity");
        check(classicLive.stream().anyMatch(l -> l.contains("Rojo")) && classicLive.stream().anyMatch(l -> l.contains("Azul")), "classic team board");
        check(classicLive.stream().anyMatch(l -> l.contains("Bajas:") && l.contains("Camas:")), "classic private stats");
        check(classicLive.size() <= SidebarRenderer.MAX_LINES, "classic fits client rows");

        Match blitz = new Match(2, 2, Match.Mode.BLITZ, 7L);
        UUID b1 = UUID.randomUUID(); blitz.join(b1); blitz.join(UUID.randomUUID()); blitz.start();
        List<String> blitzLines = ExperienceService.sidebar(blitz, blitz.member(b1), 2, "demo_blitz_2");
        check(blitzLines.stream().anyMatch(l -> l.contains("\u00a78\u2022 \u00a7eBlitz")), "blitz date • mode identity");
        check(blitzLines.stream().noneMatch(l -> l.contains("Modo:")), "blitz omits Modo: label");
        check(blitzLines.stream().anyMatch(l -> l.contains("Calma") && l.contains("01:30")), "blitz phase countdown body");
        check(blitzLines.stream().noneMatch(l -> l.contains("[T]")), "blitz omits duplicate [T] clock row");
        check(blitzLines.stream().anyMatch(l -> l.contains("\u25c6") && l.contains("T\u00da")), "blitz nexus badge body");
        check(blitzLines.stream().anyMatch(l -> l.contains("Bajas:") && l.contains("Cre:")), "blitz compact summary body");
        for (String bl : blitzLines) {
            String[] sp = ExperienceService.splitLegacy188(bl);
            check(sp[0].length() <= 16 && sp[1].length() <= 16, "blitz splitLegacy188 <= 16: " + bl);
        }

        Match fracture = new Match(2, 2, Match.Mode.FRACTURE, 7L);
        UUID f1 = UUID.randomUUID(); fracture.join(f1); fracture.join(UUID.randomUUID()); fracture.start();
        check(fracture.fracture() != null, "fracture core initialized");
        List<String> fractureLines = ExperienceService.sidebar(fracture, fracture.member(f1), 2, "demo_fracture");
        check(fractureLines.stream().anyMatch(l -> l.contains("\u00a78\u2022 \u00a7dFracture")), "fracture date • mode identity");
        check(fractureLines.stream().noneMatch(l -> l.contains("Modo:")), "fracture omits Modo: label");
        check(fractureLines.stream().anyMatch(l -> l.contains("Nucleo")), "fracture core body");
        check(fractureLines.stream().anyMatch(l -> l.contains("Socket")), "fracture socket body");

        // 6. Spectator and finished presentations
        Match four = new Match(4, 1, Match.Mode.CLASSIC, 3L);
        UUID[] ids = new UUID[4];
        for (int i = 0; i < 4; i++) { ids[i] = UUID.randomUUID(); four.join(ids[i]); }
        four.start();
        check(four.destroy(ids[0], 1), "enemy anchor destroyed");
        four.defeat(ids[1], ids[0]);
        Match.Member dead = four.member(ids[1]);
        check(!dead.alive(), "victim eliminated");
        List<String> spectator = ExperienceService.sidebar(four, dead, 4, "demo_classic_4");
        check(spectator.stream().anyMatch(l -> l.contains("ESPECTADOR")), "spectator sidebar");

        Match duel = new Match(2, 2, Match.Mode.CLASSIC, 11L);
        UUID w = UUID.randomUUID(), loser = UUID.randomUUID();
        duel.join(w); duel.join(loser); duel.start();
        duel.destroy(w, 1); duel.defeat(loser, w);
        check(duel.state() == Match.State.FINISHED, "duel finished");
        List<String> finished = ExperienceService.sidebar(duel, duel.member(w), 2, "demo_classic_2");
        check(finished.stream().anyMatch(l -> l.contains("Gana") && l.contains("Rojo")), "finished winner sidebar");
        check(finished.stream().anyMatch(l -> l.contains("finalizada")), "finished clean status");
        check(finished.stream().noneMatch(l -> l.contains("/bed")), "finished has no raw commands");

        // 7. Eight-team classic stays within the client row limit
        Match eight = new Match(8, 1, Match.Mode.CLASSIC, 5L);
        UUID e1 = UUID.randomUUID(); eight.join(e1);
        for (int i = 1; i < 8; i++) eight.join(UUID.randomUUID());
        eight.start();
        check(ExperienceService.sidebar(eight, eight.member(e1), 8, "demo_classic_8").size() <= SidebarRenderer.MAX_LINES,
            "eight teams fit client rows");

        // 8. V2 CLASSIC Endgame BossBar reflects real Match.ClassicPhase
        Match eg = new Match(2, 1, Match.Mode.CLASSIC, 19L);
        UUID egA = UUID.randomUUID(), egB = UUID.randomUUID();
        eg.join(egA); eg.join(egB);
        BossBarArbiter.Entry cdBar = ExperienceService.classicBossBar(eg);
        check(cdBar != null && cdBar.priority == 20 && cdBar.title.contains("Iniciando en"), "V2 COUNTDOWN bar");
        eg.start();
        BossBarArbiter.Entry liveBar = ExperienceService.classicBossBar(eg);
        check(liveBar == null, "BossBar hidden during normal phase by default");
        BossBarArbiter.Entry alwaysBar = ExperienceService.classicBossBar(eg, true);
        check(alwaysBar != null && alwaysBar.title.contains("DIAMANTE II"), "BossBar visible when bossbar-always-visible=true");
        for (int s = 0; s < 1155; s++) eg.tick(Collections.<UUID>emptySet(), -1);
        BossBarArbiter.Entry preBedsBar = ExperienceService.classicBossBar(eg);
        check(preBedsBar != null && preBedsBar.priority == 20 && preBedsBar.title.contains("DESTRUCCI"), "BossBar appears in last 45s before Bed Destruction");
        int noRespawnAt = 45;
        for (int s = 0; s < noRespawnAt; s++) eg.tick(Collections.<UUID>emptySet(), -1);
        BossBarArbiter.Entry nrBar = ExperienceService.classicBossBar(eg);
        check(nrBar != null && nrBar.priority == 30 && nrBar.title.contains("RADAR UAV"), "V2 NO_RESPAWN Radar UAV bar");
        while (eg.classicPhase() != Match.ClassicPhase.SHRINKING && eg.state() == Match.State.LIVE) {
            eg.tick(Collections.<UUID>emptySet(), -1);
        }
        BossBarArbiter.Entry shBar = ExperienceService.classicBossBar(eg);
        check(shBar != null && shBar.priority == 40 && shBar.title.contains("WORLDBORDER"), "V2 SHRINKING WorldBorder bar");
        while (eg.classicPhase() != Match.ClassicPhase.FINAL && eg.state() == Match.State.LIVE) {
            eg.tick(Collections.<UUID>emptySet(), -1);
        }
        BossBarArbiter.Entry fnBar = ExperienceService.classicBossBar(eg);
        check(fnBar != null && fnBar.priority == 50 && fnBar.title.contains("DUELO FINAL"), "V2 FINAL Duelo Final bar");

        // 9. V3 BLITZ sidebar shows real Incursion phase only when active/warning/retreat
        List<String> blitzWarn = ExperienceService.sidebar(blitz, blitz.member(b1), 2, "demo_blitz_2", null, io.recodex.bedwars.core.Incursion.Phase.WARNING);
        check(blitzWarn.stream().anyMatch(l -> l.contains("Calma")), "V3 WARNING keeps compact phase row");
        List<String> blitzActive = ExperienceService.sidebar(blitz, blitz.member(b1), 2, "demo_blitz_2", null, io.recodex.bedwars.core.Incursion.Phase.ACTIVE);
        check(blitzActive.stream().anyMatch(l -> l.contains("Bajas:") && l.contains("Cre:")), "V3 ACTIVE keeps compact summary");
        List<String> blitzRetreat = ExperienceService.sidebar(blitz, blitz.member(b1), 2, "demo_blitz_2", null, io.recodex.bedwars.core.Incursion.Phase.RETREAT);
        check(blitzRetreat.stream().anyMatch(l -> l.contains("\u25c6")), "V3 RETREAT keeps nexus badge");
        List<String> blitzIdle = ExperienceService.sidebar(blitz, blitz.member(b1), 2, "demo_blitz_2", null, io.recodex.bedwars.core.Incursion.Phase.WAITING);
        check(blitzIdle.stream().noneMatch(l -> l.contains("Evento")), "V3 WAITING hides event row");

        // 10. V4 FRACTURE friendly phase name and V5 spectator/finished clean status (no raw commands)
        check(fractureLines.stream().anyMatch(l -> l.contains("\u00a78\u2022 \u00a7dFracture")), "soft Fracture mode line");
        check(blitzWarn.stream().anyMatch(l -> l.contains("\u00a78\u2022 \u00a7eBlitz")), "soft Blitz mode line");
        check(classicLive.get(0).contains("\u00a78\u2022 \u00a7bCl\u00e1sico") && !classicLive.get(0).contains("Modo:"), "classic date • mode line without Modo:");
        check(fractureLines.stream().anyMatch(l -> l.contains("Inicial")), "V4 FRACTURE localized phase name");
        check(spectator.stream().noneMatch(l -> l.contains("/bed")), "V5 spectator has no raw commands");
        check(finished.stream().noneMatch(l -> l.contains("/bed")), "V5 finished has no raw commands");

        // 11. Scoreboard V4 lobby: no commands, no technical mode words, real stats, 6-frame loop
        List<String> lobbyLines = ExperienceService.lobbySidebar(3, 1, 1, 1, 0L, 4L, 12L);
        check(lobbyLines.size() <= SidebarRenderer.MAX_LINES, "lobby sidebar fits row limit");
        check(lobbyLines.stream().noneMatch(l -> l.contains("/bed")), "lobby V4 hides raw commands");
        check(lobbyLines.stream().noneMatch(l -> l.contains("CLASSIC") || l.contains("BLITZ") || l.contains("FRACTURE")), "lobby V4 hides technical mode names");
        check(lobbyLines.stream().anyMatch(l -> l.contains("Salas") && l.contains("3")), "lobby V4 total rooms count");
        check(lobbyLines.stream().anyMatch(l -> l.contains("Victorias") && l.contains("4")), "lobby V4 real wins");
        check(lobbyLines.stream().anyMatch(l -> l.contains("Eliminaciones") && l.contains("12")), "lobby V4 real kills");
        check(lobbyLines.stream().anyMatch(l -> l.contains("Activo")), "lobby V4 active state when rooms > 0");
        List<String> emptyLobby = ExperienceService.lobbySidebar(1, 0, 0, 0);
        check(emptyLobby.stream().anyMatch(l -> l.contains("Preparando")), "lobby V4 preparing state when rooms == 0");
        check(!ExperienceService.lobbyTitle(0).equals(ExperienceService.lobbyTitle(1)), "lobby V4 title animates");
        check(ExperienceService.lobbyTitle(0).equals(ExperienceService.lobbyTitle(6)), "lobby V4 title loops across 6 frames");
        check(!ExperienceService.activityPulse(0).equals(ExperienceService.activityPulse(1)), "lobby V4 pulse synchronized");
        check(ExperienceService.prettyArenaName("demo_classic").equals("Cl\u00e1sico"), "prettyArenaName demo_classic");
        // 12. No duplicated mode · arena label and WAITING BossBar singular
        Match waitClassic = new Match(2, 2, Match.Mode.CLASSIC, 1L);
        waitClassic.join(p1);
        List<String> waitLines = ExperienceService.sidebar(waitClassic, waitClassic.member(p1), 2, "demo_classic", null, null, 4);
        check(waitLines.stream().noneMatch(l -> l.contains("Cl\u00e1sico") && l.indexOf("Cl\u00e1sico") != l.lastIndexOf("Cl\u00e1sico")), "no duplicate Clasico · Clasico");
        check(waitLines.stream().anyMatch(l -> l.contains("1/4")), "waiting sidebar shows X/Y");
        BossBarArbiter.Entry waitBar1 = ExperienceService.classicBossBar(waitClassic);
        check(waitBar1 != null && waitBar1.title.contains("Esperando jugadores"), "waiting BossBar singular");
        waitClassic.join(p2);
        check(waitClassic.state() == Match.State.COUNTDOWN, "2 players trigger countdown");
        BossBarArbiter.Entry waitCdBar = ExperienceService.classicBossBar(waitClassic);
        check(waitCdBar != null && waitCdBar.title.contains("Iniciando en"), "countdown BossBar");
        // 13. LIVE CLASSIC competitive EMY design (no Gen clutter, no dead credits, colored team names, clean [T])
        waitClassic.start();
        List<String> liveClassic = ExperienceService.sidebar(waitClassic, waitClassic.member(p1), 2, "demo_classic", "H12 O3 D0 E1", null, 4);
        check(liveClassic.stream().noneMatch(l -> l.contains("Cr\u00e9d:")), "CLASSIC live hides dead credits");
        check(liveClassic.stream().noneMatch(l -> l.contains("Gen:")), "CLASSIC live removes Gen clutter");
        check(liveClassic.stream().noneMatch(l -> l.contains("Objetivo:")), "CLASSIC live removes Objetivo clutter");
        check(liveClassic.stream().anyMatch(l -> l.contains("Rojo") && l.contains("\u2022 T\u00da")), "CLASSIC live shows colored team name Rojo • TU");
        check(liveClassic.stream().anyMatch(l -> l.contains("Azul")), "CLASSIC live shows colored team name Azul");
        check(liveClassic.stream().anyMatch(l -> l.contains("Bajas:") && l.contains("Camas:")), "CLASSIC live shows Bajas/Camas");
        check(liveClassic.stream().noneMatch(l -> l.contains("B/F/C")), "CLASSIC live has no B/F/C abbreviation");
        check(liveClassic.get(2).contains("\u25b8 Diam. II") && !liveClassic.get(2).contains("["), "compact event line ▸ Diam. II · MM:SS");
        check(liveClassic.stream().noneMatch(l -> l.contains("\u2500\u2500")), "bottom dash separator replaced by clean blank line");
        // Verify 1.8.8 compact mode uses (TÚ)
        List<String> liveClassic188 = ExperienceService.sidebar(waitClassic, waitClassic.member(p1), 2, "demo_classic", null, null, 4, true);
        check(liveClassic188.stream().noneMatch(l -> l.contains("[") && l.contains("]")), "1.8.8 compact omits brackets");
        check(liveClassic188.stream().anyMatch(l -> l.contains("Rojo") && l.contains("(T\u00da)")), "1.8.8 compact uses (TU)");
        // Verify 2, 4, and 8 team adaptive layouts + 1.8.8 splitLegacy188 prefix/suffix <= 16
        for (int teamCount : new int[]{2, 4, 8}) {
            Match m = new Match(teamCount, 2, Match.Mode.CLASSIC, 31L);
            UUID firstPlayer = null;
            for (int ti = 0; ti < teamCount * 2; ti++) {
                UUID u = UUID.randomUUID();
                if (firstPlayer == null) firstPlayer = u;
                m.join(u);
            }
            m.start();
            // Break Amarillo (or last team) bed to test broken bed + alive count
            int targetTeam = teamCount > 3 ? 3 : 1;
            m.destroy(firstPlayer, targetTeam);
            List<String> mod = ExperienceService.sidebar(m, m.member(firstPlayer), teamCount, "demo_classic", null, null, teamCount * 2, false);
            List<String> leg = ExperienceService.sidebar(m, m.member(firstPlayer), teamCount, "demo_classic", null, null, teamCount * 2, true);
            check(mod.size() <= 15 && leg.size() <= 15, teamCount + " teams fit <= 15 lines");
            check(mod.get(2).contains("\u25b8 Diam. II"), teamCount + " teams compact event line");
            check(mod.stream().noneMatch(l -> l.contains("\u2500\u2500")), teamCount + " teams has no dash separator");
            check(mod.stream().anyMatch(l -> l.contains("\u2713")), teamCount + " teams alive bed check");
            check(mod.stream().anyMatch(l -> l.contains("\u00a7e2")), teamCount + " teams broken bed alive count");
            for (String line : mod) {
                check(line.length() <= 40, "modern <= 40 chars (" + teamCount + "t, len=" + line.length() + "): " + line);
                check(!line.contains("B/F/C"), "no B/F/C abbreviation");
            }
            for (String line : leg) {
                check(line.length() <= 40, "1.8.8 <= 40 chars (" + teamCount + "t, len=" + line.length() + "): " + line);
                String[] parts = ExperienceService.splitLegacy188(line);
                check(parts[0].length() <= 16 && parts[1].length() <= 16, "1.8.8 prefix/suffix <= 16: " + parts[0] + " | " + parts[1]);
                check(!parts[0].endsWith("\u00a7"), "1.8.8 prefix never ends with dangling section sign");
            }
        }
        // Verify pulse color (< 15s yellow, < 5s red)
        Match pulseMatch = new Match(2, 1, Match.Mode.CLASSIC, 41L);
        UUID pu1 = UUID.randomUUID(), pu2 = UUID.randomUUID();
        pulseMatch.join(pu1); pulseMatch.join(pu2); pulseMatch.start();
        for (int s = 0; s < 230; s++) pulseMatch.tick(Collections.<UUID>emptySet(), -1);
        List<String> pulse10 = ExperienceService.sidebar(pulseMatch, pulseMatch.member(pu1), 2, "demo_classic");
        check(pulse10.get(2).contains("Diam. II") && pulse10.get(2).contains("\u00a7e00:10"), "event pulses yellow < 15s");
        for (int s = 0; s < 6; s++) pulseMatch.tick(Collections.<UUID>emptySet(), -1);
        List<String> pulse4 = ExperienceService.sidebar(pulseMatch, pulseMatch.member(pu1), 2, "demo_classic");
        check(pulse4.get(2).contains("Diam. II") && pulse4.get(2).contains("\u00a7c00:04"), "event pulses red < 5s");
        check(ExperienceService.eventBar(0, 180, "\u00a7b", false).contains("\u25b0\u25b0\u25b0\u25b0\u25b0\u25b0\u25b0\u25b0\u25b0\u25b0"), "eventBar 10/10 full");
        check(ExperienceService.eventBar(180, 180, "\u00a7b", false).contains("\u25b1\u25b1\u25b1\u25b1\u25b1\u25b1\u25b1\u25b1\u25b1\u25b1"), "eventBar 0/10 empty");
        // Verify title shimmer avoids dark §3 / §8 on scoreboard gray background
        for (int f = 0; f < 6; f++) {
            String t = ExperienceService.lobbyTitle(f);
            check(!t.contains("\u00a73") && !t.contains("\u00a78"), "title shimmer avoids dark §3/§8 (frame " + f + ")");
        }
        Match testClassic = new Match(2, 2, Match.Mode.CLASSIC, 2L);
        testClassic.join(p1);
        testClassic.startTest();
        List<String> testLines = ExperienceService.sidebar(testClassic, testClassic.member(p1), 2, "demo_classic", null, null, 4);
        check(testLines.stream().noneMatch(l -> l.contains("Modo prueba")), "TEST match omits full Modo prueba row");
        check(testClassic.destroy(p1, 1), "TEST bed destroy allowed");
        List<String> afterBreak = ExperienceService.sidebar(testClassic, testClassic.member(p1), 2, "demo_classic", null, null, 4);
        check(testClassic.member(p1).bedsBroken() == 1, "bedsBroken increments in TEST");
        check(afterBreak.stream().anyMatch(l -> l.contains("Camas:") && l.contains("1")), "sidebar shows Camas: 1 in TEST");
        // 14. 1.8.8 Scoreboard protocol limits: objective <= 32 chars, equal visible width across frames, every getScore entry <= 40 chars
        int titleVisibleWidth = -1;
        for (int f = 0; f < 6; f++) {
            String t = ExperienceService.lobbyTitle(f);
            check(t.length() <= 32, "1.8.8 objective title <= 32 chars (frame " + f + ", len=" + t.length() + ")");
            int vw = t.replaceAll("\u00a7.", "").length();
            if (titleVisibleWidth < 0) titleVisibleWidth = vw;
            check(vw == titleVisibleWidth, "all title frames have identical visible width (frame " + f + ": " + vw + " vs " + titleVisibleWidth + ")");
        }
        List<List<String>> allBoards = Arrays.asList(
                lobbyLines, emptyLobby, waitLines, liveClassic, testLines, afterBreak,
                blitzWarn, blitzActive, blitzRetreat, blitzIdle, fractureLines, spectator, finished);
        for (List<String> board : allBoards) {
            for (String line : board) {
                check(line.length() <= 40, "1.8.8 scoreboard entry <= 40 chars (len=" + line.length() + "): " + line);
            }
        }
        // Verify 1.8.8 Team prefix/suffix cap <= 16 chars for team tags
        for (int ti = 0; ti < 8; ti++) {
            String tn = ExperienceService.teamName(ti);
            check(tn.length() <= 16, "1.8.8 team prefix/suffix <= 16 chars: " + tn);
        }
        System.out.println("PASS ExperienceServiceTest " + assertions + " assertions");
    }
}

