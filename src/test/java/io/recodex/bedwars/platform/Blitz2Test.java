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
        check(r.hitBed(0, 3000L) == -1, "2.5s cooldown blocks rapid hit");
        check(r.remainingCooldownMs(0, 3000L) == 500L, "remaining cooldown 500ms");
        check(r.repairBed(0) && r.getBedCharges(0) == 3, "repair adds +1 charge");
        check(!r.repairBed(0), "repair max 1 use per match");
        check(r.hitBed(0, 4000L) == 2, "hit after cd drops to 2");
        check(r.hitBed(0, 7000L) == 1, "hit drops to 1");
        check(r.hitBed(0, 10000L) == 0, "final hit destroys bed");
        check(!r.repairBed(0), "cannot repair destroyed bed");

        // 2. Grace 35s, -1/4s normal, -1/2.5s CAZA, -2/2.5s MUERTE_SUBITA, loan x2, anti-camper x1.5
        check(Blitz2Rules.GRACE_SECONDS == 35, "grace is 35s");
        check(Blitz2Rules.LOW_GOLD_WARNING == 10, "low gold warning is 10");
        check(Blitz2Rules.drainIntervalMs(40) == 4_000L, "normal drain interval 4s");
        check(Blitz2Rules.drainIntervalMs(90) == 2_500L, "CAZA drain interval 2.5s");
        check(Blitz2Rules.drainForSecond(30, false) == 0, "35s grace has 0 drain");
        check(Blitz2Rules.drainForSecond(35, false) == 1, "first drain at 35s is -1");
        check(Blitz2Rules.drainForSecond(36, false) == 0, "no drain at 36s");
        check(Blitz2Rules.drainForSecond(39, false) == 1, "normal drain -1/4s at 39s");
        check(Blitz2Rules.drainPer2Seconds(360, false) == 2, "MUERTE_SUBITA drain -2");
        check(Blitz2Rules.drainPer2Seconds(360, true) == 4, "loan doubles MUERTE_SUBITA drain");
        check(Blitz2Rules.drainLabel(20, false, false).contains("Neutral"), "neutral drain label is Neutral");
        check(Blitz2Rules.drainLabel(50, false, false).contains("(\u2193)"), "normal drain label is (↓)");
        check(Blitz2Rules.drainLabel(90, false, false).contains("(\u2193)"), "CAZA drain label is (↓)");
        check(Blitz2Rules.drainLabel(90, false, true).contains("(\u2193\u2193)"), "CAZA double drain label is (↓↓)");
        check(Blitz2Rules.drainLabel(90, true, false).contains("Fijo"), "frozen drain label is Fijo");
        check(Blitz2Rules.drainLabel(90, 0, false, false, false).contains("QUIEBRA"), "0 Oro drain label is QUIEBRA");
        check(Blitz2Rules.fallLossAmount(0) == 0, "fall loss 0 on 0 Oro");
        check(Blitz2Rules.fallLossAmount(4) == 4, "fall loss <5 drops to 0");
        check(Blitz2Rules.fallLossAmount(10) == 5, "fall loss min 5 on 10 Oro");
        check(Blitz2Rules.fallLossAmount(100) == 30, "fall loss 30% on 100 Oro");
        BlitzBank fallBank = new BlitzBank();
        fallBank.addToPool(Blitz2Rules.fallLossAmount(100));
        check(fallBank.pool() == BlitzBank.INITIAL_POOL + 30, "fall loss adds to La Banca pool");
        UUID ac = UUID.randomUUID();
        check(!r.updateIslandTimer(ac, true, 40, 1000L), "anti-camper off initially");
        check(r.updateIslandTimer(ac, true, 66, 27_000L), "anti-camper triggers after >25s on island");
        check(r.pollDrain(ac, 66, 27_000L, false, true) == 2, "anti-camper boosts drain x1.5 (ceil -> 2)");
        check(r.pollDrain(ac, 66, 28_000L, false, true) == 0, "pollDrain respects 4s interval");
        check(r.claimFirstBlood() && !r.claimFirstBlood(), "first blood bonus once");
        check(r.claimFirstNexusHit() && !r.claimFirstNexusHit(), "first nexus hit bonus once");
        Blitz2Rules cazaRules = new Blitz2Rules();
        check(cazaRules.hitBed(1, 1000L, 2) == 1, "undefended CAZA hit removes 2 charges");
        check(Blitz2Rules.formatNexusCharges(3).replaceAll("\u00a7.", "").equals("\u25c6\u25c6\u25c6"), "3 nexus charges format");
        check(Blitz2Rules.formatNexusCharges(0).contains("\u2717"), "0 nexus charges format");
        check(r.tryTakeLoan(p, 1000L) && r.isDoubleDrain(p, 5000L), "loan activates double drain");
        check(r.tryTakeLoan(p, 2000L) && r.tryTakeLoan(p, 3000L) && !r.tryTakeLoan(p, 4000L), "loan capped at 3 uses");

        // 3. Bankruptcy grace 5s & Insurance save (25 Oro)
        r.grantInsurance(p);
        check(r.checkBankruptcy(p, 0, 1000L) == Blitz2Rules.INSURANCE_SAVE_GOLD, "insurance saves with 25 Oro");
        check(r.checkBankruptcy(p, 0, 2000L) == 0, "enters 5s bankruptcy grace");
        check(r.checkBankruptcy(p, 0, 7000L) == -1, "executes bankruptcy death after 5s");

        // 4. Suicide buy & Bounty [★]
        check(Blitz2Rules.isSuicideBuy(8), "<10 Oro flagged suicide risk");
        check(!Blitz2Rules.isSuicideBuy(12), ">=10 Oro safe");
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
        check(!bank.canBet(p, 100, BlitzBank.BetType.QUICK_ROLL, 5000L), "10s cooldown enforced");
        check(BlitzBank.COOLDOWN_MS == 10_000L, "La Banca cooldown is 10s");
        check(BlitzBank.JACKPOT_COOLDOWN_MS == 20_000L, "Jackpot cooldown is 20s");
        check(bank.canBet(p, 100, BlitzBank.BetType.QUICK_ROLL, 11_000L), "10s cooldown expires at 11000ms");
        check(bank.remainingCooldownSec(p, 4000L) == 7, "remainingCooldownSec returns 7s");
        bank.addToPool(120);
        check(bank.consumeHighPoolAlert() && !bank.consumeHighPoolAlert(), "high pool alert fires once at >=120");
        bank.addToPool(500);
        check(bank.pool() == 400, "pool capped at 400");
        bank.resetPool();
        check(bank.pool() == 50, "jackpot reset returns pool to 50");

        // 7. BLITZ 2.0 dedicated copy audit (zero nexo/faro/generator/iron/diamond/emerald/Cre:/Créditos/RELAY/ASCENSION/COLAPSO/PAUSA)
        String[] forbidden = {"nexo", "faro", "generador", "forge", "forja", "hierro", "diamante", "esmeralda", "diam.", "esm.", "cre:", "cr\u00e9dito", "credito", "relay", "ascension", "colapso", "pausa"};
        java.util.List<String> allBlitzTexts = new java.util.ArrayList<>();
        allBlitzTexts.add(BlitzMessages.START_TITLE);
        allBlitzTexts.add(BlitzMessages.START_SUBTITLE);
        allBlitzTexts.add(BlitzMessages.START_CHAT);
        allBlitzTexts.add(BlitzMessages.VAULT_START_CHAT);
        allBlitzTexts.add(BlitzMessages.VAULT_ACTION);
        allBlitzTexts.add(BlitzMessages.VAULT_BOSSBAR);
        allBlitzTexts.add(BlitzMessages.VAULT_HOLO);
        allBlitzTexts.add(BlitzMessages.FINISH_DRAW);
        allBlitzTexts.add(BlitzMessages.BED_PROTECTED);
        allBlitzTexts.add(BlitzMessages.FIRST_BED_HIT);
        allBlitzTexts.add(BlitzMessages.bedHitAttacker("Rojo", "\u25c6\u25c6\u25c7", 0));
        allBlitzTexts.add(BlitzMessages.bedHitDefender("\u25c6\u25c6\u25c7"));
        allBlitzTexts.add(BlitzMessages.bedDestroyed("Azul", "ElRecode"));
        allBlitzTexts.add(BlitzMessages.bankCooldown(5));
        allBlitzTexts.add(BlitzMessages.bankWin(30));
        allBlitzTexts.add(BlitzMessages.bankLose(15, 65));
        allBlitzTexts.add(BlitzMessages.jackpotChat("ElRecode", 200));
        allBlitzTexts.add(BlitzMessages.RESPAWN_TITLE);
        allBlitzTexts.add(BlitzMessages.RESPAWN_SUBTITLE);
        allBlitzTexts.add(BlitzMessages.RESPAWN_ACTION);
        allBlitzTexts.add(BlitzMessages.INTRO_BED);
        allBlitzTexts.add(BlitzMessages.INTRO_GOLD);
        allBlitzTexts.add(BlitzMessages.INTRO_CENTER);
        allBlitzTexts.add(BlitzMessages.bedCooldown(1500L));
        allBlitzTexts.add(BlitzMessages.DRAIN_ACTIVE);
        allBlitzTexts.add(BlitzMessages.BANKRUPTCY_GRACE);
        allBlitzTexts.add(BlitzMessages.BANKRUPTCY_DEAD);
        allBlitzTexts.add(BlitzMessages.LOAN_ACTIVE);
        allBlitzTexts.add(BlitzMessages.BOUNTY_ALERT);
        allBlitzTexts.add(BlitzMessages.lowGoldWarning(12));
        allBlitzTexts.add(BlitzMessages.insuranceSaved(25));
        allBlitzTexts.add(BlitzMessages.nightGoldEndAlert());
        allBlitzTexts.add(BlitzMessages.jackpotAlert("Jugador", 120));
        allBlitzTexts.add(BlitzMessages.hardCloseMessage("06:00"));
        allBlitzTexts.addAll(BlitzMessages.TIPS);
        for (Blitz2Rules.Phase ph : Blitz2Rules.Phase.values()) {
            allBlitzTexts.add(BlitzMessages.phaseDisplay(ph));
            allBlitzTexts.add(BlitzMessages.phaseEffect(ph));
        }
        for (BlitzMiniEvents.MiniEvent ev : BlitzMiniEvents.MiniEvent.values()) {
            allBlitzTexts.add(BlitzMessages.miniEventAlert(ev));
        }
        check(BlitzMessages.TIPS.size() == 5, "BLITZ has 5 rotating tips");
        for (String text : allBlitzTexts) {
            String low = text.toLowerCase(java.util.Locale.ROOT);
            for (String bad : forbidden) {
                check(!low.contains(bad), "BLITZ text leaks '" + bad + "': " + text);
            }
        }
        check(BlitzMessages.phaseDisplay(Blitz2Rules.phaseAt(0)).equals("CALMA"), "phase 0 is CALMA");
        check(BlitzMessages.phaseDisplay(Blitz2Rules.phaseAt(50)).equals("B\u00d3VEDA ABIERTA"), "phase 50 is BOVEDA ABIERTA");
        check(BlitzMessages.phaseDisplay(Blitz2Rules.phaseAt(100)).equals("CAZA"), "phase 100 is CAZA");
        check(BlitzMessages.phaseDisplay(Blitz2Rules.phaseAt(400)).equals("MUERTE S\u00daBITA"), "phase 400 is MUERTE SUBITA");
        check(BlitzMessages.miniEventAlert(BlitzMiniEvents.MiniEvent.NIGHT_GOLD).contains("-35%"), "Night Gold mentions -35%");
        check(BlitzMessages.tipAt(0).contains("Oro"), "tip 0 mentions Oro");
        check(BlitzMessages.tipAt(5).equals(BlitzMessages.tipAt(0)), "tips wrap cyclically");
        check(BlitzMessages.introActionBar(0.1).contains("Cama (3 cargas)"), "intro step 1 mentions Cama");
        check(BlitzMessages.introActionBar(0.5).contains("35 s"), "intro step 2 mentions 35 s");
        check(BlitzMessages.introActionBar(0.9).contains("La Banca"), "intro step 3 mentions La Banca");
        check(!ExperienceService.blitzAnimatedTitle(0L, Blitz2Rules.Phase.CALMA, false, false).equals(
                ExperienceService.blitzAnimatedTitle(1L, Blitz2Rules.Phase.CALMA, false, false)), "animated title cycles");
        check(ExperienceService.blitzAnimatedTitle(0L, Blitz2Rules.Phase.MUERTE_SUBITA, false, false).contains("\u00a7c"), "MUERTE_SUBITA red accent");
        check(ExperienceService.blitzAnimatedTitle(0L, Blitz2Rules.Phase.CALMA, false, true).contains("\u00a7b"), "Night Gold cyan accent");
        check(ExperienceService.blitzAnimatedTitle(0L, Blitz2Rules.Phase.CALMA, false, false).contains("EMY"), "BLITZ title restores EMY branding");

        // 8. Full purchase test: all 4 shop tabs (Oro), inflation +10, Night Gold exclusions, insufficient Oro
        io.recodex.bedwars.core.Match bm = new io.recodex.bedwars.core.Match(2, 2, io.recodex.bedwars.core.Match.Mode.BLITZ, 42L);
        UUID bp = UUID.randomUUID();
        bm.join(bp); bm.join(UUID.randomUUID()); bm.start();
        bm.rewardIncursion(bp, 5000);
        java.util.List<Blitz2Rules.ShopEntry> shop = Blitz2Rules.shopCatalog();
        check(shop.size() >= 30, "BLITZ shop has all 4 tabs items");
        for (Blitz2Rules.ShopEntry se : shop) {
            check(se.tab >= 0 && se.tab <= 3, "valid shop tab for " + se.key);
            if (bm.member(bp).credits() < se.baseCost) bm.rewardIncursion(bp, se.baseCost);
            int before = bm.member(bp).credits();
            check(se.baseCost == 0 || bm.spend(bp, se.baseCost), "can buy shop item " + se.key);
            check(bm.member(bp).credits() == before - se.baseCost, "exact Oro spent for " + se.key);
            if ("pill".equals(se.key) || "insurance".equals(se.key) || "dice".equals(se.key)) {
                int p0 = r.inflatedPrice(bp, se.key, se.baseCost);
                r.recordInflatedBuy(bp, se.key);
                check(r.inflatedPrice(bp, se.key, se.baseCost) == p0 + 10, "inflation +10 on " + se.key);
                check(Blitz2Rules.nightGold2Price(se.baseCost, se.key) == se.baseCost, "Night Gold excludes " + se.key);
            }
        }
        check(!bm.spend(bp, bm.member(bp).credits() + 1), "insufficient Oro rejected");

        // 9. All 6 BLITZ upgrades paid in Oro (zero diamonds) + Aura de Reloj vault bonus
        java.util.List<Blitz2Rules.ShopEntry> upgs = Blitz2Rules.upgradeCatalog();
        check(upgs.size() == 6, "BLITZ has 6 dedicated upgrades");
        for (Blitz2Rules.ShopEntry ue : upgs) {
            if (bm.member(bp).credits() < ue.baseCost) bm.rewardIncursion(bp, ue.baseCost);
            int before = bm.member(bp).credits();
            check(bm.spend(bp, ue.baseCost), "can buy BLITZ upgrade " + ue.key);
            check(bm.member(bp).credits() == before - ue.baseCost, "upgrade spent exact Oro for " + ue.key);
        }
        check(r.vaultFreezeMs(0) == 3_000L, "default vault freeze 3s");
        check(r.grantClockAura(0) && r.vaultFreezeMs(0) == 6_000L, "Aura de Reloj adds +3s vault freeze");

        // 10. All 3 La Banca bets (win, loss, jackpot, cooldown, min 1 Oro)
        BlitzBank bTest = new BlitzBank();
        for (BlitzBank.BetType bt : BlitzBank.BetType.values()) {
            UUID bettor = UUID.randomUUID();
            check(!bTest.canBet(bettor, bt.cost, bt, 1000L), "min 1 Oro enforced on " + bt);
            BlitzBank.Outcome res = bTest.placeBet(bettor, bt.cost + 100, bt, 1000L, new Random(7L));
            check(res.allowed, "bet allowed for " + bt);
            check(!bTest.canBet(bettor, 500, bt, 2000L), "cooldown enforced on " + bt);
        }
        // Force jackpot roll (<10)
        BlitzBank jpBank = new BlitzBank();
        jpBank.addToPool(100);
        Random fixedJp = new Random() { @Override public int nextInt(int bound) { return 0; } };
        UUID jpWinner = UUID.randomUUID();
        BlitzBank.Outcome jpOut = jpBank.placeBet(jpWinner, 200, BlitzBank.BetType.JACKPOT_TICKET, 5000L, fixedJp);
        check(jpOut.allowed && jpOut.jackpot && jpBank.pool() == BlitzBank.INITIAL_POOL, "jackpot wins pool and resets");
        check(!jpBank.canBet(jpWinner, 200, BlitzBank.BetType.QUICK_ROLL, 20_000L), "20s jackpot cooldown active at 15s");
        check(jpBank.canBet(jpWinner, 200, BlitzBank.BetType.QUICK_ROLL, 25_000L), "20s jackpot cooldown expires at 20s");

        // 11. TNT/Fireball enabled in BLITZ & Classic + sidebar footer emy-bed.local
        check(Blitz2Rules.supportsTntAndFireball(io.recodex.bedwars.core.Match.Mode.CLASSIC), "TNT/Fireball enabled in CLASSIC");
        check(Blitz2Rules.supportsTntAndFireball(io.recodex.bedwars.core.Match.Mode.BLITZ), "TNT/Fireball enabled in BLITZ");
        java.util.List<String> bSide = ExperienceService.blitz2Sidebar(bm, bm.member(bp), 2, 75, "-1/5s", new int[]{3, 2}, 2, false);
        check(bSide.stream().anyMatch(l -> l.contains("BLITZ")), "BLITZ sidebar has BLITZ mode line");
        check(bSide.stream().anyMatch(l -> l.contains("play.emy.lat")), "BLITZ sidebar has play.emy.lat footer");
        check(bSide.stream().anyMatch(l -> l.contains("Pozo:") && l.contains("75")), "BLITZ sidebar shows La Banca pool");
        check(bSide.stream().anyMatch(l -> l.contains("Bajas:") && l.contains("Fin:")), "BLITZ sidebar shows compact Bajas/Fin");

        // 12. Clean reset of timers/flags on arena reset
        r.clearAll();
        check(r.claimFirstBlood() && r.claimFirstNexusHit(), "clearAll resets firstBlood & firstNexusHit");
        check(!r.isAntiCamper(ac, 30_000L), "clearAll resets anti-camper island timer");
        fallBank.clearAll();
        check(fallBank.pool() == BlitzBank.INITIAL_POOL && !fallBank.consumeHighPoolAlert(), "bank clearAll resets pool & alert");

        // 13. Debt falls penalty (1/3, 2/3, 3/3 -> -1 bed charge, destroy at 0, reset on >=15 Oro / kill / clearAll)
        Blitz2Rules debt = new Blitz2Rules();
        UUID dp = UUID.randomUUID();
        check(debt.recordDebtFall(dp, 12) == 0, "no debt fall at >=10 Oro");
        check(debt.recordDebtFall(dp, 8) == 1 && debt.getDebtFalls(dp) == 1, "first debt fall 1/3");
        check(debt.recordDebtFall(dp, 0) == 2 && debt.getDebtFalls(dp) == 2, "second debt fall 2/3");
        debt.maybeResetDebtOnGold(dp, 15);
        check(debt.getDebtFalls(dp) == 0, "debt resets at >=15 Oro");
        check(debt.recordDebtFall(dp, 5) == 1, "re-accumulates 1/3");
        check(debt.recordDebtFall(dp, 4) == 2, "re-accumulates 2/3");
        check(debt.recordDebtFall(dp, 0) == 3 && debt.getDebtFalls(dp) == 0, "3/3 triggers penalty and resets counter");
        check(debt.applyDebtBedPenalty(0) == 2, "debt penalty drops bed 3 -> 2");
        check(debt.applyDebtBedPenalty(0) == 1, "debt penalty drops bed 2 -> 1");
        check(debt.applyDebtBedPenalty(0) == 0, "debt penalty destroys bed 1 -> 0");
        check(debt.applyDebtBedPenalty(0) == -1, "already destroyed bed stays -1");
        check(debt.recordDebtFall(dp, 0) == 1, "debt accumulates before clearAll");
        debt.clearAll();
        check(debt.getDebtFalls(dp) == 0, "clearAll resets debtFalls");

        // 14. Drop/pickup parity (normal items allowed in BLITZ, ephemeral visual items blocked)
        check(Blitz2Rules.allowPickupInMode(io.recodex.bedwars.core.Match.Mode.BLITZ, false, false), "normal pickup allowed in BLITZ");
        check(!Blitz2Rules.allowPickupInMode(io.recodex.bedwars.core.Match.Mode.BLITZ, false, true), "visual item blocked in BLITZ");
        check(Blitz2Rules.allowPickupInMode(io.recodex.bedwars.core.Match.Mode.CLASSIC, true, false), "normal pickup allowed in CLASSIC");
        check(!Blitz2Rules.allowPickupInMode(io.recodex.bedwars.core.Match.Mode.FRACTURE, false, false), "FRACTURE unchanged");
        check(ExperienceService.prettyArenaName("demo_blitz").equals("Blitz"), "prettyArenaName demo_blitz is Blitz");

        System.out.println("PASS Blitz2Test " + assertions + " assertions");
    }
}
