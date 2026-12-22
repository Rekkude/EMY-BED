package io.recodex.bedwars.defense;

import io.recodex.bedwars.platform.defense.SmartDefense;
import io.recodex.bedwars.platform.studio.Vec3i;
import java.util.*;

/** Standalone unit tests for EMY Smart Defense (8-block classic shell). */
public final class SmartDefenseTest {
    private static int assertions;

    private static void check(boolean cond, String msg) {
        assertions++;
        if (!cond) throw new AssertionError("FAIL: " + msg);
    }

    public static void main(String[] args) {
        Vec3i foot = new Vec3i(10, 64, 10);

        // 1. All 4 facings yield exactly 8 unique blocks
        for (SmartDefense.Facing f : SmartDefense.Facing.values()) {
            List<Vec3i> shell = SmartDefense.classicShell(foot, f);
            check(shell.size() == 8, "shell size 8 for " + f);
            check(new HashSet<>(shell).size() == 8, "shell blocks unique for " + f);
        }

        for(SmartDefense.Facing facing:SmartDefense.Facing.values()){
            List<Vec3i> cells=SmartDefense.classicShell(foot,facing);
            for(int mask=0;mask<256;mask++){
                Set<Vec3i> filled=new HashSet<>();
                for(int bit=0;bit<8;bit++)if((mask&(1<<bit))!=0)filled.add(cells.get(bit));
                int missing=8-filled.size();
                SmartDefense.BuildPlan exact=SmartDefense.planClassic(foot,facing,filled,true,false,missing);
                check(exact.requiredMaterials==missing&&exact.reservedMaterials==missing,"all partial shell costs");
                check(Collections.disjoint(exact.missing,filled),"never overwrite manual blocks");
                if(missing>0)check(!SmartDefense.planClassic(foot,facing,filled,true,false,missing-1).executable(),"no partial underfunded build");
            }
        }
        // 2. Hybrid manual + auto: 3 manual blocks placed -> only 5 missing & charged
        List<Vec3i> northShell = SmartDefense.classicShell(foot, SmartDefense.Facing.NORTH);
        Set<Vec3i> occupied = new HashSet<>(northShell.subList(0, 3));
        SmartDefense.BuildPlan plan = SmartDefense.planClassic(foot, SmartDefense.Facing.NORTH, occupied, true, false, 12);
        check(plan.executable(), "plan executable");
        check(plan.alreadyProtected == 3, "3 blocks already placed manually");
        check(plan.requiredMaterials == 5, "only 5 blocks charged/built");
        check(plan.reservedMaterials == 5, "5 materials reserved");
        check(plan.refundMaterials == 7, "exact refund of 7 unused materials");

        // 3. Insufficient materials blocks execution with exact refund
        SmartDefense.BuildPlan poor = SmartDefense.planClassic(foot, SmartDefense.Facing.NORTH, occupied, true, false, 3);
        check(!poor.executable(), "insufficient materials blocked");
        check(poor.refundMaterials == 3, "no materials deducted on failure");

        // 4. Destroyed bed or under-attack blocks auto build
        SmartDefense.BuildPlan dead = SmartDefense.planClassic(foot, SmartDefense.Facing.NORTH, occupied, false, false, 20);
        check(!dead.executable(), "cannot rebuild destroyed bed");
        SmartDefense.BuildPlan attacked = SmartDefense.planClassic(foot, SmartDefense.Facing.NORTH, occupied, true, true, 20);
        check(!attacked.executable(), "cannot auto-repair while under attack");

        // 5. Budgeted tick slicing
        Deque<Vec3i> queue = new ArrayDeque<>(plan.missing);
        List<Vec3i> s1 = SmartDefense.popSlice(queue, 2);
        List<Vec3i> s2 = SmartDefense.popSlice(queue, 2);
        List<Vec3i> s3 = SmartDefense.popSlice(queue, 2);
        check(s1.size() == 2 && s2.size() == 2 && s3.size() == 1 && queue.isEmpty(), "budgeted queue drains cleanly");

        System.out.println("PASS SmartDefenseTest " + assertions + " assertions");
    }
}
