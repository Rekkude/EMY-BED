package io.recodex.bedwars.platform;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Deterministic unit tests for PrelobbyBorderBuilder. */
public final class PrelobbyBorderBuilderTest {
    private static int checks = 0;

    private static void ok(boolean cond, String msg) {
        checks++;
        if (!cond) throw new AssertionError("FAIL: " + msg);
    }

    private static final class MockWorld implements PrelobbyBorderBuilder.BlockQuery {
        final Map<PrelobbyBorderBuilder.Coord, String> blocks = new HashMap<>();

        void set(int x, int y, int z, String type) {
            blocks.put(new PrelobbyBorderBuilder.Coord(x, y, z), type);
        }

        String get(int x, int y, int z) {
            return blocks.getOrDefault(new PrelobbyBorderBuilder.Coord(x, y, z), "AIR");
        }

        @Override public boolean isAir(int x, int y, int z) { return "AIR".equals(get(x, y, z)); }
        @Override public boolean isSolidFloor(int x, int y, int z) {
            String t = get(x, y, z);
            return "STONE".equals(t) || "WOOL".equals(t);
        }
        @Override public boolean isCarpet(int x, int y, int z) { return "CARPET".equals(get(x, y, z)); }
    }

    public static void main(String[] args) {
        // 3x3 irregular floor at Y=64 (walkable standY=65) with carpet and +1 step at (2,65,0)
        MockWorld w = new MockWorld();
        for (int x = -1; x <= 1; x++) {
            for (int z = -1; z <= 1; z++) {
                w.set(x, 64, z, "STONE");
            }
        }
        w.set(0, 65, 0, "CARPET");
        w.set(2, 65, 0, "WOOL"); // +1 step should NOT be blocked!
        w.set(-2, 65, 0, "WOOL"); // decorative block on perimeter must NOT be overwritten

        List<PrelobbyBorderBuilder.Coord> barriers = PrelobbyBorderBuilder.computeContourBarriers(
            w, 0, 65, 0, 10, 3, 500
        );
        ok(!barriers.isEmpty(), "generates contour barriers");

        // 0 decorative blocks overwritten
        for (PrelobbyBorderBuilder.Coord c : barriers) {
            ok(w.isAir(c.x, c.y, c.z), "never overwrites non-AIR block at " + c.x + "," + c.y + "," + c.z);
        }
        // Step +1 at (2,65,0) is walkable (NOT in barriers)
        ok(!barriers.contains(new PrelobbyBorderBuilder.Coord(2, 66, 0)), "does not block +1 step");
        // Perimeter corner diagonal (2, 65, 2) IS guarded with 3-high wall
        ok(barriers.contains(new PrelobbyBorderBuilder.Coord(2, 65, 2)), "guards diagonal corner y+0");
        ok(barriers.contains(new PrelobbyBorderBuilder.Coord(2, 67, 2)), "guards diagonal corner y+2 (3 high)");

        // Iteration cap works safely
        List<PrelobbyBorderBuilder.Coord> capped = PrelobbyBorderBuilder.computeContourBarriers(
            w, 0, 65, 0, 10, 3, 1
        );
        ok(capped.size() < barriers.size(), "iteration cap limits work safely");

        System.out.println("PASS PrelobbyBorderBuilderTest " + checks + " assertions");
    }
}
