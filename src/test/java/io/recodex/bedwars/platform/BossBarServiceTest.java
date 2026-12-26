package io.recodex.bedwars.platform;

import java.util.UUID;

public final class BossBarServiceTest {
    private static int assertions = 0;

    private static void check(boolean cond, String msg) {
        assertions++;
        if (!cond) throw new AssertionError("BossBarServiceTest FAILED: " + msg);
    }

    public static void main(String[] args) {
        BossBarService svc = new BossBarService();
        UUID p1 = UUID.randomUUID();
        UUID p2 = UUID.randomUUID();

        // 1. BASE bar emitted once, then suppressed by strict dirty-checking
        svc.setArenaBase("laberinto_claro", "§bSiguiente evento §7• §f03:00", 0.5,
                BossBarService.Color.BLUE, BossBarService.Style.SOLID, BossBarService.Priority.BASE);
        BossBarService.BarState s1 = svc.resolveIfDirty(p1, "laberinto_claro", 1000L);
        check(s1 != null && s1.priority == BossBarService.Priority.BASE, "initial BASE emitted");
        BossBarService.BarState dup = svc.resolveIfDirty(p1, "laberinto_claro", 1100L);
        check(dup == null, "identical BASE suppressed by dirty-check");

        // 2. CRITICAL alert interrupts BASE, lower EVENT does not override CRITICAL
        svc.pushArenaAlert("laberinto_claro", "§c¡TU CAMA FUE DESTRUIDA!", 1.0,
                BossBarService.Color.RED, BossBarService.Style.SEGMENTED_6, BossBarService.Priority.CRITICAL, 2000L, 5000L);
        svc.pushArenaAlert("laberinto_claro", "§eEvento menor", 0.8,
                BossBarService.Color.YELLOW, BossBarService.Style.SEGMENTED_10, BossBarService.Priority.EVENT, 2500L, 4000L);
        BossBarService.BarState crit = svc.resolveIfDirty(p1, "laberinto_claro", 2600L);
        check(crit != null && crit.priority == BossBarService.Priority.CRITICAL && crit.color == BossBarService.Color.RED && crit.style == BossBarService.Style.SEGMENTED_6, "CRITICAL wins over EVENT and BASE");

        // 3. After CRITICAL TTL expires, BASE bar is automatically restored (never stuck!)
        BossBarService.BarState restored = svc.resolveIfDirty(p1, "laberinto_claro", 7200L);
        check(restored != null && restored.priority == BossBarService.Priority.BASE && restored.color == BossBarService.Color.BLUE, "BASE restored cleanly after CRITICAL expiry");

        // 4. Player override wins over arena BASE & cleans cleanly on removePlayer
        svc.setPlayerAlert(p2, "§aWAITING · 2/8", 0.25,
                BossBarService.Color.GREEN, BossBarService.Style.SOLID, BossBarService.Priority.START, 8000L, 0L);
        BossBarService.BarState start = svc.resolveIfDirty(p2, "laberinto_claro", 8100L);
        check(start != null && start.color == BossBarService.Color.GREEN, "player START override delivered");
        svc.removePlayer(p2);
        check(!svc.hadPrevious(p2) && svc.trackedPlayers() == 1, "removePlayer cleans override and lastSent");

        // 5. clearArena & clearAll leave zero tracked state
        svc.clearArena("laberinto_claro");
        check(svc.trackedArenas() == 0, "clearArena removes arena bars");
        svc.clearAll();
        check(svc.trackedPlayers() == 0 && svc.trackedArenas() == 0, "clearAll leaves zero orphans");

        System.out.println("PASS BossBarServiceTest " + assertions + " assertions");
    }
}
