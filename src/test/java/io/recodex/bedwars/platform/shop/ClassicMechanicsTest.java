package io.recodex.bedwars.platform.shop;

import java.util.*;

/** Unit tests for ClassicMechanics: adaptive defense + recycling, blast falloff, Bounty, Recall, Siege Pulse, Clutch Pad. */
public final class ClassicMechanicsTest {
    private static int assertions;

    private static void check(boolean cond, String msg) {
        assertions++;
        if (!cond) throw new AssertionError("FAIL: " + msg);
    }

    public static void main(String[] args) {
        // 1. Adaptive Defense evolution 0 -> 1 -> 2 -> 3 -> 4 -> 5 with recycling
        int[] empty = {0, 0, 0, 0, 0, 0, 0, 0};
        boolean[] pp = {false, false, false, false, false, false, false, false};
        boolean[] blocked = new boolean[8];
        ClassicMechanics.AdaptivePlan p0 = ClassicMechanics.planAdaptiveDefense(empty, pp, blocked);
        check(p0.nextLayer == ClassicMechanics.DefenseLayer.WOOL, "empty upgrades to WOOL");
        check(p0.neededBlocks() == 8 && p0.recycledCounts.isEmpty(), "8 empty blocks needed, 0 recycled");

        int[] woolShell = {1, 1, 1, 1, 1, 1, 1, 1};
        boolean[] ppAll = {true, true, true, true, true, true, true, true};
        ClassicMechanics.AdaptivePlan p1 = ClassicMechanics.planAdaptiveDefense(woolShell, ppAll, blocked);
        check(p1.nextLayer == ClassicMechanics.DefenseLayer.WOOD, "wool upgrades to WOOD");
        check(p1.neededBlocks() == 8 && p1.recycledCounts.get(ClassicMechanics.DefenseLayer.WOOL) == 8, "recycles 8 wool");

        int[] mixed = {1, 2, 2, 2, 2, 2, 2, 2};
        ClassicMechanics.AdaptivePlan pm = ClassicMechanics.planAdaptiveDefense(mixed, ppAll, blocked);
        check(pm.nextLayer == ClassicMechanics.DefenseLayer.WOOD, "mixed upgrades lowest to WOOD");
        check(pm.neededBlocks() == 1 && pm.recycledCounts.get(ClassicMechanics.DefenseLayer.WOOL) == 1, "replaces only 1 weak wool");

        int[] withMapBlock = {1, 1, 1, 1, 1, 1, 1, 2};
        boolean[] ppMap = {true, true, true, true, true, true, true, false};
        ClassicMechanics.AdaptivePlan pMap = ClassicMechanics.planAdaptiveDefense(withMapBlock, ppMap, blocked);
        check(pMap.neededBlocks() == 7, "never replaces non-player-placed block");

        int[] maxShell = {5, 5, 5, 5, 5, 5, 5, 5};
        ClassicMechanics.AdaptivePlan pMax = ClassicMechanics.planAdaptiveDefense(maxShell, ppAll, blocked);
        check(pMax.isMaxed() && pMax.coveredCount == 8, "5/5 obsidian maxed");

        // 2. TNT & Fireball tuned jump profiles (soft minFalloff, look priority, airborne +10%, zero NaN, strict caps)
        ClassicMechanics.BlastVelocity tntNear = ClassicMechanics.computeBlastVelocity(ClassicMechanics.TNT_JUMP_DEFAULT, 0.4, 0.1, 0.0, 1.0, 0.0, true, true);
        check(tntNear.hit && Math.hypot(tntNear.vx, tntNear.vz) <= 1.65 + 1e-6, "TNT horiz <= 1.65");
        check(tntNear.vy <= 1.02 + 1e-6, "TNT vert <= 1.02");
        check(tntNear.damage <= 4.0 + 1e-6, "TNT self damage <= 4 HP");
        ClassicMechanics.BlastVelocity tntAir = ClassicMechanics.computeBlastVelocity(ClassicMechanics.TNT_JUMP_DEFAULT, 2.0, 0.1, 0.0, 1.0, 0.0, false, true);
        ClassicMechanics.BlastVelocity tntGnd = ClassicMechanics.computeBlastVelocity(ClassicMechanics.TNT_JUMP_DEFAULT, 2.0, 0.1, 0.0, 1.0, 0.0, true, true);
        check(tntAir.vx > tntGnd.vx, "TNT airborne gives +10% horizontal boost");
        ClassicMechanics.BlastVelocity tntEdge = ClassicMechanics.computeBlastVelocity(ClassicMechanics.TNT_JUMP_DEFAULT, 5.7, 0.0, 0.0, 0.0, 0.0, true, true);
        check(tntEdge.hit && tntEdge.vx >= 1.58 * 0.20 - 1e-6, "TNT soft minFalloff 0.20 near edge");
        ClassicMechanics.BlastVelocity tntOut = ClassicMechanics.computeBlastVelocity(ClassicMechanics.TNT_JUMP_DEFAULT, 5.9, 0.0, 0.0, 0.0, 0.0, true, true);
        check(!tntOut.hit && tntOut.damage == 0, "TNT outside 5.8 radius has 0 effect");
        ClassicMechanics.BlastVelocity tntZero = ClassicMechanics.computeBlastVelocity(ClassicMechanics.TNT_JUMP_DEFAULT, 0.0, 0.0, 0.0, 1.0, 0.0, true, true);
        check(tntZero.hit && !Double.isNaN(tntZero.vx) && !Double.isNaN(tntZero.vy) && !Double.isNaN(tntZero.vz), "TNT dist==0 zero NaN");

        ClassicMechanics.BlastVelocity fbNear = ClassicMechanics.computeBlastVelocity(ClassicMechanics.FIREBALL_JUMP_DEFAULT, 0.5, 0.1, 0.0, 1.0, 0.0, true, true);
        check(fbNear.hit && Math.hypot(fbNear.vx, fbNear.vz) <= 1.50 + 1e-6, "FB horiz <= 1.50");
        check(fbNear.vy <= 0.92 + 1e-6, "FB vert <= 0.92");
        check(fbNear.damage <= 3.0 + 1e-6, "FB self damage <= 3 HP");
        ClassicMechanics.BlastVelocity fbUnder = ClassicMechanics.computeBlastVelocity(ClassicMechanics.FIREBALL_JUMP_DEFAULT, -0.1, 0.1, 0.0, 0.0, 1.0, true, true);
        check(fbUnder.vz > 0.5 && Math.abs(fbUnder.vx) < 1e-6, "FB distHoriz < 0.35 uses look direction");
        ClassicMechanics.BlastVelocity fbEdge = ClassicMechanics.computeBlastVelocity(ClassicMechanics.FIREBALL_JUMP_DEFAULT, 4.7, 0.0, 0.0, 0.0, 0.0, true, true);
        check(fbEdge.hit && fbEdge.vx >= 1.42 * 0.18 - 1e-6, "FB soft minFalloff 0.18 near edge");
        ClassicMechanics.BlastVelocity fbOut = ClassicMechanics.computeBlastVelocity(ClassicMechanics.FIREBALL_JUMP_DEFAULT, 4.9, 0.0, 0.0, 0.0, 0.0, true, true);
        check(!fbOut.hit, "FB outside 4.8 radius has 0 effect");
        ClassicMechanics.BlastVelocity fbMid = ClassicMechanics.computeBlastVelocity(ClassicMechanics.FIREBALL_JUMP_DEFAULT, 2.0, 0.0, 0.0, 0.0, 0.0, true, true);
        check(fbMid.vx < fbNear.vx, "FB linear falloff decreases with distance");

        // 3. Minimalist 0.00s TNT countdown (Locale.US, exact 50ms steps, color thresholds, milestones)
        check(ClassicMechanics.tntCountdownLabel(50).equals("\u00a7a2.50s"), "TNT 50 ticks -> green 2.50s");
        check(ClassicMechanics.tntCountdownLabel(49).equals("\u00a7a2.45s"), "TNT 49 ticks -> green 2.45s");
        check(ClassicMechanics.tntCountdownLabel(30).equals("\u00a7e1.50s"), "TNT 30 ticks -> yellow 1.50s");
        check(ClassicMechanics.tntCountdownLabel(15).equals("\u00a7e0.75s"), "TNT 15 ticks -> yellow 0.75s");
        check(ClassicMechanics.tntCountdownLabel(14).equals("\u00a7c\u00a7l0.70s"), "TNT 14 ticks -> bold red 0.70s");
        check(ClassicMechanics.tntCountdownLabel(1).equals("\u00a7c\u00a7l0.05s"), "TNT 1 tick -> bold red 0.05s");
        check(ClassicMechanics.isTntFuseMilestone(40) && ClassicMechanics.isTntFuseMilestone(30) && ClassicMechanics.isTntFuseMilestone(20) && ClassicMechanics.isTntFuseMilestone(10) && ClassicMechanics.isTntFuseMilestone(5), "milestones at 2.0/1.5/1.0/0.5/0.25s");
        check(!ClassicMechanics.isTntFuseMilestone(39) && !ClassicMechanics.isTntFuseMilestone(1), "no sound spam between milestones");

        // 4. Siege Pulse cooldown
        ClassicMechanics.SiegePulseCooldown sp = new ClassicMechanics.SiegePulseCooldown();
        check(sp.allow("a#0", 1000L), "first siege pulse allowed");
        check(!sp.allow("a#0", 2000L), "pulse blocked within 2.5s");
        check(sp.allow("a#0", 3600L), "pulse allowed after 2.5s");

        // 5. Bounty streak
        ClassicMechanics.BountyTracker bt = new ClassicMechanics.BountyTracker();
        UUID u1 = UUID.randomUUID();
        bt.onKill(u1); bt.onKill(u1);
        check(!bt.hasBounty(u1), "no bounty at 2 kills");
        bt.onKill(u1);
        check(bt.hasBounty(u1), "bounty active at 3 kills");
        check(bt.onDeath(u1), "death returns true when bounty active");
        check(!bt.hasBounty(u1) && bt.streak(u1) == 0, "streak resets after death");

        // 6. Clutch Pad geometry
        int[][] pad = ClassicMechanics.clutchPadOffsets();
        check(pad.length >= 3 && pad.length <= 5, "clutch pad 3-5 blocks");

        // 7. Recall channeling cancellation & completion
        ClassicMechanics.RecallChannel rc = new ClassicMechanics.RecallChannel(10.0, 64.0, 10.0, 0L);
        check(rc.check(1000L, 10.05, 64.0, 10.0, false) == ClassicMechanics.RecallChannel.Status.CHANNELING, "channels when still");
        check(rc.check(1500L, 10.5, 64.0, 10.0, false) == ClassicMechanics.RecallChannel.Status.CANCELLED_MOVE, "cancels on move");
        check(rc.check(1500L, 10.0, 64.0, 10.0, true) == ClassicMechanics.RecallChannel.Status.CANCELLED_DAMAGE, "cancels on damage");
        check(rc.check(4000L, 10.0, 64.0, 10.0, false) == ClassicMechanics.RecallChannel.Status.COMPLETE, "completes at 4s");

        System.out.println("PASS ClassicMechanicsTest " + assertions + " assertions");
    }
}
