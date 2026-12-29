package io.recodex.bedwars.platform;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/** Deterministic unit tests verifying the exact layer-by-layer Glass Penthouse geometry. */
public final class PenthousePrelobbyBuilderTest {
    private static int checks = 0;

    private static void ok(boolean cond, String msg) {
        checks++;
        if (!cond) throw new AssertionError("FAIL: " + msg);
    }

    private static String key(int dx, int dy, int dz) {
        return dx + "," + dy + "," + dz;
    }

    public static void main(String[] args) {
        List<PenthousePrelobbyBuilder.BlockSpec> blocks = PenthousePrelobbyBuilder.buildCasino(0, 95, 0);
        ok(!blocks.isEmpty(), "generates non-empty penthouse");

        Map<String, PenthousePrelobbyBuilder.BlockRole> grid = new HashMap<>();
        for (PenthousePrelobbyBuilder.BlockSpec b : blocks) {
            String k = key(b.dx, b.dy, b.dz);
            ok(!grid.containsKey(k), "no duplicate block at " + k);
            grid.put(k, b.role);

            // Only full solid cubes allowed (no BARRIER, CARPET, slab, stair, fence, pane)
            String m = b.role.modernMaterial;
            String lm = b.role.legacyMaterial;
            ok(!m.contains("BARRIER") && !m.contains("CARPET") && !m.contains("SLAB")
                && !m.contains("STAIRS") && !m.contains("FENCE") && !m.contains("PANE"),
                "modern material is full cube: " + m);
            ok(!lm.contains("BARRIER") && !lm.contains("CARPET") && !lm.contains("SLAB")
                && !lm.contains("STAIRS") && !lm.contains("FENCE") && !lm.contains("PANE"),
                "legacy material is full cube: " + lm);
            ok(b.dy >= -1 && b.dy <= 11, "dy within [-1, +11]");
        }

        // dy = -1: 13x13 hull minus 3x3 AIR opening under mirador
        for (int dx = -6; dx <= 6; dx++) {
            for (int dz = -6; dz <= 6; dz++) {
                PenthousePrelobbyBuilder.BlockRole r = grid.get(key(dx, -1, dz));
                if (Math.abs(dx) <= 1 && Math.abs(dz) <= 1) {
                    ok(r == null, "dy=-1 AIR under mirador at " + dx + "," + dz);
                } else if (Math.abs(dx) == 6 || Math.abs(dz) == 6) {
                    ok(r == PenthousePrelobbyBuilder.BlockRole.OSCURO, "dy=-1 dark hull border");
                } else {
                    ok(r == PenthousePrelobbyBuilder.BlockRole.CUARZO, "dy=-1 quartz hull interior");
                }
            }
        }

        // dy = 0: 13x13 completely flat solid floor with 3x3 glass mirador
        for (int dx = -6; dx <= 6; dx++) {
            for (int dz = -6; dz <= 6; dz++) {
                PenthousePrelobbyBuilder.BlockRole r = grid.get(key(dx, 0, dz));
                ok(r != null, "dy=0 solid floor at " + dx + "," + dz);
                if (Math.abs(dx) <= 1 && Math.abs(dz) <= 1) {
                    ok(r == PenthousePrelobbyBuilder.BlockRole.MIRADOR, "dy=0 3x3 mirador glass");
                }
            }
        }

        // dy = +1..+4: interior 11x11 completely AIR (except 4 pillars at +-5, +-5) & walls closed
        for (int dy = 1; dy <= 4; dy++) {
            for (int dx = -6; dx <= 6; dx++) {
                for (int dz = -6; dz <= 6; dz++) {
                    int ax = Math.abs(dx), az = Math.abs(dz);
                    PenthousePrelobbyBuilder.BlockRole r = grid.get(key(dx, dy, dz));
                    if (ax == 6 || az == 6) {
                        ok(r != null, "outer wall closed at " + dx + "," + dy + "," + dz);
                    } else if (ax == 5 && az == 5) {
                        ok(r == PenthousePrelobbyBuilder.BlockRole.CUARZO, "inner pillar quartz at " + dx + "," + dy + "," + dz);
                    } else {
                        ok(r == null, "interior AIR at " + dx + "," + dy + "," + dz);
                    }
                }
            }
        }

        // dy = +4 window accent pattern check (m >= 3 yellow, m <= 2 clear)
        ok(grid.get(key(6, 4, 3)) == PenthousePrelobbyBuilder.BlockRole.VENTANA_ACENTO, "dy=4 m=3 accent glass");
        ok(grid.get(key(6, 4, 2)) == PenthousePrelobbyBuilder.BlockRole.VENTANA_CLARA, "dy=4 m=2 clear glass");
        ok(grid.get(key(6, 2, 4)) == PenthousePrelobbyBuilder.BlockRole.VENTANA_ACENTO, "dy=2 m=4 accent glass");
        ok(grid.get(key(6, 2, 3)) == PenthousePrelobbyBuilder.BlockRole.VENTANA_CLARA, "dy=2 m=3 clear glass");

        // dy = +5: 15x15 closed roof with dark oak cornice and glass skylight
        for (int dx = -7; dx <= 7; dx++) {
            for (int dz = -7; dz <= 7; dz++) {
                int ax = Math.abs(dx), az = Math.abs(dz);
                PenthousePrelobbyBuilder.BlockRole r = grid.get(key(dx, 5, dz));
                if (ax >= 6 || az >= 6) {
                    ok(r == PenthousePrelobbyBuilder.BlockRole.CORNISA, "dy=5 cornice dark oak planks");
                } else if (ax == 5 || az == 5) {
                    ok(r == PenthousePrelobbyBuilder.BlockRole.CUARZO, "dy=5 inner frame quartz");
                } else {
                    ok(r == PenthousePrelobbyBuilder.BlockRole.VENTANA_CLARA, "dy=5 skylight glass");
                }
            }
        }

        // dy = +7..+10: 4 symmetric diagonal arches
        int[][] signs = {{1, 1}, {1, -1}, {-1, 1}, {-1, -1}};
        for (int step = 1; step <= 4; step++) {
            int dy = 6 + step;
            int k = 5 - step;
            PenthousePrelobbyBuilder.BlockRole expected = (dy == 7 || dy == 9)
                ? PenthousePrelobbyBuilder.BlockRole.LUZ
                : PenthousePrelobbyBuilder.BlockRole.ORO;
            for (int[] s : signs) {
                ok(grid.get(key(s[0] * k, dy, s[1] * k)) == expected, "arch inner role at dy=" + dy);
                ok(grid.get(key(s[0] * (k + 1), dy, s[1] * (k + 1))) == PenthousePrelobbyBuilder.BlockRole.CUARZO, "arch outer quartz at dy=" + dy);
            }
        }

        // dy = +11: 3x3 luminous crown
        int crownCount = 0;
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                PenthousePrelobbyBuilder.BlockRole r = grid.get(key(dx, 11, dz));
                ok(r == ((dx == 0 && dz == 0) ? PenthousePrelobbyBuilder.BlockRole.LUZ : PenthousePrelobbyBuilder.BlockRole.ORO),
                    "crown block at " + dx + "," + dz);
                crownCount++;
            }
        }
        ok(crownCount == 9, "crown has 9 blocks");

        // Mode routing & fall rescue checks
        ok(PenthousePrelobbyBuilder.usesPenthouse(true, "blitz_casino_4t"), "casino uses penthouse");
        ok(PenthousePrelobbyBuilder.usesPenthouse(true, "demo_blitz"), "demo_blitz uses penthouse");
        ok(!PenthousePrelobbyBuilder.usesPenthouse(true, "blitz_citadel_8t"), "citadel keeps Sky Vault");
        ok(!PenthousePrelobbyBuilder.usesPenthouse(false, "classic_seasons_8t"), "classic does not use penthouse");
        ok(!PenthousePrelobbyBuilder.needsFallRescue(0.5, 96.0, 0.5, 0, 95, 0), "inside safe");
        ok(PenthousePrelobbyBuilder.needsFallRescue(0.5, 92.5, 0.5, 0, 95, 0), "below hull triggers rescue");
        ok(PenthousePrelobbyBuilder.needsFallRescue(9.0, 96.0, 0.5, 0, 95, 0), "outside cornice triggers rescue");

        // Exact block count sanity: 160 + 169 + 52 + 3*52 + 225 + 52 + 32 + 9 = 855
        ok(blocks.size() == 855, "exact block count expected 855, got " + blocks.size());

        System.out.println("PASS PenthousePrelobbyBuilderTest " + checks + " assertions (blocks=" + blocks.size() + ")");
    }
}
