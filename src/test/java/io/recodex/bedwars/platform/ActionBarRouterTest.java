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
        String base = ActionBarRouter.formatBaseLine("Demo", 3, 1, 4, 8);
        check(base.contains("Demo") && base.contains("Bajas:") && base.contains("Finales:"), "base line formatted");
        check(base.equals(router.resolve(id, base, 1000L)), "returns base when no alert");

        router.pushAlert(id, "Compraste Lana", 1000L, 1800L);
        check(router.hasActiveAlert(id, 1500L), "alert active at +500ms");
        check("Compraste Lana".equals(router.resolve(id, base, 1500L)), "alert overrides base");
        check(!router.hasActiveAlert(id, 2900L), "alert expired at +1900ms");
        check(base.equals(router.resolve(id, base, 2900L)), "reverts cleanly to base after expiry");

        check(ActionBarRouter.parseChannel("CHAT") == ActionBarRouter.Channel.CHAT, "parse CHAT");
        check(ActionBarRouter.parseChannel("ACTIONBAR") == ActionBarRouter.Channel.ACTIONBAR, "parse ACTIONBAR");
        check(ActionBarRouter.parseChannel(null) == ActionBarRouter.Channel.ACTIONBAR, "null defaults ACTIONBAR");

        router.pushAlert(id, "Temp", 5000L, 1800L);
        router.clearPlayer(id);
        check(!router.hasActiveAlert(id, 5100L), "clearPlayer removes alert");

        System.out.println("PASS ActionBarRouterTest " + assertions + " assertions");
    }
}
