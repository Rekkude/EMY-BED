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

        for(int teams:new int[]{2,4,8}){
            Match match=new Match(teams,2,Match.Mode.CLASSIC,1L);
            for(int i=0;i<teams*2;i++)match.join(UUID.randomUUID());
            Match.Member viewer=match.members().iterator().next();
            List<String> publicLines=ExperienceService.classicSidebar(match,viewer,teams);
            check(publicLines.size()<=15,"client row limit");
            check(publicLines.size()==teams+5,"all public teams are present");
            for(String line:publicLines)check(!line.contains("Creditos")&&!line.contains("Defensa"),"no enemy private data");
        }
        System.out.println("PASS ExperienceServiceTest " + assertions + " assertions");
    }
}

