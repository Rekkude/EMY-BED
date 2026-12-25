package io.recodex.bedwars.platform;

import java.util.Random;
import java.util.UUID;

public final class Blitz2Test {
    private static int assertions = 0;

    private static void check(boolean cond, String msg) {
        if (!cond) throw new AssertionError("FAIL: " + msg);
        assertions++;
    }

    public static void main(String[] args) {
        Blitz2Rules r = new Blitz2Rules();
        UUID p = UUID.randomUUID();

        // 1. 3-charge bed with 2s cooldown + repair max 1 use
        check(r.getBedCharges(0) == 3, "bed starts at 3 charges");
        check(Blitz2Rules.formatBedHearts(3).equals("\u2665\u2665\u2665"), "3 hearts format");
        check(r.hitBed(0, 1000L) == 2, "first hit drops to 2");
        check(r.hitBed(0, 1500L) == -1, "cooldown blocks rapid hit");
        check(r.repairBed(0) && r.getBedCharges(0) == 3, "repair adds +1 charge");
        check(!r.repairBed(0), "repair max 1 use per match");
        check(r.hitBed(0, 4000L) == 2, "hit after cd drops to 2");
        check(r.hitBed(0, 7000L) == 1, "hit drops to 1");
        check(r.hitBed(0, 10000L) == 0, "final hit destroys bed");
        check(!r.repairBed(0), "cannot repair destroyed bed");

        // 2. Grace 30s, drain -1 / -2, double drain from loan (max 3 uses)
        check(Blitz2Rules.drainPer2Seconds(15, false) == 0, "30s grace has 0 drain");
        check(Blitz2Rules.drainPer2Seconds(35, false) == 1, "normal drain -1/2s");
        check(Blitz2Rules.drainPer2Seconds(100, false) == 2, "CAZA drain -2/2s");
        check(Blitz2Rules.drainPer2Seconds(100, true) == 4, "loan doubles CAZA drain to -4/2s");
        check(r.tryTakeLoan(p, 1000L) && r.isDoubleDrain(p, 5000L), "loan activates double drain");
        check(r.tryTakeLoan(p, 2000L) && r.tryTakeLoan(p, 3000L) && !r.tryTakeLoan(p, 4000L), "loan capped at 3 uses");

        // 3. Bankruptcy grace 5s & Insurance save (25 Oro)
        r.grantInsurance(p);
        check(r.checkBankruptcy(p, 0, 1000L) == Blitz2Rules.INSURANCE_SAVE_GOLD, "insurance saves with 25 Oro");
        check(r.checkBankruptcy(p, 0, 2000L) == 0, "enters 5s bankruptcy grace");
        check(r.checkBankruptcy(p, 0, 7000L) == -1, "executes bankruptcy death after 5s");

        // 4. Suicide buy & Bounty [★]
        check(Blitz2Rules.isSuicideBuy(10), "<15 Oro flagged suicide risk");
        check(!Blitz2Rules.isSuicideBuy(20), ">=15 Oro safe");
        check(Blitz2Rules.hasBounty(100, 0) && Blitz2Rules.hasBounty(20, 3), "bounty on 100+ Oro or 3 streak");

        // 5. Inflation +10 & Night Gold -35% exclusions
        check(r.inflatedPrice(p, "pill", 18) == 18, "base pill price 18");
        r.recordInflatedBuy(p, "pill");
        check(r.inflatedPrice(p, "pill", 18) == 28, "inflated pill price +10");
        check(Blitz2Rules.nightGold2Price(10, "wool") == 7, "Night Gold -35% on wool");
        check(Blitz2Rules.nightGold2Price(140, "obsidian") == 140, "obsidian excluded");
        check(Blitz2Rules.nightGold2Price(18, "pill") == 18, "pill excluded");

        // 6. La Banca (20% to pool, cap 400, 12s CD, block <1 Oro, jackpot resets)
        BlitzBank bank = new BlitzBank();
        check(bank.pool() == 50, "bank starts at 50");
        check(!bank.canBet(p, 15, BlitzBank.BetType.QUICK_ROLL, 1000L), "cannot bet if leaving 0 Oro");
        BlitzBank.Outcome o = bank.placeBet(p, 30, BlitzBank.BetType.QUICK_ROLL, 1000L, new Random(1L));
        check(o.allowed && bank.pool() == 53, "20% of 15 (3) added to pool");
        check(!bank.canBet(p, 100, BlitzBank.BetType.QUICK_ROLL, 5000L), "12s cooldown enforced");
        bank.addToPool(500);
        check(bank.pool() == 400, "pool capped at 400");
        bank.resetPool();
        check(bank.pool() == 50, "jackpot reset returns pool to 50");

        System.out.println("PASS Blitz2Test " + assertions + " assertions");
    }
}
