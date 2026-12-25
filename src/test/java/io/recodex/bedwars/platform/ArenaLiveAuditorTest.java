package io.recodex.bedwars.platform;

public final class ArenaLiveAuditorTest {
    private static int assertions = 0;

    private static void check(boolean cond, String msg) {
        if (!cond) throw new AssertionError("FAIL: " + msg);
        assertions++;
    }

    public static void main(String[] args) {
        // 1. Clean arena -> LISTO
        ArenaLiveAuditor.Report clean = new ArenaLiveAuditor.Report();
        ArenaLiveAuditor.checkCenter(clean, true, 0, 64, 0);
        ArenaLiveAuditor.checkSpawn(clean, 0, 10, 65, 10, true, "AIR", "AIR");
        ArenaLiveAuditor.checkBed(clean, 0, 12, 65, 10, "RED_BED", true);
        ArenaLiveAuditor.checkChestEmpty(clean, 11, 65, 10, 0);
        check(clean.overall() == ArenaLiveAuditor.Status.LISTO, "clean arena is LISTO");
        check(!clean.hasBlockers(), "clean arena has no blockers");

        // 2. Non-empty chest -> AVISO (not blocker)
        ArenaLiveAuditor.Report warn = new ArenaLiveAuditor.Report();
        ArenaLiveAuditor.checkChestEmpty(warn, 11, 65, 10, 3);
        check(warn.overall() == ArenaLiveAuditor.Status.AVISO, "non-empty chest is AVISO");
        check(!warn.hasBlockers(), "AVISO is not a blocker");

        // 3. Obstructed spawn & invalid bed -> BLOQUEANTE with coords + material
        ArenaLiveAuditor.Report bad = new ArenaLiveAuditor.Report();
        ArenaLiveAuditor.checkSpawn(bad, 1, 20, 65, 20, true, "STONE", "AIR");
        ArenaLiveAuditor.checkBed(bad, 1, 22, 65, 20, "DIRT", true);
        check(bad.overall() == ArenaLiveAuditor.Status.BLOQUEANTE, "obstructed spawn/bed is BLOQUEANTE");
        check(bad.hasBlockers(), "hasBlockers is true");
        check(bad.findings.get(0).format().contains("(20,66,20)") && bad.findings.get(0).format().contains("STONE"), "includes coords and material");

        // 4. Prelobby & NPC checks
        ArenaLiveAuditor.Report preBad = new ArenaLiveAuditor.Report();
        ArenaLiveAuditor.checkPrelobby(preBad, true, false, 0, 120, 0);
        check(preBad.hasBlockers(), "non-solid prelobby is BLOQUEANTE");
        ArenaLiveAuditor.Report npcs = new ArenaLiveAuditor.Report();
        ArenaLiveAuditor.checkNpcs(npcs, true, false, false, false);
        check(npcs.overall() == ArenaLiveAuditor.Status.AVISO && npcs.findings.size() == 3, "missing shop/upgrades/bank emit 3 AVISOs");

        System.out.println("PASS ArenaLiveAuditorTest " + assertions + " assertions");
    }
}
