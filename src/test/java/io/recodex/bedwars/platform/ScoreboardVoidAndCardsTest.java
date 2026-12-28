package io.recodex.bedwars.platform;

import io.recodex.bedwars.core.Match;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;

public final class ScoreboardVoidAndCardsTest {
    private static int assertions = 0;

    private static void check(boolean cond, String msg) {
        if (!cond) throw new AssertionError("FAIL: " + msg);
        assertions++;
    }

    public static void main(String[] args) throws IOException {
        // 1. Bold per-mode scoreboard titles (<= 28 chars, 1.8.8 & 1.21.4 safe)
        String tf = ExperienceService.modeTitle(Match.Mode.FRACTURE);
        String tb = ExperienceService.modeTitle(Match.Mode.BLITZ);
        String tc = ExperienceService.modeTitle(Match.Mode.CLASSIC);
        check(tf.equals("\u00a7b\u00a7lBEDWARS \u00a78- \u00a7d\u00a7lFRACTURE") && tf.length() <= 28, "FRACTURE title exact <=28");
        check(tb.equals("\u00a7b\u00a7lBEDWARS \u00a78- \u00a76\u00a7lBLITZ") && tb.length() <= 28, "BLITZ title exact <=28");
        check(tc.equals("\u00a7b\u00a7lBEDWARS \u00a78- \u00a7a\u00a7lCLASSIC") && tc.length() <= 28, "CLASSIC title exact <=28");

        // 2. Line 1 = dd/MM/yy · Mapa, NO separate Mapa: line
        UUID p1 = new UUID(8, 1), p2 = new UUID(8, 2);
        Match fm = new Match(4, 2, Match.Mode.FRACTURE, 1L, true);
        fm.useBedAnchors(); fm.join(p1); fm.join(p2); fm.start();
        List<String> fLines = ExperienceService.sidebar(fm, fm.member(p1), 4, "fracture_rift_4t", null, null, 8, false, "\u00a7fEvento: \u00a7d01:20");
        check(fLines.get(0).contains("\u00a78\u00b7 \u00a77Grieta"), "FRACTURE line 1 has date · Grieta: " + fLines.get(0));
        check(fLines.stream().noneMatch(l -> l.contains("Mapa:")), "FRACTURE removes Mapa: line");
        check(fLines.stream().anyMatch(l -> l.contains("Bajas:") && l.contains("Fin:")), "FRACTURE has Bajas · Fin");

        Match bm = new Match(4, 2, Match.Mode.BLITZ, 2L);
        bm.join(p1); bm.join(p2); bm.start();
        List<String> bLines = ExperienceService.blitz2Sidebar(bm, bm.member(p1), 4, 50, "\u00a77(Neutral 20s)", new int[]{3, 2, 1, 0}, 0, false, "blitz_casino_4t");
        check(bLines.get(0).contains("\u00a78\u00b7 \u00a77Casino"), "BLITZ line 1 has date · Casino: " + bLines.get(0));
        check(bLines.stream().noneMatch(l -> l.contains("Mapa:")), "BLITZ removes Mapa: line");

        // 3. Synchronized FRACTURE event colors (Scoreboard + BossBar)
        check(FractureEvents.bossBarColor(FractureEvents.EventType.RIFT_COLLAPSE) == BossBarService.Color.RED, "collapse RED");
        check(FractureEvents.bossBarColor(FractureEvents.EventType.SHARD_RAIN) == BossBarService.Color.PURPLE, "shard rain PURPLE");
        check(FractureEvents.bossBarColor(FractureEvents.EventType.VOID_PULSE) == BossBarService.Color.BLUE, "void pulse BLUE");
        check(FractureEvents.bossBarText(FractureEvents.EventType.RIFT_COLLAPSE, 18).contains("COLAPSO DE PUENTES") && FractureEvents.bossBarText(FractureEvents.EventType.RIFT_COLLAPSE, 18).contains("18s"), "collapse bar text");
        check(FractureEvents.warnBossBarText(FractureEvents.EventType.SHARD_RAIN, 10).contains("10s"), "warn bar text");

        // 4. VoidGuard: safe void-y, rescue in WAITING/SPECTATOR, anti-double-death
        check(VoidGuard.safeVoidY(46) == 38, "safeVoidY(46) = 38");
        check(VoidGuard.safeVoidY(5) == 0, "safeVoidY clamped >= 0");
        check(VoidGuard.shouldRescueWaiting(86, 95, 38), "waiting rescued below prelobby-8");
        check(!VoidGuard.shouldRescueWaiting(92, 95, 38), "waiting safe inside prelobby");
        check(VoidGuard.shouldRescueSpectator(37, 38), "spectator rescued below void-y");
        check(VoidGuard.isVoidFall(38, 38), "void fall triggered at y<=38");
        VoidGuard vg = new VoidGuard();
        check(vg.tryTriggerVoidDeath(p1, 100L), "first void death tick allowed");
        check(!vg.tryTriggerVoidDeath(p1, 100L), "duplicate void death same tick blocked");
        check(vg.tryTriggerVoidDeath(p1, 101L), "next tick allowed");

        // 5. PassiveRiftCards: buy, equip, persist, revive timings (10s base / 6s medic)
        PassiveRiftCards deck = new PassiveRiftCards();
        check(deck.isUnlocked(p1, PassiveRiftCards.Card.SUPPLY_FAST), "SUPPLY_FAST free");
        check(deck.isUnlocked(p1, PassiveRiftCards.Card.VOID_FEET), "VOID_FEET free");
        check(!deck.isUnlocked(p1, PassiveRiftCards.Card.RIFT_MEDIC), "RIFT_MEDIC locked initially");
        check(deck.reviveSecondsFor(p1) == 10 && deck.reviveTicksFor(p1) == 200, "base revive 10s (200 ticks)");
        check(deck.buy(p1, PassiveRiftCards.Card.RIFT_MEDIC, 500L) == PassiveRiftCards.BuyResult.INSUFFICIENT_FUNDS, "cannot buy medic with 500");
        check(deck.buy(p1, PassiveRiftCards.Card.RIFT_MEDIC, 600L) == PassiveRiftCards.BuyResult.OK, "buy medic with 600");
        check(deck.reviveSecondsFor(p1) == 6 && deck.reviveTicksFor(p1) == 120, "medic revive 6s (120 ticks)");
        check(deck.buy(p1, PassiveRiftCards.Card.RESONANT_FORGE, 800L) == PassiveRiftCards.BuyResult.OK, "buy resonant forge");
        check(deck.buy(p1, PassiveRiftCards.Card.LIGHT_STEP, 1000L) == PassiveRiftCards.BuyResult.OK, "buy light step");
        check(deck.respawnSpeedTicks(p1) == 80, "LIGHT_STEP grants 4s speed (80 ticks)");
        check(deck.equip(p1, PassiveRiftCards.Card.VOID_FEET) && deck.fallDamageMultiplier(p1) == 0.70, "VOID_FEET -30% fall damage");

        Path tmp = Files.createTempFile("emy-rift-cards-", ".properties");
        try {
            deck.save(tmp);
            PassiveRiftCards loaded = PassiveRiftCards.load(tmp);
            check(loaded.isUnlocked(p1, PassiveRiftCards.Card.RIFT_MEDIC), "medic unlock persisted");
            check(loaded.activeCard(p1) == PassiveRiftCards.Card.VOID_FEET, "active card persisted");
        } finally {
            Files.deleteIfExists(tmp);
        }

        // 6. FRACTURE El Último Aliento: 25s bleed-out, pauses while reviving, 10s normal / 6s medic
        Match lb = new Match(2, 2, Match.Mode.FRACTURE, 77L, true);
        lb.useBedAnchors();
        UUID a0 = new UUID(7, 1), b0 = new UUID(7, 2), a1 = new UUID(7, 3), b1 = new UUID(7, 4);
        lb.join(a0); lb.join(b0); lb.join(a1); lb.join(b1); lb.start();
        lb.destroy(b0, 0);
        check(lb.defeat(a0, b0, 100, true, false) == Match.Defeat.DOWNED, "a0 downed");
        check(lb.downUntil(a0) == 600, "25s bleed-out = 100 + 500 ticks");
        // Start medic revive (6s = 120 ticks) at tick 550 (only 50 ticks left!)
        check(lb.beginRescue(a1, a0, 550, Match.FRACTURE_MEDIC_RESCUE_TICKS), "medic starts revive with 50 ticks left (paused)");
        lb.expireDowned(605); // past original deadline!
        check(lb.member(a0).alive() && lb.member(a0).downed(), "bleed-out paused while reviving");
        check(!lb.completeRescue(a0, 669), "medic not done at 119 ticks");
        check(lb.completeRescue(a0, 670), "medic completes at exact 120 ticks (6s)");
        check(lb.member(a0).active(), "a0 revived and active");

        System.out.println("PASS ScoreboardVoidAndCardsTest " + assertions + " assertions");
    }
}
