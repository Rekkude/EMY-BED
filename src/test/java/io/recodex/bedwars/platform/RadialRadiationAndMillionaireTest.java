package io.recodex.bedwars.platform;

import java.util.Arrays;
import java.util.Collections;
import java.util.UUID;

/** Deterministic unit tests for RadialRadiation and BlitzMillionaire. */
public final class RadialRadiationAndMillionaireTest {
    private static int checks = 0;

    private static void ok(boolean cond, String msg) {
        checks++;
        if (!cond) throw new AssertionError("FAIL: " + msg);
    }

    public static void main(String[] args) {
        UUID p1 = UUID.fromString("00000000-0000-0000-0000-000000000001");
        UUID p2 = UUID.fromString("00000000-0000-0000-0000-000000000002");
        UUID p3 = UUID.fromString("00000000-0000-0000-0000-000000000003");

        // --- 1. RadialRadiation ---
        RadialRadiation rr = new RadialRadiation();
        double r0 = rr.safeRadiusFor(88.0, 60);
        double rLate = rr.safeRadiusFor(88.0, 360);
        ok(r0 == 88.0 && rLate < r0 && rLate >= RadialRadiation.DEFAULT_MIN_RADIUS, "radius shrinks safely");
        ok(rr.ceilingYFor(64.0) == 92.0, "anti-skybase ceiling Y");

        // Inside cylinder = safe
        RadialRadiation.TickResult safe = rr.tickPlayer(p1, RadialRadiation.Mode.CLASSIC, true, 0, 64, 0, 0, 0, 50, 92, 0, false, 1000L);
        ok(!safe.outsideSafeCylinder && safe.damage == 0.0, "inside cylinder is safe");

        // 3s grace outside cylinder
        rr.recordEnemyHit(p1, p2, 1000L);
        for (int i = 0; i < 3; i++) {
            RadialRadiation.TickResult g = rr.tickPlayer(p1, RadialRadiation.Mode.CLASSIC, true, 60, 64, 0, 0, 0, 50, 92, 0, false, 2000L + i * 1000L);
            ok(g.inGrace && g.damage == 0.0 && g.shouldWarn, "grace tick " + (i + 1));
            ok(p2.equals(g.killAttribution), "attribution preserved <= 8s");
        }
        // Tick 4: progressive damage starts
        RadialRadiation.TickResult dmg1 = rr.tickPlayer(p1, RadialRadiation.Mode.CLASSIC, true, 60, 64, 0, 0, 0, 50, 92, 0, false, 5000L);
        ok(!dmg1.inGrace && dmg1.damage == 1.0 && p2.equals(dmg1.killAttribution), "damage starts after 3s grace");

        // After 8s window, attribution clears
        RadialRadiation.TickResult env = rr.tickPlayer(p1, RadialRadiation.Mode.CLASSIC, true, 60, 64, 0, 0, 0, 50, 92, 0, false, 15_000L);
        ok(env.killAttribution == null, "attribution expires > 8s");

        // BLITZ gold drain (normal vs Millionaire x2, damage only at 0 gold)
        rr.resetArena();
        for (int i = 0; i < 4; i++) {
            RadialRadiation.TickResult bt = rr.tickPlayer(p1, RadialRadiation.Mode.BLITZ, true, 0, 100, 0, 0, 0, 50, 92, 20, true, 1000L * i);
            if (i == 3) ok(bt.goldDrainedToBank == 6 && bt.damage == 0.0, "blitz millionaire drains x2 gold and 0 dmg");
        }
        RadialRadiation.TickResult b0 = rr.tickPlayer(p1, RadialRadiation.Mode.BLITZ, true, 0, 100, 0, 0, 0, 50, 92, 0, true, 5000L);
        ok(b0.goldDrainedToBank == 0 && b0.damage == RadialRadiation.BLITZ_ZERO_GOLD_DAMAGE, "blitz damages only at 0 gold");

        // FRACTURE mode label
        rr.resetArena();
        for (int i = 0; i < 4; i++) {
            RadialRadiation.TickResult ft = rr.tickPlayer(p1, RadialRadiation.Mode.FRACTURE, true, 60, 64, 0, 0, 0, 50, 92, 0, false, 1000L * i);
            if (i == 3) ok(ft.actionBar.contains("Corrupci\u00f3n de Grieta"), "fracture label intact");
        }

        // --- 2. BlitzMillionaire ---
        BlitzMillionaire bm = new BlitzMillionaire();
        ok(!bm.canAssignNow(10, 4, false), "waits until start delay");
        ok(bm.canAssignNow(40, 2, false), "assigns at 40s with >=2 alive");
        ok(bm.canAssignNow(40, 1, true), "TEST mode allows 1 alive");
        UUID first = bm.pickCandidate(Arrays.asList(p1, p2), 40, false, 0);
        ok(first.equals(p1), "picks candidate deterministically");
        bm.crown(first, 0, 40);

        // x2 multiplier ONLY for GENERATOR and ENEMY_KILL
        ok(bm.applyMultiplier(p1, BlitzMillionaire.GoldSource.GENERATOR, 10) == 20, "x2 generator");
        ok(bm.applyMultiplier(p1, BlitzMillionaire.GoldSource.ENEMY_KILL, 15) == 30, "x2 enemy kill");
        ok(bm.applyMultiplier(p1, BlitzMillionaire.GoldSource.BANK_DEPOSIT, 15) == 15, "no x2 bank deposit");
        ok(bm.applyMultiplier(p1, BlitzMillionaire.GoldSource.BANK_WITHDRAW, 15) == 15, "no x2 bank withdraw");
        ok(bm.applyMultiplier(p1, BlitzMillionaire.GoldSource.REFUND, 15) == 15, "no x2 refund");
        ok(bm.applyMultiplier(p1, BlitzMillionaire.GoldSource.PLAYER_DROP, 15) == 15, "no x2 player drop");
        ok(bm.applyMultiplier(p1, BlitzMillionaire.GoldSource.DIVIDEND, 15) == 15, "no x2 dividend");
        ok(bm.applyMultiplier(p1, BlitzMillionaire.GoldSource.SIEGE_BONUS, 15) == 15, "no x2 siege bonus");
        ok(bm.applyMultiplier(p1, BlitzMillionaire.GoldSource.POOL_PAYOUT, 15) == 15, "no x2 pool payout");

        // Fragility (+10%) excluded in grace and void/self/radiation
        ok(bm.isInGrace(45), "in grace window");
        ok(bm.adjustIncomingDamage(p1, 10.0, 45, false) == 10.0, "no +10% in grace");
        ok(bm.adjustIncomingDamage(p1, 10.0, 55, true) == 10.0, "no +10% on void/self/radiation");
        ok(Math.abs(bm.adjustIncomingDamage(p1, 10.0, 55, false) - 11.0) < 1e-6, "+10% fragility after grace");

        // Emergency Insurance
        ok(!bm.shouldTriggerInsurance(p1, 0.30, true, false, 10_000L), "no insurance on void/self");
        ok(!bm.shouldTriggerInsurance(p1, 0.30, false, true, 10_000L), "no insurance in sudden death");
        ok(bm.shouldTriggerInsurance(p1, 0.35, false, false, 10_000L), "insurance triggers <= 40% HP");
        ok(!bm.shouldTriggerInsurance(p1, 0.20, false, false, 11_000L), "insurance max 1 use per cycle");

        // Same-team hit ignored; 2+ distinct enemy hits tracked
        bm.recordEnemyHit(p1, p2, true, 12_000L);
        ok(bm.recentDistinctEnemyCount(12_500L) == 0, "sameTeam hit blocked");
        bm.recordEnemyHit(p1, p2, false, 12_000L);
        bm.recordEnemyHit(p1, p3, false, 12_500L);
        ok(bm.recentDistinctEnemyCount(13_000L) == 2, "2 distinct enemies tracked");

        // Siege bonus: max 1 payment per real bed charge destroyed
        ok(bm.claimSiegeBonus(1, 2, false, true) == 15, "first charge rewarded");
        ok(bm.claimSiegeBonus(1, 2, false, true) == 0, "duplicate charge blocked");
        ok(bm.claimSiegeBonus(1, 1, true, true) == 0, "sameTeam siege blocked");
        ok(bm.claimSiegeBonus(1, 1, false, true) == 15, "second charge rewarded");

        // Cycle dividend requires activity (non-AFK)
        ok(bm.collectCycleDividend(130, true, 100) == 0, "AFK gets 0 dividend");
        bm.markActivity(p1);
        ok(bm.collectCycleDividend(130, true, 100) == 20, "active gets 20% dividend");

        // Death resolution: 70/30 split + idempotency
        BlitzMillionaire.Resolution res = bm.resolveDeath(p1, 50, 140, p2, false, false, 13_500L);
        ok(res.resolved && res.killerGold > 0 && res.assistGold > 0 && p3.equals(res.assistId), "70/30 killer+assist split");
        ok(bm.currentId() == null, "crown released on death");
        ok(!bm.resolveDeath(p1, 50, 140, p2, false, false, 13_500L).resolved, "idempotent double resolution blocked");

        // No repeat on next assignment when >1 alive
        UUID next = bm.pickCandidate(Arrays.asList(p1, p2), 170, false, 0);
        ok(p2.equals(next), "does not repeat last billionaire");

        // Short-life loss cap (< 15s) & environmental pot cap
        bm.crown(p2, 1, 170);
        BlitzMillionaire.Resolution sl = bm.resolveDeath(p2, 100, 175, null, false, false, 99_000L);
        ok(sl.victimLoss <= BlitzMillionaire.SHORT_LIFE_MAX_LOSS && sl.poolAdded == 0, "short-life loss cap & no pot feed");

        // Combat-log vs peaceful quit
        bm.crown(p1, 0, 210);
        bm.recordEnemyHit(p1, p2, false, 50_000L);
        BlitzMillionaire.Resolution cl = bm.handleQuit(p1, 50, 230, 52_000L);
        ok(cl.resolved && cl.killerGold > 0 && bm.currentId() == null, "combat-log penalized and resolved");

        bm.crown(p2, 1, 260);
        BlitzMillionaire.Resolution pq = bm.handleQuit(p2, 50, 290, 90_000L);
        ok(!pq.resolved && bm.currentId() == null, "peaceful quit releases crown with no penalty");

        // Bed destroyed while respawning (Grand Heist)
        bm.crown(p1, 0, 320);
        int gh = bm.resolveBedDestroyedWhileRespawning(0, 350);
        ok(gh == 45 && bm.currentId() == null, "Grand Heist pays on bed destroy while respawning");

        // Pot cap & reset
        bm.resetArena();
        for (int i = 0; i < 10; i++) {
            bm.crown(p1, 0, 40 + i * 50);
            bm.resolveDeath(p1, 100, 65 + i * 50, null, false, false, 0L);
        }
        ok(bm.potGold() == bm.maxPotGold(), "pot strictly capped at 3x base bounty");
        bm.resetArena();
        ok(bm.potGold() == 0 && bm.lastId() == null && bm.currentId() == null, "resetArena clears everything");

        // Visibility formatting helpers (1.8.8-safe lengths & non-empty Spanish strings)
        ok(BlitzMillionaire.shortSidebarName("VeryLongPlayerName123").length() == 12, "sidebar name truncated to 12");
        String[] lines = BlitzMillionaire.crownChatLines("RKWORK", 30);
        ok(lines.length == 3 && lines[1].contains("EL MILLONARIO") && lines[2].contains("30"), "crown chat lines formatted");
        ok(BlitzMillionaire.crownTitle().contains("EL MILLONARIO"), "crown title non-empty");
        ok(BlitzMillionaire.crownSubtitle("RKWORK", 30).contains("RKWORK"), "crown subtitle non-empty");
        String bb = BlitzMillionaire.bossBarText("RKWORK", 30, 85, 20);
        ok(bb.contains("01:25") && bb.contains("Pozo: 20") && bb.contains(BlitzMillionaire.TAG_BADGE), "bossbar text with timer and pot");
        bm.crown(p1, 0, 40);
        ok(bm.remainingCycleSeconds(55) == 75, "remaining cycle seconds computed");
        ok(bm.applyMultiplier(p1, BlitzMillionaire.GoldSource.ENEMY_KILL, 20) == 40, "millionaire killing enemy gets x2");
        ok(bm.applyMultiplier(p2, BlitzMillionaire.GoldSource.POOL_PAYOUT, 45) == 45, "hunting bounty never x2");

        System.out.println("PASS RadialRadiationAndMillionaireTest " + checks + " assertions");
    }
}
