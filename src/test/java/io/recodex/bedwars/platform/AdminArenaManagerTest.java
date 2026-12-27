package io.recodex.bedwars.platform;

import io.recodex.bedwars.core.Match;

public final class AdminArenaManagerTest {
    private static int assertions = 0;
    private static void check(boolean ok, String msg) {
        assertions++;
        if (!ok) throw new AssertionError("FAIL: " + msg);
    }

    public static void main(String[] args) {
        check("ON".equals(AdminArenaManager.stateLabel(true, false)), "state ON");
        check("OFF".equals(AdminArenaManager.stateLabel(false, false)), "state OFF");
        check("DRAIN".equals(AdminArenaManager.stateLabel(true, true)), "state DRAIN");

        check("SOLO".equals(AdminArenaManager.categoryOf(1)), "cat 1");
        check("DUOS".equals(AdminArenaManager.categoryOf(2)), "cat 2");
        check("SQUADS".equals(AdminArenaManager.categoryOf(4)), "cat 4");
        check(AdminArenaManager.capacityFor("SOLO") == 1, "cap SOLO");
        check(AdminArenaManager.capacityFor("duos") == 2, "cap duos");
        check(AdminArenaManager.capacityFor("SQUADS") == 4, "cap SQUADS");
        check(AdminArenaManager.capacityFor("invalid") == -1, "cap invalid");

        check(AdminArenaManager.nextCapacity(1) == 2, "nextCap 1->2");
        check(AdminArenaManager.nextCapacity(2) == 4, "nextCap 2->4");
        check(AdminArenaManager.nextCapacity(4) == 1, "nextCap 4->1");

        check(AdminArenaManager.parseMode("classic") == Match.Mode.CLASSIC, "parse classic");
        check(AdminArenaManager.parseMode("BLITZ") == Match.Mode.BLITZ, "parse BLITZ");
        check(AdminArenaManager.parseMode("fracture") == Match.Mode.FRACTURE, "parse fracture");
        check(AdminArenaManager.parseMode("unknown") == null, "parse unknown");

        check(AdminArenaManager.nextMode(Match.Mode.CLASSIC) == Match.Mode.BLITZ, "mode C->B");
        check(AdminArenaManager.nextMode(Match.Mode.BLITZ) == Match.Mode.FRACTURE, "mode B->F");
        check(AdminArenaManager.nextMode(Match.Mode.FRACTURE) == Match.Mode.CLASSIC, "mode F->C");

        AdminArenaManager mgr = new AdminArenaManager();
        check(!mgr.requestDelete("console", "demo", 1000L), "first delete asks confirm");
        check(mgr.confirmDelete("console", "demo", 5000L), "confirm within 15s succeeds");
        check(!mgr.requestDelete("console", "demo", 1000L), "expired/cleared delete asks again");
        check(!mgr.confirmDelete("console", "demo", 20_000L), "confirm after 15s fails");

        System.out.println("PASS AdminArenaManagerTest " + assertions + " assertions");
    }
}
