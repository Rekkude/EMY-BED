package io.recodex.bedwars.platform;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Deterministic unit tests for TeamChestPlacer and FalloutMapBuilder chest coordinates.
 */
public final class TeamChestAuditAndPlacerTest {
    private static int passed = 0;

    private static void check(boolean cond, String msg) {
        if (!cond) throw new AssertionError("FAIL: " + msg);
        passed++;
    }

    private static TeamChestPlacer.SolidProbe flatFloorProbe(final int floorY, final Set<String> blocked) {
        return new TeamChestPlacer.SolidProbe() {
            @Override
            public boolean isSolid(int x, int y, int z) {
                if (y == floorY) return true;
                return blocked.contains(HologramLayout.cellKey(x, y, z));
            }

            @Override
            public boolean isAir(int x, int y, int z) {
                return y > floorY && !blocked.contains(HologramLayout.cellKey(x, y, z));
            }
        };
    }

    public static void main(String[] args) {
        // 1. Facing toward target + 1.8.8 legacy data bytes
        check(TeamChestPlacer.facingToward(0.5, 0.5, 0.5, -5.5) == TeamChestPlacer.Facing.NORTH, "north facing");
        check(TeamChestPlacer.facingToward(0.5, 0.5, 0.5, 5.5) == TeamChestPlacer.Facing.SOUTH, "south facing");
        check(TeamChestPlacer.facingToward(0.5, 0.5, -5.5, 0.5) == TeamChestPlacer.Facing.WEST, "west facing");
        check(TeamChestPlacer.facingToward(0.5, 0.5, 5.5, 0.5) == TeamChestPlacer.Facing.EAST, "east facing");
        check(TeamChestPlacer.Facing.NORTH.legacyData == 2, "NORTH=2");
        check(TeamChestPlacer.Facing.SOUTH.legacyData == 3, "SOUTH=3");
        check(TeamChestPlacer.Facing.WEST.legacyData == 4, "WEST=4");
        check(TeamChestPlacer.Facing.EAST.legacyData == 5, "EAST=5");

        // 2. Corridor check avoids blocking direct spawn -> bed path
        check(TeamChestPlacer.onCorridor(0.5, 3.5, 0.5, 0.5, 0.5, 8.5, 1.15), "point on corridor");
        check(!TeamChestPlacer.onCorridor(4.5, 3.5, 0.5, 0.5, 0.5, 8.5, 1.15), "point off corridor");

        // 3. Fresh pair placement: solid floor, air above, outside corridor, facing spawn, >= 2 from bed
        Set<String> blocked = new HashSet<>();
        TeamChestPlacer.SolidProbe probe = flatFloorProbe(63, blocked);
        List<TeamChestPlacer.BlockPos> npcs = Arrays.asList(
                new TeamChestPlacer.BlockPos(3, 64, 0),
                new TeamChestPlacer.BlockPos(-3, 64, 0)
        );
        TeamChestPlacer.PairResult pr = TeamChestPlacer.findPair(
                0, 64, 0,
                0, 8,
                0, -4,
                npcs,
                Collections.<String>emptySet(),
                null,
                null,
                probe
        );
        check(pr.chest != null, "chest placed");
        check(pr.enderChest != null, "ender placed");
        check(!pr.chest.pos.equals(pr.enderChest.pos), "chest and ender distinct");
        check(probe.isSolid(pr.chest.pos.x, pr.chest.pos.y - 1, pr.chest.pos.z), "chest floor solid");
        check(probe.isAir(pr.chest.pos.x, pr.chest.pos.y + 1, pr.chest.pos.z), "chest lid clear");
        check(probe.isSolid(pr.enderChest.pos.x, pr.enderChest.pos.y - 1, pr.enderChest.pos.z), "ender floor solid");
        check(probe.isAir(pr.enderChest.pos.x, pr.enderChest.pos.y + 1, pr.enderChest.pos.z), "ender lid clear");
        check(!TeamChestPlacer.onCorridor(pr.chest.pos.x + 0.5, pr.chest.pos.z + 0.5, 0.5, 0.5, 0.5, 8.5, 1.15), "chest off corridor");
        check(!TeamChestPlacer.onCorridor(pr.enderChest.pos.x + 0.5, pr.enderChest.pos.z + 0.5, 0.5, 0.5, 0.5, 8.5, 1.15), "ender off corridor");

        // 4. Keep existing CHEST and avoid accidental double chest when placing missing ENDER_CHEST
        TeamChestPlacer.BlockPos keepC = new TeamChestPlacer.BlockPos(2, 64, 2);
        TeamChestPlacer.PairResult pr2 = TeamChestPlacer.findPair(
                0, 64, 0, 0, 8, 0, -4, npcs,
                Collections.singleton(keepC.key()), keepC, null, probe
        );
        check(pr2.chest != null && pr2.chest.pos.equals(keepC), "existing chest preserved");
        check(pr2.enderChest != null && !pr2.enderChest.pos.equals(keepC), "missing ender placed next to chest");
        int md = Math.abs(pr2.enderChest.pos.x - keepC.x) + Math.abs(pr2.enderChest.pos.z - keepC.z);
        check(md == 1, "ender adjacent to existing chest (safe pair, no double chest)");

        // 5. Avoid creating a double chest next to another existing normal CHEST
        TeamChestPlacer.BlockPos otherC = new TeamChestPlacer.BlockPos(2, 64, -2);
        TeamChestPlacer.PairResult pr3 = TeamChestPlacer.findPair(
                0, 64, 0, 0, 8, 0, -4, npcs,
                Collections.singleton(otherC.key()), null, null, probe
        );
        check(pr3.chest != null, "fresh chest placed with existing neighbor");
        int mdOther = Math.abs(pr3.chest.pos.x - otherC.x) + Math.abs(pr3.chest.pos.z - otherC.z);
        check(mdOther > 1, "no accidental double chest with existing chest");

        // 6. FalloutMapBuilder exposes 4/4 team chest & ender chest coordinates (adjacent safe pair)
        int[][] fc = FalloutMapBuilder.teamChestCoords();
        int[][] fe = FalloutMapBuilder.teamEnderChestCoords();
        check(fc.length == 4 && fe.length == 4, "fallout 4/4 chest pairs");
        for (int i = 0; i < 4; i++) {
            check(fc[i].length == 3 && fe[i].length == 3, "fallout coord tuple len=3");
            int dist = Math.abs(fc[i][0] - fe[i][0]) + Math.abs(fc[i][2] - fe[i][2]);
            check(fc[i][1] == fe[i][1] && dist == 1, "fallout chest/ender adjacent for team " + i);
        }

        System.out.println("TeamChestAuditAndPlacerTest: PASS (" + passed + " asserts)");
    }
}
