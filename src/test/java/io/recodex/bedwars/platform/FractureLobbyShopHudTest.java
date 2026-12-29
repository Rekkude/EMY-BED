package io.recodex.bedwars.platform;

import io.recodex.bedwars.core.Match;
import java.util.*;

public final class FractureLobbyShopHudTest {
    private static int assertions = 0;

    private static void check(boolean cond, String msg) {
        if (!cond) throw new AssertionError("FAIL: " + msg);
        assertions++;
    }

    public static void main(String[] args) {
        // 1. Lobby NPC routing: blitz_casino_4t & fracture_rift_4t prioritized over demo_*
        List<ArenaRouting.Candidate> blitzList = Arrays.asList(
            new ArenaRouting.Candidate("demo_blitz", Match.Mode.BLITZ, 2, 0, 4, true),
            new ArenaRouting.Candidate("blitz_casino_4t", Match.Mode.BLITZ, 2, 0, 8, true)
        );
        check("blitz_casino_4t".equals(ArenaRouting.pickBestArenaId(Match.Mode.BLITZ, 2, blitzList)),
            "BLITZ routes to blitz_casino_4t over demo_blitz");

        List<ArenaRouting.Candidate> fractureList = Arrays.asList(
            new ArenaRouting.Candidate("demo_fracture", Match.Mode.FRACTURE, 2, 0, 4, true),
            new ArenaRouting.Candidate("fracture_rift_4t", Match.Mode.FRACTURE, 2, 0, 8, true)
        );
        check("fracture_rift_4t".equals(ArenaRouting.pickBestArenaId(Match.Mode.FRACTURE, 2, fractureList)),
            "FRACTURE routes to fracture_rift_4t over demo_fracture");

        List<ArenaRouting.Candidate> activeList = Arrays.asList(
            new ArenaRouting.Candidate("demo_fracture", Match.Mode.FRACTURE, 2, 2, 4, true),
            new ArenaRouting.Candidate("fracture_rift_4t", Match.Mode.FRACTURE, 2, 0, 8, true)
        );
        check("demo_fracture".equals(ArenaRouting.pickBestArenaId(Match.Mode.FRACTURE, 2, activeList)),
            "populated waiting room preferred over empty");

        check(ArenaRouting.arenaPriorityRank(Match.Mode.FRACTURE, "fracture_rift_4t") < ArenaRouting.arenaPriorityRank(Match.Mode.FRACTURE, "demo_fracture"),
            "fracture_rift_4t rank beats demo_fracture");
        check(ArenaRouting.arenaPriorityRank(Match.Mode.BLITZ, "blitz_casino_4t") < ArenaRouting.arenaPriorityRank(Match.Mode.BLITZ, "demo_blitz"),
            "blitz_casino_4t rank beats demo_blitz");

        // 1b. fallout_4t multi-mode NPC routing: CLASSIC & FRACTURE only (NOT BLITZ)
        Set<Match.Mode> falloutModes = ArenaRouting.defaultLobbyModes("fallout_4t", Match.Mode.CLASSIC);
        check(falloutModes.contains(Match.Mode.CLASSIC), "fallout_4t enabled in CLASSIC NPC");
        check(falloutModes.contains(Match.Mode.FRACTURE), "fallout_4t enabled in FRACTURE NPC");
        check(!falloutModes.contains(Match.Mode.BLITZ), "fallout_4t excluded from BLITZ NPC");

        ArenaRouting.Candidate falloutEmpty = new ArenaRouting.Candidate("fallout_4t", Match.Mode.CLASSIC, 2, 0, 8, true);
        check(ArenaRouting.canJoinCandidateInMode(falloutEmpty, Match.Mode.CLASSIC), "empty fallout_4t joinable from CLASSIC");
        check(ArenaRouting.canJoinCandidateInMode(falloutEmpty, Match.Mode.FRACTURE), "empty fallout_4t joinable from FRACTURE");
        check(!ArenaRouting.canJoinCandidateInMode(falloutEmpty, Match.Mode.BLITZ), "empty fallout_4t NOT joinable from BLITZ");
        check("fallout_4t".equals(ArenaRouting.pickBestArenaId(Match.Mode.CLASSIC, 2, Collections.singletonList(falloutEmpty))),
            "CLASSIC quick-join picks fallout_4t");
        check("fallout_4t".equals(ArenaRouting.pickBestArenaId(Match.Mode.FRACTURE, 2, Collections.singletonList(falloutEmpty))),
            "FRACTURE quick-join picks fallout_4t");
        check(ArenaRouting.pickBestArenaId(Match.Mode.BLITZ, 2, Collections.singletonList(falloutEmpty)) == null,
            "BLITZ quick-join NEVER picks fallout_4t");

        ArenaRouting.Candidate falloutBusyClassic = new ArenaRouting.Candidate("fallout_4t", Match.Mode.CLASSIC, 2, 2, 8, true);
        check(ArenaRouting.canJoinCandidateInMode(falloutBusyClassic, Match.Mode.CLASSIC), "busy CLASSIC fallout_4t joinable from CLASSIC");
        check(!ArenaRouting.canJoinCandidateInMode(falloutBusyClassic, Match.Mode.FRACTURE), "busy CLASSIC fallout_4t blocked from FRACTURE");
        check(!ArenaRouting.canJoinCandidateInMode(falloutBusyClassic, Match.Mode.BLITZ), "busy CLASSIC fallout_4t blocked from BLITZ");

        // 2. FRACTURE Fishing Rod (5 Gold) + 5 Cartas de Grieta (costs, cooldowns, cleanup)
        check(FractureCards.FISHING_ROD_GOLD_COST == 5, "fishing rod costs 5 Gold");
        check(FractureCards.Card.values().length == 5, "5 Cartas de Grieta");
        check(FractureCards.Card.VOID_STEP.cost == 4 && FractureCards.Card.VOID_STEP.currency == FractureCards.Currency.GOLD && FractureCards.Card.VOID_STEP.cooldownSeconds == 10, "VOID_STEP spec");
        check(FractureCards.Card.BRIDGE_EMERGENCY.cost == 6 && FractureCards.Card.BRIDGE_EMERGENCY.currency == FractureCards.Currency.GOLD && FractureCards.Card.BRIDGE_EMERGENCY.cooldownSeconds == 14, "BRIDGE_EMERGENCY spec");
        check(FractureCards.Card.GRAVITY_WAVE.cost == 1 && FractureCards.Card.GRAVITY_WAVE.currency == FractureCards.Currency.EMERALD && FractureCards.Card.GRAVITY_WAVE.cooldownSeconds == 15, "GRAVITY_WAVE spec");
        check(FractureCards.Card.AMETHYST_SHIELD.cost == 2 && FractureCards.Card.AMETHYST_SHIELD.currency == FractureCards.Currency.EMERALD && FractureCards.Card.AMETHYST_SHIELD.cooldownSeconds == 20, "AMETHYST_SHIELD spec");
        check(FractureCards.Card.FORGE_OVERLOAD.cost == 3 && FractureCards.Card.FORGE_OVERLOAD.currency == FractureCards.Currency.EMERALD && FractureCards.Card.FORGE_OVERLOAD.cooldownSeconds == 35, "FORGE_OVERLOAD spec");
        check("1 Esmeralda".equals(FractureCards.Card.GRAVITY_WAVE.costLabel()), "singular emerald label");
        check("2 Esmeraldas".equals(FractureCards.Card.AMETHYST_SHIELD.costLabel()), "plural emerald label");
        check(FractureCards.Card.fromDisplayName("\u00a7dPaso del Vac\u00edo") == FractureCards.Card.VOID_STEP, "display name parsing strips color");

        FractureCards fc = new FractureCards();
        UUID u1 = UUID.fromString("00000000-0000-0000-0000-000000000201");
        check(fc.tryUse(u1, FractureCards.Card.VOID_STEP, 1000L), "first VOID_STEP ok");
        check(!fc.tryUse(u1, FractureCards.Card.VOID_STEP, 5000L), "VOID_STEP blocked on cooldown");
        check(fc.remainingCooldownSec(u1, FractureCards.Card.VOID_STEP, 5000L) == 6, "6s remaining on cooldown");
        check(fc.tryUse(u1, FractureCards.Card.VOID_STEP, 11_000L), "VOID_STEP usable after 10s");

        fc.activateOverload("fracture_rift_4t:0", 1000L);
        check(fc.isOverloaded("fracture_rift_4t:0", 15_000L) && fc.forgeDropMultiplier("fracture_rift_4t:0", 15_000L) == 2, "forge overload active 2x");
        check(!fc.isOverloaded("fracture_rift_4t:0", 21_001L) && fc.forgeDropMultiplier("fracture_rift_4t:0", 21_001L) == 1, "forge overload expires after 20s");

        fc.trackBridgeCell("fracture_rift_4t", -10, 63, -20, 1000L);
        fc.trackBridgeCell("fracture_rift_4t", -11, 63, -20, 2000L);
        check(fc.popExpiredBridgeCells(8_999L).isEmpty(), "bridge not expired before 8s");
        check(fc.popExpiredBridgeCells(9_000L).size() == 1, "first bridge cell expires at 8s");
        check(fc.trackedBridgeCount("fracture_rift_4t") == 1, "second cell remains");
        fc.clearArena("fracture_rift_4t");
        check(fc.trackedBridgeCount("fracture_rift_4t") == 0, "clearArena wipes bridge cells");

        // 3. Frenetic FRACTURE Scoreboard lines (countdown & active event, no truncation)
        FractureEvents fe = new FractureEvents();
        fe.configureArena("fracture_rift_4t", false);
        String waitLine = fe.hudEventLine("fracture_rift_4t", 11); // 95-11 = 84s = 01:24
        check(waitLine.contains("Evento:") && waitLine.contains("01:24"), "countdown line format: " + waitLine);
        fe.advance("fracture_rift_4t", 95);
        String activeCollapse = fe.hudEventLine("fracture_rift_4t", 102); // 120-102 = 18s
        check(activeCollapse.contains("\u00a1COLAPSO!") && activeCollapse.contains("18s"), "active collapse line: " + activeCollapse);

        Match m = new Match(4, 2, Match.Mode.FRACTURE, 777L);
        m.useBedAnchors();
        UUID p1 = new UUID(2, 1), p2 = new UUID(2, 2);
        m.join(p1); m.join(p2); m.start();
        List<String> lines = ExperienceService.sidebar(m, m.member(p1), 4, "fracture_rift_4t", null, null, 8, false, activeCollapse);
        boolean hasEvent = false, hasSelf = false, hasKills = false, hasFooter = false, hasGrieta = false;
        for (String l : lines) {
            if (l.contains("\u00a1COLAPSO!") && l.contains("18s")) hasEvent = true;
            if (l.contains("(T\u00fa)")) hasSelf = true;
            if (l.contains("Bajas:") && l.contains("Fin:")) hasKills = true;
            if (l.contains("play.emy.lat")) hasFooter = true;
            if (l.contains("Grieta")) hasGrieta = true;
        }
        check(hasEvent, "sidebar has active FRACTURE event line");
        check(hasSelf, "sidebar marks viewer team with (Tú)");
        check(hasKills, "sidebar shows Bajas and Finales");
        check(hasFooter, "sidebar shows play.emy.lat footer");
        check(hasGrieta, "sidebar header uses Grieta");
        check(lines.size() <= 15, "sidebar fits 15-line Minecraft cap");

        System.out.println("PASS FractureLobbyShopHudTest " + assertions + " assertions");
    }
}
