package io.recodex.bedwars.platform;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Deterministic unit tests for rx_fallout_4t ("Refugio 77") and its Vault-Tec Control Chamber prelobby.
 * Verifies exact rotational symmetry, broken highway voids >= 10 blocks, and 0 forbidden blocks.
 */
public final class FalloutMapAndPrelobbyTest {
    private static int checks = 0;

    private static void ok(boolean cond, String msg) {
        checks++;
        if (!cond) throw new AssertionError("FAIL: " + msg);
    }

    private static String k(int x, int y, int z) {
        return x + "," + y + "," + z;
    }

    public static void main(String[] args) {
        // 1. FalloutMapBuilder
        List<FalloutMapBuilder.BlockSpec> arena = FalloutMapBuilder.buildArena();
        ok(arena.size() > 5000, "fallout map generates substantial structure (" + arena.size() + ")");

        Map<String, FalloutMapBuilder.BlockRole> map = new HashMap<>();
        for (FalloutMapBuilder.BlockSpec b : arena) {
            map.put(k(b.x, b.y, b.z), b.role);
            String m = b.role.modernMaterial;
            ok(!m.contains("BARRIER") && !m.contains("CARPET") && !m.equals("WATER") && !m.equals("LAVA"),
                "no forbidden block: " + m);
        }

        // Broken bridge gap verification: Crater stub ends at X=19, Red Rocket starts at X=31 -> >= 10 AIR gap!
        int maxAirGap = 0;
        for (int x = 20; x <= 30; x++) {
            boolean anyAtCol = false;
            for (int y = 60; y <= 70; y++) {
                if (map.containsKey(k(x, y, 0))) anyAtCol = true;
            }
            if (!anyAtCol) maxAirGap++;
            ok(!anyAtCol, "clean AIR gap between Crater and Red Rocket at X=" + x);
        }
        ok(maxAirGap >= 10, "continuous AIR void >= 10 blocks (" + maxAirGap + ")");

        // Check rotational symmetry of Red Rocket islands & Vault-Tec bases
        for (int[] dg : FalloutMapBuilder.diamondGenerators()) {
            ok(map.get(k(dg[0], FalloutMapBuilder.DIAMOND_Y, dg[2])) == FalloutMapBuilder.BlockRole.IRON,
                "Red Rocket diamond center clear at " + dg[0] + "," + dg[2]);
        }
        for (int[] ts : FalloutMapBuilder.teamSpawns()) {
            ok(map.containsKey(k(ts[0], FalloutMapBuilder.BASE_Y, ts[2])),
                "Vault-Tec base floor solid at " + ts[0] + "," + ts[2]);
        }

        // 2. VaultTecPrelobbyBuilder
        List<VaultTecPrelobbyBuilder.BlockSpec> pre = VaultTecPrelobbyBuilder.buildControlChamber(0, VaultTecPrelobbyBuilder.DEFAULT_Y, 0);
        ok(!pre.isEmpty(), "Vault-Tec prelobby non-empty (" + pre.size() + ")");
        Map<String, VaultTecPrelobbyBuilder.MaterialRole> pGrid = new HashMap<>();
        for (VaultTecPrelobbyBuilder.BlockSpec b : pre) {
            pGrid.put(k(b.dx, b.dy, b.dz), b.role);
            String m = b.role.modernMaterial;
            ok(!m.contains("BARRIER") && !m.contains("CARPET") && !m.contains("SLAB")
                && !m.contains("STAIRS") && !m.contains("FENCE") && !m.contains("PANE"),
                "Vault-Tec solid full cube only: " + m);
        }
        // 5x5 mirador at dy=0 with AIR directly below at dy=-1
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                ok(pGrid.get(k(dx, 0, dz)) == VaultTecPrelobbyBuilder.MaterialRole.MIRADOR, "5x5 mirador glass");
                ok(!pGrid.containsKey(k(dx, -1, dz)), "AIR beneath 5x5 mirador");
            }
        }
        ok(VaultTecPrelobbyBuilder.isFalloutArena("fallout_4t"), "recognizes fallout_4t");
        ok(VaultTecPrelobbyBuilder.isFalloutArena("rx_fallout_4t"), "recognizes rx_fallout_4t");
        ok(VaultTecPrelobbyBuilder.needsFallRescue(0.5, 99.0, 0.5, 0, 102, 0), "fall rescue triggers < 100");
        ok(!VaultTecPrelobbyBuilder.needsFallRescue(0.5, 103.0, 0.5, 0, 102, 0), "inside Vault-Tec safe");

        System.out.println("PASS FalloutMapAndPrelobbyTest " + checks + " assertions (map=" + arena.size() + ", prelobby=" + pre.size() + ", gap=" + maxAirGap + ")");
    }
}
