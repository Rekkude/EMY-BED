package io.recodex.bedwars.platform;

import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;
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

        // 5. Lobby single bar (never waiting) + transition WAITING -> LOBBY
        Map<String, String> vars = new HashMap<>();
        vars.put("players", "3");
        vars.put("max", "20");
        BossBarService.BarState l1 = svc.resolveLobbyIfDirty(p2, 0L, 0.15, vars);
        check(l1 != null && l1.title.contains("EMY-BED") && !l1.title.contains("Esperando jugadores"), "lobby emits ONLY lobby bar");
        check(svc.resolveLobbyIfDirty(p2, 1000L, 0.15, vars) == null, "same lobby frame suppressed by dirty-check");
        BossBarService.BarState l2 = svc.resolveLobbyIfDirty(p2, 4100L, 0.15, vars);
        check(l2 != null && !l2.title.equals(l1.title), "lobby rotates to next frame after frame-interval-seconds");

        // 6. Invalid color/style fallback & CRITICAL pulse color
        check(BossBarService.Color.parseSafe("INVALID_COL", BossBarService.Color.GREEN) == BossBarService.Color.GREEN, "invalid color falls back safely");
        check(BossBarService.Style.parseSafe("BAD_STYLE", BossBarService.Style.SEGMENTED_6) == BossBarService.Style.SEGMENTED_6, "invalid style falls back safely");
        BossBarService.SectionConfig critCfg = new BossBarService.SectionConfig(
                true, BossBarService.Color.RED, BossBarService.Color.YELLOW, BossBarService.Style.SEGMENTED_6,
                1.0, 5000L, 4000L, "&cAlerta", Arrays.asList("&cAlerta"));
        check(critCfg.resolveColor(0L) == BossBarService.Color.RED, "pulse starts RED");
        check(critCfg.resolveColor(500L) == BossBarService.Color.YELLOW, "pulse toggles to YELLOW at 500ms");

        // 7. Global & section enabled=false disables lobby bar cleanly
        svc.setGlobalEnabled(false);
        check(svc.resolveLobbyIfDirty(p2, 8000L, 0.15, vars) == null, "global disabled suppresses bar");
        svc.setGlobalEnabled(true);
        BossBarService.SectionConfig offLobby = new BossBarService.SectionConfig(
                false, BossBarService.Color.BLUE, null, BossBarService.Style.SOLID, 1.0, 4000L, 4000L, "off", null);
        svc.setSectionConfig(BossBarService.Section.LOBBY, offLobby);
        check(svc.resolveLobbyIfDirty(p2, 9000L, 0.15, vars) == null, "section disabled suppresses lobby bar");

        // 8. clearArena & clearAll leave zero tracked state
        svc.clearArena("laberinto_claro");
        check(svc.trackedArenas() == 0, "clearArena removes arena bars");
        svc.clearAll();
        check(svc.trackedPlayers() == 0 && svc.trackedArenas() == 0, "clearAll leaves zero orphans");

        System.out.println("PASS BossBarServiceTest " + assertions + " assertions");
    }
}
