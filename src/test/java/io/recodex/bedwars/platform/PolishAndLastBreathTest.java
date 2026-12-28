package io.recodex.bedwars.platform;

import io.recodex.bedwars.core.Match;
import java.util.*;

public final class PolishAndLastBreathTest {
    private static int assertions = 0;

    private static void check(boolean cond, String msg) {
        if (!cond) throw new AssertionError("FAIL: " + msg);
        assertions++;
    }

    public static void main(String[] args) {
        // 1. Upgraded BLITZ scoreboard (3 dots ●●●/●●○/●○○, debt alert, compact Bajas/Finales, play.emy.lat)
        Match bm = new Match(4, 2, Match.Mode.BLITZ, 111L);
        UUID b1 = new UUID(5, 1), b2 = new UUID(5, 2), b3 = new UUID(5, 3);
        bm.join(b1); bm.join(b2); bm.join(b3);
        bm.start();
        List<String> linesOk = ExperienceService.blitz2Sidebar(bm, bm.member(b1), 4, 90, "-1/4s", new int[]{3, 2, 1, 0}, 1, false, "blitz_casino_4t");
        check(linesOk.get(0).contains("Casino"), "BLITZ line 1 shows Casino");
        check(linesOk.stream().anyMatch(l -> l.contains("\u00a7a\u25cf\u25cf\u25cf")), "shows 3/3 dots bed charge");
        check(linesOk.stream().anyMatch(l -> l.contains("\u00a7e\u25cf\u25cf\u00a77\u25cb")), "shows 2/3 dots bed charge");
        check(linesOk.stream().anyMatch(l -> l.contains("\u00a7c\u25cf\u00a77\u25cb\u25cb")), "shows 1/3 dots bed charge");
        check(linesOk.stream().anyMatch(l -> l.contains("(T\u00fa)")), "shows (Tú) marker");
        check(linesOk.stream().anyMatch(l -> l.contains("Bajas:") && l.contains("Fin:")), "shows Bajas and Fin:");
        check(linesOk.stream().anyMatch(l -> l.contains("play.emy.lat")), "shows play.emy.lat footer");
        check(linesOk.size() <= 15, "fits 15-line cap");

        // Debt warning highlighted when Oro == 0 / QUIEBRA
        bm.spend(b1, bm.member(b1).credits());
        List<String> linesDebt = ExperienceService.blitz2Sidebar(bm, bm.member(b1), 4, 90, "\u00a74[QUIEBRA]", new int[]{3, 2, 1, 0}, 0, false, "blitz_casino_4t");
        check(linesDebt.stream().anyMatch(l -> l.contains("\u26a0")), "highlights debt icon when bankrupt/risk");

        // 2. FRACTURE bed-anchored messages contain ZERO "Nexo" / "Beacon" references
        FractureEvents fe = new FractureEvents();
        fe.configureArena("fracture_rift_4t", false);
        String evWait = fe.hudEventLine("fracture_rift_4t", 15);
        fe.advance("fracture_rift_4t", 95);
        String evAct = fe.hudEventLine("fracture_rift_4t", 102);
        check(!evWait.toLowerCase(Locale.ROOT).contains("nexo") && !evWait.toLowerCase(Locale.ROOT).contains("beacon"), "FRACTURE wait line clean");
        check(!evAct.toLowerCase(Locale.ROOT).contains("nexo") && !evAct.toLowerCase(Locale.ROOT).contains("beacon"), "FRACTURE active line clean");

        // 3. FRACTURE "El Último Aliento" full lifecycle
        Match fm = new Match(2, 2, Match.Mode.FRACTURE, 222L, true);
        fm.useBedAnchors();
        UUID t0a = new UUID(6, 1), t1a = new UUID(6, 2), t0b = new UUID(6, 3), t1b = new UUID(6, 4);
        fm.join(t0a); fm.join(t1a); fm.join(t0b); fm.join(t1b);
        fm.start();
        check(fm.lastBreathEnabled(), "FRACTURE accepts lastBreath flag");
        check(fm.downedDurationTicks() == Match.FRACTURE_DOWNED_TICKS && Match.FRACTURE_DOWNED_TICKS == 500, "25s bleed-out in FRACTURE");
        check(Match.LAST_BREATH_REVIVE_HEALTH == 2.0, "revive health is 2.0 HP (1 heart)");
        check(Match.LAST_BREATH_REVIVE_FOOD == 2, "revive foodLevel is 2 (1 drumstick)");
        check(Match.LAST_BREATH_SLOW_SECONDS == 60, "revive slowness is 60s");
        check(Match.LAST_BREATH_REVIVED_MSG.contains("El \u00daltimo Aliento"), "revive message clear");

        // While bed is still alive -> normal respawn (NOT downed)
        check(fm.defeat(t0a, t1a, 10, true, false) == Match.Defeat.RESPAWN, "bed alive -> normal respawn");

        // Destroy bed -> teammate alive & active -> DOWNED
        check(fm.destroy(t1a, 0), "team 0 bed destroyed");
        check(fm.defeat(t0a, t1a, 100, true, false) == Match.Defeat.DOWNED, "no bed + teammate alive -> DOWNED");
        check(fm.member(t0a).downed() && fm.member(t0a).alive(), "t0a is downed but still alive");
        check(fm.downUntil(t0a) == 600, "downUntil = 100 + 500 ticks (25s)");

        // Teammate revives (200 ticks = 10s normal)
        check(fm.beginRescue(t0b, t0a, 120), "teammate begins rescue");
        check(fm.rescueAt(t0a) == 320, "rescue completes at +200 ticks (10s)");
        check(!fm.completeRescue(t0a, 319), "no early revive");
        check(fm.completeRescue(t0a, 320), "revive completes at exact 10s");
        check(!fm.member(t0a).downed() && fm.member(t0a).active(), "t0a active after revive");

        // Solo/no alive teammate -> immediate ELIMINATED
        check(fm.defeat(t0b, t1a, 200, true, false) == Match.Defeat.DOWNED, "t0b downed while t0a active");
        check(fm.defeat(t0a, t1a, 205, true, false) == Match.Defeat.ELIMINATED, "t0a eliminated immediately (rescue already used & t0b downed)");

        // Bleed-out timeout -> ELIMINATED
        Match exp = new Match(2, 2, Match.Mode.FRACTURE, 333L, true);
        exp.useBedAnchors();
        exp.join(t0a); exp.join(t1a); exp.join(t0b); exp.join(t1b); exp.start();
        exp.destroy(t1a, 0);
        check(exp.defeat(t0a, t1a, 50, true, false) == Match.Defeat.DOWNED, "exp downed");
        exp.expireDowned(549);
        check(exp.member(t0a).alive() && exp.member(t0a).downed(), "still downed at 499 ticks");
        exp.expireDowned(550);
        check(!exp.member(t0a).alive(), "eliminated at exact 500 ticks (25s)");

        // Finisher hit -> immediate ELIMINATED
        Match fin = new Match(2, 2, Match.Mode.FRACTURE, 444L, true);
        fin.useBedAnchors();
        fin.join(t0a); fin.join(t1a); fin.join(t0b); fin.join(t1b); fin.start();
        fin.destroy(t1a, 0);
        check(fin.defeat(t0a, t1a, 50, true, false) == Match.Defeat.DOWNED, "fin downed");
        check(fin.defeat(t0a, t1a, 60, true, false) == Match.Defeat.ELIMINATED, "finisher kills downed");

        // Void death (terminal=true) -> immediate ELIMINATED (never downed in void)
        Match vd = new Match(2, 2, Match.Mode.FRACTURE, 555L, true);
        vd.useBedAnchors();
        vd.join(t0a); vd.join(t1a); vd.join(t0b); vd.join(t1b); vd.start();
        vd.destroy(t1a, 0);
        check(vd.defeat(t0a, null, 50, true, true) == Match.Defeat.ELIMINATED, "void without bed is direct elimination");

        System.out.println("PASS PolishAndLastBreathTest " + assertions + " assertions");
    }
}
