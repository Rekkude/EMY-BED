package io.recodex.bedwars.platform;

import java.util.UUID;

public final class ActionBarRouterTest {
    private static int assertions = 0;

    private static void check(boolean cond, String msg) {
        if (!cond) throw new AssertionError("FAIL: " + msg);
        assertions++;
    }

    public static void main(String[] args) {
        ActionBarRouter router = new ActionBarRouter();
        UUID id = UUID.randomUUID();

        // No redundant base line when idle
        check("".equals(router.resolve(id, 1000L)), "empty when no alert active");
        check(router.nextToSend(id, 1000L) == null, "no packet sent when already clean");

        // P1 > P2 > P3 strict priority
        check(router.pushAlert(id, "Info P3", ActionBarRouter.P3_INFO, 1000L, 1500L), "P3 accepted when idle");
        check(router.pushAlert(id, "Alerta P2", ActionBarRouter.P2_ALERT, 1100L, 1500L), "P2 overrides P3");
        check(router.pushAlert(id, "Critico P1", ActionBarRouter.P1_CRITICAL, 1200L, 1500L), "P1 overrides P2");
        check(!router.pushAlert(id, "Baja P2", ActionBarRouter.P2_ALERT, 1300L, 1500L), "P2 blocked by active P1");
        check(!router.pushAlert(id, "Baja P3", ActionBarRouter.P3_INFO, 1400L, 1500L), "P3 blocked by active P1");
        check("Critico P1".equals(router.resolve(id, 1500L)), "P1 stays active");

        // Anti-spam: same alert not re-sent
        check("Critico P1".equals(router.nextToSend(id, 1500L)), "first send emits P1");
        check(router.nextToSend(id, 1600L) == null, "duplicate P1 suppressed");

        // Expiry clears cleanly once, then stays silent
        check("".equals(router.resolve(id, 3000L)), "reverts to empty after expiry");
        check("".equals(router.nextToSend(id, 3000L)), "single clear packet sent on expiry");
        check(router.nextToSend(id, 3100L) == null, "stays silent after clear");

        check(ActionBarRouter.parseChannel("CHAT") == ActionBarRouter.Channel.CHAT, "parse CHAT");
        check(ActionBarRouter.parseChannel("ACTIONBAR") == ActionBarRouter.Channel.ACTIONBAR, "parse ACTIONBAR");

        router.pushAlert(id, "Temp", ActionBarRouter.P2_ALERT, 5000L, 1800L);
        router.clearPlayer(id);
        check(!router.hasActiveAlert(id, 5100L), "clearPlayer removes alert");

        System.out.println("PASS ActionBarRouterTest " + assertions + " assertions");
    }
}
