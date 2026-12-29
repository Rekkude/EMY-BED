package io.recodex.bedwars.platform;

import java.util.*;

public final class FractureEventsTest {
    private static int assertions = 0;

    private static void check(boolean cond, String msg) {
        if (!cond) throw new AssertionError("FAIL: " + msg);
        assertions++;
    }

    public static void main(String[] args) {
        FractureEvents fe = new FractureEvents();

        // 1. Rotation cycle & 10s advance warning (95s first start, 105s interval)
        fe.configureArena("fracture_rift_4t", false);
        check(fe.advance("fracture_rift_4t", 84).warnEvent == null, "no warn before 10s window");
        FractureEvents.TickAction w1 = fe.advance("fracture_rift_4t", 85);
        check(w1.warnEvent == FractureEvents.EventType.RIFT_COLLAPSE, "warn RIFT_COLLAPSE at 85s");
        check(fe.advance("fracture_rift_4t", 86).warnEvent == null, "warn emitted only once");

        FractureEvents.TickAction s1 = fe.advance("fracture_rift_4t", 95);
        check(s1.startEvent == FractureEvents.EventType.RIFT_COLLAPSE, "RIFT_COLLAPSE starts at 95s");
        check(s1.activeEvent == FractureEvents.EventType.RIFT_COLLAPSE, "RIFT_COLLAPSE active");
        check(s1.remainingSeconds == 25, "RIFT_COLLAPSE lasts 25s");
        check(s1.collapseWaveIndex == 0, "wave 0 triggers at start");

        FractureEvents.TickAction e1 = fe.advance("fracture_rift_4t", 120);
        check(e1.endEvent == FractureEvents.EventType.RIFT_COLLAPSE, "RIFT_COLLAPSE ends at 120s");
        check(fe.activeEvent("fracture_rift_4t") == null, "idle after RIFT_COLLAPSE");

        // Second event: SHARD_RAIN at 120 + 105 = 225s (warn at 215s)
        check(fe.advance("fracture_rift_4t", 215).warnEvent == FractureEvents.EventType.SHARD_RAIN, "warn SHARD_RAIN at 215s");
        FractureEvents.TickAction s2 = fe.advance("fracture_rift_4t", 225);
        check(s2.startEvent == FractureEvents.EventType.SHARD_RAIN && s2.dropShards, "SHARD_RAIN starts & drops shards");
        check(!fe.advance("fracture_rift_4t", 227).dropShards, "no duplicate shard drop within 4s");
        check(fe.advance("fracture_rift_4t", 229).dropShards, "shard drops again after 4s");
        check(fe.advance("fracture_rift_4t", 245).endEvent == FractureEvents.EventType.SHARD_RAIN, "SHARD_RAIN ends at 245s");

        // Third event: VOID_PULSE at 245 + 105 = 350s (warn at 340s) — Doble Grieta active (>= 300s)
        check(fe.advance("fracture_rift_4t", 340).warnEvent == FractureEvents.EventType.VOID_PULSE, "warn VOID_PULSE at 340s");
        FractureEvents.TickAction s3 = fe.advance("fracture_rift_4t", 350);
        check(s3.startEvent == FractureEvents.EventType.VOID_PULSE && s3.remainingSeconds == 15, "VOID_PULSE starts 15s");
        check(s3.doubleRift && s3.secondaryEvent == FractureEvents.EventType.SHARD_RAIN, "Doble Grieta pairs VOID_PULSE with SHARD_RAIN");
        check(fe.advance("fracture_rift_4t", 365).endEvent == FractureEvents.EventType.VOID_PULSE, "VOID_PULSE ends at 365s");

        // Fourth event: ABYSS_WIND at 365 + 105 = 470s (warn at 460s)
        check(fe.advance("fracture_rift_4t", 460).warnEvent == FractureEvents.EventType.ABYSS_WIND, "advances to ABYSS_WIND");
        check(FractureEvents.EventType.values().length == 7, "7 FRACTURE events registered");
        check(FractureEvents.countdownColor(12) == BossBarService.Color.PURPLE, "countdown > 10s purple");
        check(FractureEvents.countdownColor(8) == BossBarService.Color.YELLOW, "countdown 6..10s yellow");
        check(FractureEvents.countdownColor(3) == BossBarService.Color.RED, "countdown <= 5s red");

        // 2. Fast events modifier interval
        fe.configureArena("fast_test", true);
        check(fe.advance("fast_test", 50).warnEvent == FractureEvents.EventType.RIFT_COLLAPSE, "fast warn at 50s");
        check(fe.advance("fast_test", 60).startEvent == FractureEvents.EventType.RIFT_COLLAPSE, "fast start at 60s");

        // 3. RIFT_COLLAPSE eligibility & exact snapshot/restore
        List<double[]> cornerIslands = Arrays.asList(
            new double[]{-32, -35}, new double[]{35, -32}, new double[]{32, 35}, new double[]{-35, 32}
        );
        check(!FractureEvents.isCollapsibleCell(0, 64, 0, cornerIslands, 11.0, true), "core center protected");
        check(!FractureEvents.isCollapsibleCell(18, 64, 0, cornerIslands, 11.0, true), "r<=20 protected");
        check(!FractureEvents.isCollapsibleCell(0, 64, -35, cornerIslands, 11.0, true), "north checkpoint protected");
        check(!FractureEvents.isCollapsibleCell(-32, 67, -35, cornerIslands, 11.0, true), "blue bed protected");
        check(!FractureEvents.isCollapsibleCell(-28, 65, -39, cornerIslands, 11.0, true), "blue forge protected");
        check(FractureEvents.isCollapsibleCell(-14, 64, -35, cornerIslands, 11.0, true), "broken L-bridge fragment eligible");
        check(FractureEvents.isCollapsibleCell(-41, 64, -10, cornerIslands, 11.0, true), "outer flank arc eligible");
        check(!FractureEvents.isCollapsibleCell(-14, 64, -35, cornerIslands, 11.0, false), "air skipped");

        fe.saveBlock("fracture_rift_4t", new FractureEvents.BlockSnapshot(-14, 64, -35, "DEEPSLATE_BRICKS", "minecraft:deepslate_bricks", (byte) 0, 0));
        fe.saveBlock("fracture_rift_4t", new FractureEvents.BlockSnapshot(-14, 64, -35, "AMETHYST_BLOCK", "minecraft:amethyst_block", (byte) 0, 0));
        fe.saveBlock("fracture_rift_4t", new FractureEvents.BlockSnapshot(-41, 64, -10, "COBBLED_DEEPSLATE", "minecraft:cobbled_deepslate", (byte) 0, 1));
        check(fe.savedBlocks("fracture_rift_4t").size() == 2, "duplicate block coords ignored");
        List<FractureEvents.BlockSnapshot> restored = fe.popRestoreAll("fracture_rift_4t");
        check(restored.size() == 2 && "DEEPSLATE_BRICKS".equals(restored.get(0).materialName), "exact first snapshot preserved");
        check("COBBLED_DEEPSLATE".equals(restored.get(1).materialName) && restored.get(1).x == -41, "second snapshot preserved");
        check(fe.savedBlocks("fracture_rift_4t").isEmpty(), "restore clears saved list");

        // 4. SHARD_RAIN balanced rewards & spawn points
        int emeralds = 0, golds = 0;
        for (int i = 0; i < 100; i++) {
            FractureEvents.ShardReward r = FractureEvents.rollShardReward(i);
            if (r == FractureEvents.ShardReward.EMERALD_1) emeralds++;
            else golds++;
        }
        check(emeralds == 25 && golds == 75, "balanced 25% emerald / 75% gold");
        check(FractureEvents.shardSpawnPoints().length == 8, "4 core quadrants + 4 checkpoints");

        // 5. VOID_PULSE radius & 1.8.8 fall reduction + cleanup
        check(FractureEvents.isInsideVoidPulse(0, 0), "center inside void pulse");
        check(FractureEvents.isInsideVoidPulse(22, 0), "r=22 boundary inside");
        check(!FractureEvents.isInsideVoidPulse(23, 0), "r=23 outside");
        check(FractureEvents.fallDamageMultiplier(true, true) == FractureEvents.FALL_DAMAGE_FACTOR_1_8, "fall damage reduced in pulse");
        check(FractureEvents.fallDamageMultiplier(true, false) == 1.0, "no reduction outside core");
        check(FractureEvents.fallDamageMultiplier(false, true) == 1.0, "no reduction when inactive");
        UUID u = UUID.randomUUID();
        fe.setVoidPulseProtected(u, true);
        check(fe.isVoidPulseProtected(u), "void pulse flag set");
        fe.setVoidPulseProtected(u, false);
        check(!fe.isVoidPulseProtected(u), "void pulse flag cleared");

        // 6. demo_fracture compatibility (small 2-team map: island bases inside r<=20 stay untouched)
        List<double[]> demoBases = Arrays.asList(new double[]{0, -18}, new double[]{0, 18});
        check(!FractureEvents.isCollapsibleCell(0, 64, -18, demoBases, 11.0, true), "demo_fracture base untouched");
        fe.clearArena("fracture_rift_4t");
        check(fe.activeEvent("fracture_rift_4t") == null, "clearArena resets state");

        System.out.println("PASS FractureEventsTest " + assertions + " assertions");
    }
}
