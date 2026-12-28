package io.recodex.bedwars.platform;

import io.recodex.bedwars.core.Match;
import java.io.IOException;
import java.nio.file.*;
import java.util.*;

public final class BlitzBankruptcyAndChestsTest {
    private static int assertions = 0;

    private static void check(boolean cond, String msg) {
        if (!cond) throw new AssertionError("FAIL: " + msg);
        assertions++;
    }

    public static void main(String[] args) throws IOException {
        // 1. BLITZ Scoreboard 3 dots (●●●, ●●○, ●○○, ✘)
        Match bm = new Match(4, 2, Match.Mode.BLITZ, 123L);
        UUID p0 = new UUID(4, 1), p1 = new UUID(4, 2), p2 = new UUID(4, 3), p3 = new UUID(4, 4);
        bm.join(p0); bm.join(p1); bm.join(p2); bm.join(p3); bm.start();
        List<String> lines = ExperienceService.blitz2Sidebar(bm, bm.member(p0), 4, 100, "\u00a77(Neutral 20s)", new int[]{3, 2, 1, 0}, 0, false, "blitz_casino_4t");
        check(lines.stream().anyMatch(l -> l.contains("\u00a7a\u25cf\u25cf\u25cf")), "3 lives = green ●●●");
        check(lines.stream().anyMatch(l -> l.contains("\u00a7e\u25cf\u25cf\u00a77\u25cb")), "2 lives = yellow ●●○");
        check(lines.stream().anyMatch(l -> l.contains("\u00a7c\u25cf\u00a77\u25cb\u25cb")), "1 life = red ●○○");
        check(lines.stream().anyMatch(l -> l.contains("\u00a7c\u2718")), "0 lives = red ✘");

        // 2. Bankruptcy rule: bed alive -> -1 life + +30 Oro; no bed -> immediate Final Elimination
        check(Blitz2Rules.BANKRUPTCY_RESCUE_GOLD == 30, "rescue gold is 30");
        check(Blitz2Rules.resolveBankruptcy(3) == Blitz2Rules.BankruptcyOutcome.RESCUE_LIFE_LOST, "3 lives -> rescue + lose 1");
        check(Blitz2Rules.resolveBankruptcy(1) == Blitz2Rules.BankruptcyOutcome.RESCUE_LIFE_LOST, "1 life -> rescue + destroy bed");
        check(Blitz2Rules.resolveBankruptcy(0) == Blitz2Rules.BankruptcyOutcome.FINAL_ELIMINATION, "0 lives -> immediate final elimination");
        check(Blitz2Rules.BANKRUPTCY_RESCUE_CHAT.contains("+30 Oro") && !Blitz2Rules.BANKRUPTCY_RESCUE_CHAT.contains("EMY \u00b7"), "rescue message clean");
        check(Blitz2Rules.BANKRUPTCY_FINAL_CHAT.contains("Eliminaci\u00f3n Final"), "final elimination message clean");

        Blitz2Rules r = new Blitz2Rules();
        check(r.getBedCharges(0) == 3, "team 0 starts with 3 charges");
        int after = r.hitBed(0, 1000L);
        check(after == 2, "bankruptcy reduces 3 -> 2");

        // 3. BlitzChests: unlock/buy with Monedas (0 / 750 / 1000), persistence
        BlitzChests bc = new BlitzChests();
        check(bc.isUnlocked(p0, BlitzChests.BlitzChestType.ROULETTE), "ROULETTE free");
        check(!bc.isUnlocked(p0, BlitzChests.BlitzChestType.GOLD_VAULT), "GOLD_VAULT locked initially");
        check(!bc.isUnlocked(p0, BlitzChests.BlitzChestType.TACTICAL), "TACTICAL locked initially");
        check(bc.buy(p0, BlitzChests.BlitzChestType.GOLD_VAULT, 700L) == BlitzChests.BuyResult.INSUFFICIENT_FUNDS, "cannot buy GOLD_VAULT with 700");
        check(bc.buy(p0, BlitzChests.BlitzChestType.GOLD_VAULT, 750L) == BlitzChests.BuyResult.OK, "buy GOLD_VAULT with 750");
        check(bc.buy(p0, BlitzChests.BlitzChestType.TACTICAL, 999L) == BlitzChests.BuyResult.INSUFFICIENT_FUNDS, "cannot buy TACTICAL with 999");
        check(bc.buy(p0, BlitzChests.BlitzChestType.TACTICAL, 1000L) == BlitzChests.BuyResult.OK, "buy TACTICAL with 1000");

        Path tmp = Files.createTempFile("emy-blitz-chests-", ".properties");
        try {
            bc.save(tmp);
            BlitzChests loaded = BlitzChests.load(tmp);
            check(loaded.isUnlocked(p0, BlitzChests.BlitzChestType.GOLD_VAULT), "GOLD_VAULT persisted");
            check(loaded.isUnlocked(p0, BlitzChests.BlitzChestType.TACTICAL), "TACTICAL persisted");
            check(!loaded.isUnlocked(p1, BlitzChests.BlitzChestType.GOLD_VAULT), "other player still locked");
        } finally {
            Files.deleteIfExists(tmp);
        }

        // 4. Per-team voting & locked vote rejection + fallback to ROULETTE
        check(bc.voteForTeam("blitz_casino_4t", 1, p1, BlitzChests.BlitzChestType.GOLD_VAULT) == BlitzChests.VoteResult.LOCKED, "locked player cannot vote GOLD_VAULT");
        check(bc.voteForTeam("blitz_casino_4t", 0, p0, BlitzChests.BlitzChestType.TACTICAL) == BlitzChests.VoteResult.OK, "unlocked player votes TACTICAL");
        bc.freezeArenaWinners("blitz_casino_4t", 4);
        check(bc.activeTypeForTeam("blitz_casino_4t", 0) == BlitzChests.BlitzChestType.TACTICAL, "team 0 gets TACTICAL");
        check(bc.activeTypeForTeam("blitz_casino_4t", 1) == BlitzChests.BlitzChestType.ROULETTE, "team 1 defaults to ROULETTE");

        // 5. Reward rolls for all 3 types + single-use claim protection
        BlitzChests.Reward gv = BlitzChests.rollReward(BlitzChests.BlitzChestType.GOLD_VAULT, 50);
        check(gv.gold == 25 && !gv.goldenApple, "GOLD_VAULT guarantees +25 Oro");
        BlitzChests.Reward tac = BlitzChests.rollReward(BlitzChests.BlitzChestType.TACTICAL, 50);
        check(tac.goldenApple && tac.fireCharge, "TACTICAL guarantees GApple + Fireball");
        check(BlitzChests.rollReward(BlitzChests.BlitzChestType.ROULETTE, 10).kind == BlitzChests.RewardKind.GOLD, "ROULETTE 0..44 = GOLD");
        check(BlitzChests.rollReward(BlitzChests.BlitzChestType.ROULETTE, 50).kind == BlitzChests.RewardKind.SPEED_BUFF, "ROULETTE 45..69 even = SPEED");
        check(BlitzChests.rollReward(BlitzChests.BlitzChestType.ROULETTE, 51).kind == BlitzChests.RewardKind.ABSORPTION_BUFF, "ROULETTE 45..69 odd = ABSORPTION");
        check(BlitzChests.rollReward(BlitzChests.BlitzChestType.ROULETTE, 75).kind == BlitzChests.RewardKind.SIEGE_PACK, "ROULETTE 70..89 = SIEGE_PACK");
        BlitzChests.Reward jp = BlitzChests.rollReward(BlitzChests.BlitzChestType.ROULETTE, 95);
        check(jp.kind == BlitzChests.RewardKind.JACKPOT && jp.gold == 40 && jp.goldenApple, "ROULETTE 90..99 = JACKPOT");

        check(bc.claim("blitz_casino_4t", "0:65:-30"), "first claim succeeds");
        check(!bc.claim("blitz_casino_4t", "0:65:-30"), "double claim blocked");
        bc.clearArena("blitz_casino_4t");
        check(!bc.isClaimed("blitz_casino_4t", "0:65:-30"), "clearArena resets claim");

        System.out.println("PASS BlitzBankruptcyAndChestsTest " + assertions + " assertions");
    }
}
