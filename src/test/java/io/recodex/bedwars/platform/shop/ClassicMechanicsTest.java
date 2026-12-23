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

        // 2. TNT & Fireball linear falloff velocity caps
        ClassicMechanics.BlastVelocity tntNear = ClassicMechanics.computeBlastVelocity(false, 0.2, 0.1, 0.0, true);
        check(tntNear.hit && Math.hypot(tntNear.vx, tntNear.vz) <= ClassicMechanics.TNT_MAX_HORIZ + 1e-6, "TNT horiz capped");
        check(tntNear.vy <= ClassicMechanics.TNT_MAX_VERT + 1e-6, "TNT vert capped");
        check(tntNear.damage <= ClassicMechanics.TNT_SELF_MAX_DMG + 1e-6, "TNT self damage <= 4 HP");
        ClassicMechanics.BlastVelocity tntOut = ClassicMechanics.computeBlastVelocity(false, 5.0, 0.0, 0.0, true);
        check(!tntOut.hit && tntOut.damage == 0, "TNT outside 4.8 radius has 0 effect");

        ClassicMechanics.BlastVelocity fbNear = ClassicMechanics.computeBlastVelocity(true, 0.2, 0.1, 0.0, true);
        check(fbNear.hit && Math.hypot(fbNear.vx, fbNear.vz) <= ClassicMechanics.FIREBALL_MAX_HORIZ + 1e-6, "FB horiz capped");
        check(fbNear.vy <= ClassicMechanics.FIREBALL_MAX_VERT + 1e-6, "FB vert capped");
        check(fbNear.damage <= ClassicMechanics.FIREBALL_SELF_MAX_DMG + 1e-6, "FB self damage <= 3 HP");
        ClassicMechanics.BlastVelocity fbOut = ClassicMechanics.computeBlastVelocity(true, 4.0, 0.0, 0.0, true);
        check(!fbOut.hit, "FB outside 3.8 radius has 0 effect");

        ClassicMechanics.BlastVelocity fbMid = ClassicMechanics.computeBlastVelocity(true, 2.0, 0.0, 0.0, true);
        check(fbMid.vx < fbNear.vx && fbMid.vy < fbNear.vy, "FB linear falloff decreases with distance");

        // 3. TNT countdown labels
        check(ClassicMechanics.tntCountdownLabel(50).startsWith("\u00a7a\u00a7l2.5s"), "TNT label 2.5s green");
        check(ClassicMechanics.tntCountdownLabel(30).startsWith("\u00a7e\u00a7l1.5s"), "TNT label 1.5s yellow");
        check(ClassicMechanics.tntCountdownLabel(20).startsWith("\u00a76\u00a7l1.0s"), "TNT label 1.0s gold");
        check(ClassicMechanics.tntCountdownLabel(10).startsWith("\u00a7c\u00a7l0.5s"), "TNT label 0.5s red");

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
