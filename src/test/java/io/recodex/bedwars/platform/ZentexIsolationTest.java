package io.recodex.bedwars.platform;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

public final class ZentexIsolationTest {
    private static int assertions = 0;

    private static void check(boolean cond, String msg) {
        assertions++;
        if (!cond) throw new AssertionError("ZentexIsolationTest FAILED: " + msg);
    }

    public static void main(String[] args) {
        // 1. Opt-in passive mode (standalone-lobby: false) protects Lobby & Survival
        check(!ZentexIsolation.shouldHandleLobbyJoin(false, false), "passive join ignored outside BedWars");
        check(ZentexIsolation.shouldHandleLobbyJoin(false, true), "active reconnect still handled in passive mode");
        check(ZentexIsolation.shouldHandleLobbyJoin(true, false), "standalone lobby handles join normally");

        check(!ZentexIsolation.shouldHandlePlayerEvent(false, false, false, false), "Survival/Lobby player event untouched");
        check(ZentexIsolation.shouldHandlePlayerEvent(false, true, false, false), "active BedWars session handled");
        check(ZentexIsolation.shouldHandlePlayerEvent(false, false, true, false), "arena world event handled");
        check(ZentexIsolation.shouldHandlePlayerEvent(false, false, false, true), "studio editor handled");
        check(ZentexIsolation.shouldHandlePlayerEvent(true, false, false, false), "standalone lobby handles non-arena event");

        // 2. World classification
        Set<String> arenaWorlds = new HashSet<>(Arrays.asList("rx_backrooms_4t", "rx_laberinto_claro"));
        check(ZentexIsolation.isBedWarsWorld("rx_backrooms_4t", arenaWorlds, Collections.<String>emptyList()), "registered arena world recognized");
        check(ZentexIsolation.isBedWarsWorld("rx_future_map", arenaWorlds, Collections.<String>emptyList()), "rx_* prefix recognized");
        check(!ZentexIsolation.isBedWarsWorld("world", arenaWorlds, Collections.<String>emptyList()), "main lobby/survival world ignored");
        check(!ZentexIsolation.isBedWarsWorld("survival_nether", arenaWorlds, Collections.<String>emptyList()), "survival_nether ignored");
        check(ZentexIsolation.isBedWarsWorld("bw_hub", arenaWorlds, Collections.singletonList("bw_hub")), "explicit allowed-worlds entry recognized");

        // 3. Exiting BedWars toward Survival/Main Lobby triggers clean session leave
        check(ZentexIsolation.shouldExitSessionOnWorldChange(true, false), "leaving BedWars to Survival exits session");
        check(!ZentexIsolation.shouldExitSessionOnWorldChange(true, true), "moving within BedWars worlds keeps session");
        check(!ZentexIsolation.shouldExitSessionOnWorldChange(false, false), "non-BedWars player world change ignored");

        // 4. Low-RAM unload-idle-arenas policy
        check(ZentexIsolation.shouldUnloadIdleArena(true, 0, false, true), "empty loaded arena unloads when enabled");
        check(!ZentexIsolation.shouldUnloadIdleArena(false, 0, false, true), "does not unload when disabled");
        check(!ZentexIsolation.shouldUnloadIdleArena(true, 2, false, true), "does not unload with active players");
        check(!ZentexIsolation.shouldUnloadIdleArena(true, 0, true, true), "does not unload while resetting");

        // 5. Anti-spam 250 ms rate limiter & cleanup
        ZentexIsolation.ActionRateLimiter rl = new ZentexIsolation.ActionRateLimiter(250L);
        UUID p = UUID.randomUUID();
        check(rl.allow(p, "shop", 1000L), "first shop click allowed");
        check(!rl.allow(p, "shop", 1100L), "rapid duplicate shop click blocked within 250ms");
        check(rl.allow(p, "vote", 1100L), "independent action allowed");
        check(rl.allow(p, "shop", 1250L), "shop click allowed after 250ms");
        rl.clearPlayer(p);
        check(rl.trackedPlayers() == 0, "clearPlayer removes rate-limit state");

        System.out.println("PASS ZentexIsolationTest " + assertions + " assertions");
    }
}
