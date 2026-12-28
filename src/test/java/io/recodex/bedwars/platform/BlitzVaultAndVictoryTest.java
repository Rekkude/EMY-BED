package io.recodex.bedwars.platform;

import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

public final class BlitzVaultAndVictoryTest {
    private static int assertions = 0;

    private static void check(boolean cond, String msg) {
        if (!cond) throw new AssertionError("FAIL: " + msg);
        assertions++;
    }

    public static void main(String[] args) throws Exception {
        // 1. VictoryAnimationRegistry: 5 animations (1 free + 4 purchasable) + atomic buy + equip + persistence
        VictoryAnimationRegistry.VictoryAnimationType[] all = VictoryAnimationRegistry.VictoryAnimationType.values();
        check(all.length == 5, "exactly 5 victory animations");
        VictoryAnimationRegistry reg = new VictoryAnimationRegistry();
        UUID u = new UUID(4, 4);
        check(reg.isUnlocked(u, VictoryAnimationRegistry.VictoryAnimationType.CLASSIC_FIREWORKS), "default fireworks unlocked free");
        check(reg.active(u) == VictoryAnimationRegistry.VictoryAnimationType.CLASSIC_FIREWORKS, "default active is CLASSIC_FIREWORKS");
        check(reg.buy(u, VictoryAnimationRegistry.VictoryAnimationType.LIGHTNING_STORM, 100L) == VictoryAnimationRegistry.BuyResult.INSUFFICIENT_FUNDS, "insufficient funds blocked");
        check(!reg.isUnlocked(u, VictoryAnimationRegistry.VictoryAnimationType.LIGHTNING_STORM), "still locked after failed buy");
        check(reg.buy(u, VictoryAnimationRegistry.VictoryAnimationType.LIGHTNING_STORM, 250L) == VictoryAnimationRegistry.BuyResult.OK, "buy LIGHTNING_STORM OK");
        check(reg.active(u) == VictoryAnimationRegistry.VictoryAnimationType.LIGHTNING_STORM, "auto-equipped after buy");
        check(reg.buy(u, VictoryAnimationRegistry.VictoryAnimationType.LIGHTNING_STORM, 999L) == VictoryAnimationRegistry.BuyResult.ALREADY_OWNED, "no duplicate purchase");
        check(reg.statusLine(u, VictoryAnimationRegistry.VictoryAnimationType.LIGHTNING_STORM).contains("EQUIPADA"), "EQUIPADA status");
        check(reg.statusLine(u, VictoryAnimationRegistry.VictoryAnimationType.TEAM_CONFETTI).contains("700 Monedas"), "locked price status");

        // Persistence round-trip
        Path tmp = Files.createTempFile("emy_vic_", ".properties");
        try {
            reg.save(tmp);
            VictoryAnimationRegistry loaded = VictoryAnimationRegistry.load(tmp);
            check(loaded.isUnlocked(u, VictoryAnimationRegistry.VictoryAnimationType.LIGHTNING_STORM), "persistence keeps unlock");
            check(loaded.active(u) == VictoryAnimationRegistry.VictoryAnimationType.LIGHTNING_STORM, "persistence keeps active");
        } finally {
            Files.deleteIfExists(tmp);
        }

        // 2. VaultActivitiesRules: containment, Parkour timer + 5s cooldown, Fiebre del Oro discarded on PLAYING
        check(!VaultActivitiesRules.shouldRescueFromVault(0.5, 96.0, 5.5), "spawn inside vault safe");
        check(VaultActivitiesRules.shouldRescueFromVault(12.5, 96.0, 0.5), "r > 11 triggers rescue");
        check(VaultActivitiesRules.shouldRescueFromVault(0.5, 93.5, 0.5), "Y < 94 triggers rescue");

        VaultActivitiesRules vr = new VaultActivitiesRules();
        vr.startParkour(u, 10_000L);
        String done = vr.finishParkour(u, "Alex", 16_400L);
        check(done != null && done.contains("6.4s") && done.contains("Parkour de la B\u00f3veda"), "parkour completion formatted");
        check(vr.finishParkour(u, "Alex", 18_000L) == null, "parkour 5s cooldown prevents spam");
        check(vr.collectWaitGold(u) == 1 && vr.collectWaitGold(u) == 2, "wait gold increments");
        check(VaultActivitiesRules.formatWaitGoldActionBar(2).contains("Oro de Espera"), "wait gold actionbar");
        vr.clearPlayer(u);
        check(vr.waitGoldOf(u) == 0, "wait gold discarded cleanly on PLAYING");

        // 3. Audit: verify RecodexPlugin wires ALL cosmetics including ARROW trail & KILL_MESSAGE + Victory Animations
        Path plugin = Paths.get("src/main/java/io/recodex/bedwars/platform/RecodexPlugin.java");
        String src = new String(Files.readAllBytes(plugin), StandardCharsets.UTF_8);
        check(src.contains("cosmeticsManager.playArrowTrail("), "ARROW trail wired in live ProjectileLaunchEvent");
        check(src.contains("CosmeticsManager.formatKillMessage("), "KILL_MESSAGE wired in live defeat()");
        check(src.contains("playVictoryAnimation("), "VictoryAnimation playback wired in ENDING");
        check(src.contains("victoryTempEntities.remove("), "cancelVictoryEffects cleans temp entities");
        check(src.contains("clearVaultGold("), "Fiebre del Oro cleaned on prelobby clear/onDisable");

        System.out.println("PASS BlitzVaultAndVictoryTest " + assertions + " assertions");
    }
}
