package io.recodex.bedwars.platform;

import java.util.*;

public final class NemesisAndEpicFeedTest {
    private static int assertions = 0;

    private static void check(boolean cond, String msg) {
        if (!cond) throw new AssertionError("FAIL: " + msg);
        assertions++;
    }

    public static void main(String[] args) {
        NemesisAndEpicFeed feed = new NemesisAndEpicFeed();
        UUID a = new UUID(1, 1), b = new UUID(1, 2), c = new UUID(1, 3);
        String arena = "classic_seasons_8t";

        // 1. Rivalry activates on 2nd consecutive hostile action
        NemesisAndEpicFeed.KillOrBedOutcome o1 = feed.recordHostileAction(arena, a, "Alex", b, "Beto");
        check(!o1.rivalryCreated && !o1.revengeCompleted && feed.nemesisOf(arena, b) == null, "1st hit does not create rivalry");

        NemesisAndEpicFeed.KillOrBedOutcome o2 = feed.recordHostileAction(arena, a, "Alex", b, "Beto");
        check(o2.rivalryCreated && a.equals(feed.nemesisOf(arena, b)), "2nd consecutive hit creates rivalry");
        check(o2.victimNotice != null && o2.victimNotice.contains("RIVALIDAD") && o2.victimNotice.contains("Alex"), "victim notice formatted");

        // 2. Revenge clears rivalry and grants +15 Monedas
        NemesisAndEpicFeed.KillOrBedOutcome rev = feed.recordHostileAction(arena, b, "Beto", a, "Alex");
        check(rev.revengeCompleted && rev.coinBonus == 15L && feed.nemesisOf(arena, b) == null, "revenge clears rivalry and grants +15 coins");
        check(rev.roomBroadcast != null && rev.roomBroadcast.contains("VENGANZA"), "revenge broadcast formatted");

        // 2b. Repeat kill does NOT grant another revenge bonus
        NemesisAndEpicFeed.KillOrBedOutcome rev2 = feed.recordHostileAction(arena, b, "Beto", a, "Alex");
        check(!rev2.revengeCompleted && rev2.coinBonus == 0L, "no duplicate revenge reward");

        // 3. Clear arena wipes all rivalries and cooldowns
        feed.recordHostileAction(arena, a, "Alex", c, "Carlos");
        feed.recordHostileAction(arena, a, "Alex", c, "Carlos");
        check(a.equals(feed.nemesisOf(arena, c)), "c nemesis is a");
        feed.clearArena(arena);
        check(feed.nemesisOf(arena, c) == null, "clearArena wipes rivalries");

        // 4. Epic Feed: Clutch bed break (<= 4.0 HP) + 5s cooldown anti-spam
        check(feed.checkClutchBedBreak(arena, "Alex", "Azul", 6.0, 10_000L) == null, "6 HP is not clutch");
        String clutch = feed.checkClutchBedBreak(arena, "Alex", "Azul", 3.5, 10_000L);
        check(clutch != null && clutch.contains("AL L\u00cdMITE"), "clutch triggers at 3.5 HP");
        // Within 5s -> blocked by anti-spam cooldown
        check(feed.checkClutchBedBreak(arena, "Alex", "Verde", 2.0, 12_000L) == null, "cooldown blocks rapid spam");

        // 5. Rapid double / triple kill within 8s
        check(feed.recordRapidKill(arena, a, "Alex", 20_000L) == null, "single kill no racha");
        String dbl = feed.recordRapidKill(arena, a, "Alex", 23_000L);
        check(dbl != null && dbl.contains("doble"), "2nd kill in 3s triggers doble");
        // Triple inside cooldown blocked; after cooldown triggers
        check(feed.recordRapidKill(arena, a, "Alex", 29_000L) != null, "3rd kill in 8s after cooldown triggers triple");

        // 6. BLITZ Bankruptcy comeback
        feed.markBankruptcySurvivor("blitz_casino_4t", b);
        String com = feed.consumeBankruptcyComeback("blitz_casino_4t", b, "Beto", "Rojo", 40_000L);
        check(com != null && com.contains("REMONTADA"), "BLITZ bankruptcy comeback triggers once");
        check(feed.consumeBankruptcyComeback("blitz_casino_4t", b, "Beto", "Rojo", 50_000L) == null, "comeback consumed once");

        // 7. FRACTURE Miracle revive (<= 4s remaining)
        check(feed.checkMiracleRevive("fracture_rift_4t", "Alex", "Beto", 5_500L, 60_000L) == null, "5.5s left is not miracle");
        String mir = feed.checkMiracleRevive("fracture_rift_4t", "Alex", "Beto", 3_200L, 60_000L);
        check(mir != null && mir.contains("MILAGRO"), "3.2s left triggers miracle revive");

        System.out.println("PASS NemesisAndEpicFeedTest " + assertions + " assertions");
    }
}
