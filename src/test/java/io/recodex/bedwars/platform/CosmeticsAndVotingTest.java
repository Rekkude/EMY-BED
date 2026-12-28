package io.recodex.bedwars.platform;

import io.recodex.bedwars.platform.shop.PrelobbyState;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;

public final class CosmeticsAndVotingTest {
    private static int assertions = 0;

    private static void check(boolean cond, String msg) {
        if (!cond) throw new AssertionError("FAIL: " + msg);
        assertions++;
    }

    public static void main(String[] args) throws IOException {
        UUID u1 = UUID.fromString("00000000-0000-0000-0000-000000000101");
        UUID u2 = UUID.fromString("00000000-0000-0000-0000-000000000102");
        UUID u3 = UUID.fromString("00000000-0000-0000-0000-000000000103");

        // 1. Balloon skins & bed break effects catalogs
        check(CosmeticsRules.BalloonSkin.values().length == 4, "4 balloon skins defined");
        check("Ficha All-In".equals(CosmeticsRules.BalloonSkin.CASINO_CHIP.label), "Ficha All-In label");
        check("Cristal de Amatista".equals(CosmeticsRules.BalloonSkin.AMETHYST_CRYSTAL.label), "Cristal de Amatista label");
        check(CosmeticsRules.BedBreakEffect.values().length == 4, "4 bed break effects defined");
        check("Explosi\u00f3n de Amatista".equals(CosmeticsRules.BedBreakEffect.AMETHYST_BURST.label), "Explosión de Amatista label");

        // 2. Coin purchase, insufficient funds, equip & disk persistence
        CosmeticsRules.ProfileStore store = new CosmeticsRules.ProfileStore();
        check(store.isBalloonUnlocked(u1, CosmeticsRules.BalloonSkin.CLASSIC), "CLASSIC free");
        check(store.isBedBreakUnlocked(u1, CosmeticsRules.BedBreakEffect.NONE), "NONE free");
        check(store.buyBalloon(u1, CosmeticsRules.BalloonSkin.CASINO_CHIP) == CosmeticsRules.PurchaseResult.INSUFFICIENT_FUNDS, "cannot buy without coins");
        check(!store.equipBalloon(u1, CosmeticsRules.BalloonSkin.CASINO_CHIP), "cannot equip locked balloon");

        store.addCoins(u1, 3000L);
        check(store.buyBalloon(u1, CosmeticsRules.BalloonSkin.CASINO_CHIP) == CosmeticsRules.PurchaseResult.OK, "buy CASINO_CHIP ok");
        check(store.balance(u1) == 1800L, "balance deducted 1200");
        check(store.activeBalloon(u1) == CosmeticsRules.BalloonSkin.CASINO_CHIP, "CASINO_CHIP auto-equipped");
        check(store.buyBalloon(u1, CosmeticsRules.BalloonSkin.CASINO_CHIP) == CosmeticsRules.PurchaseResult.ALREADY_OWNED, "duplicate purchase rejected");

        check(store.buyBedBreak(u1, CosmeticsRules.BedBreakEffect.AMETHYST_BURST) == CosmeticsRules.PurchaseResult.OK, "buy AMETHYST_BURST ok");
        check(store.balance(u1) == 500L, "balance deducted 1300");
        check(store.activeBedBreak(u1) == CosmeticsRules.BedBreakEffect.AMETHYST_BURST, "AMETHYST_BURST auto-equipped");

        Path tmp = Files.createTempFile("emy-cosmetics-test-", ".properties");
        try {
            store.save(tmp);
            CosmeticsRules.ProfileStore loaded = CosmeticsRules.ProfileStore.load(tmp);
            check(loaded.balance(u1) == 500L, "coins persisted");
            check(loaded.activeBalloon(u1) == CosmeticsRules.BalloonSkin.CASINO_CHIP, "balloon selection persisted");
            check(loaded.activeBedBreak(u1) == CosmeticsRules.BedBreakEffect.AMETHYST_BURST, "bed break selection persisted");
            check(loaded.isBalloonUnlocked(u1, CosmeticsRules.BalloonSkin.CASINO_CHIP), "balloon unlock persisted");
            check(loaded.isBedBreakUnlocked(u1, CosmeticsRules.BedBreakEffect.AMETHYST_BURST), "bed break unlock persisted");
            check(loaded.equipBalloon(u1, CosmeticsRules.BalloonSkin.CLASSIC), "switch back to free CLASSIC");
        } finally {
            Files.deleteIfExists(tmp);
        }

        // 3. Deterministic prelobby voting: Horario + Modificador (Normal / Doble Generador / Eventos Rápidos)
        PrelobbyState pre = new PrelobbyState(4, 2);
        check(pre.winningModifier() == PrelobbyState.GameModifier.NORMAL, "default modifier NORMAL");
        check(pre.voteModifier(u1, PrelobbyState.GameModifier.DOUBLE_GEN, 15) == PrelobbyState.VoteResult.OK, "u1 votes DOUBLE_GEN");
        check(pre.voteModifier(u2, PrelobbyState.GameModifier.FAST_EVENTS, 15) == PrelobbyState.VoteResult.OK, "u2 votes FAST_EVENTS");
        check(pre.winningModifier() == PrelobbyState.GameModifier.DOUBLE_GEN, "tie DOUBLE_GEN vs FAST_EVENTS breaks deterministically to DOUBLE_GEN");

        check(pre.voteModifier(u3, PrelobbyState.GameModifier.FAST_EVENTS, 10) == PrelobbyState.VoteResult.OK, "u3 votes FAST_EVENTS");
        check(pre.winningModifier() == PrelobbyState.GameModifier.FAST_EVENTS, "FAST_EVENTS wins 2-1");
        check(pre.voteModifier(u1, PrelobbyState.GameModifier.NORMAL, 2) == PrelobbyState.VoteResult.LOCKED, "locked within last 3s");

        // Tie with NORMAL breaks to NORMAL
        pre.removePlayer(u3);
        check(pre.voteModifier(u3, PrelobbyState.GameModifier.NORMAL, 10) == PrelobbyState.VoteResult.OK, "u3 votes NORMAL");
        check(pre.winningModifier() == PrelobbyState.GameModifier.NORMAL, "3-way tie breaks deterministically to NORMAL");

        String sum = PrelobbyState.summaryLineWithModifier(PrelobbyState.VisualAtmosphere.SUNSET, PrelobbyState.GameModifier.DOUBLE_GEN);
        check(sum.contains("Atardecer") && sum.contains("Doble Generador"), "summary contains Horario and Modificador");

        pre.clearAll();
        check(pre.countModifier(PrelobbyState.GameModifier.DOUBLE_GEN) == 0, "clearAll resets modifiers");

        System.out.println("PASS CosmeticsAndVotingTest " + assertions + " assertions");
    }
}
