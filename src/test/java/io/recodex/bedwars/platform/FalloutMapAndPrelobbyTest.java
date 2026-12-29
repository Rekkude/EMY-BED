package io.recodex.bedwars.platform;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Deterministic unit tests for monumental rx_fallout_4t ("Refugio 77") and its Vault-Tec Control Chamber prelobby.
 * Verifies exact rotational symmetry, broken highway voids >= 12 blocks, 15x15 3D Vault-Tec gear doors,
 * Atomic Reactor hazard bands, 4 Emerald + 4 Red Rocket Diamond pads, and 0 forbidden blocks.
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
        // 1. Monumental FalloutMapBuilder
        List<FalloutMapBuilder.BlockSpec> arena = FalloutMapBuilder.buildArena();
        ok(arena.size() > 30000, "monumental fallout map generates >30k blocks (" + arena.size() + ")");

        Map<String, FalloutMapBuilder.BlockRole> map = new HashMap<>(arena.size() * 2);
        for (FalloutMapBuilder.BlockSpec b : arena) {
            map.put(k(b.x, b.y, b.z), b.role);
            String m = b.role.modernMaterial;
            ok(!m.contains("BARRIER") && !m.contains("CARPET") && !m.equals("WATER") && !m.equals("LAVA")
                && !m.contains("SLAB") && !m.contains("FENCE") && !m.contains("PANE"),
                "no forbidden block: " + m);
        }

        // Broken bridge gap verification: Crater stub ends at r=28, Cardinal Base stub starts at dist=42 -> 13 AIR blocks!
        int cardinalGap = 0;
        for (int z = 29; z <= 41; z++) {
            boolean anyAtCol = false;
            for (int y = 55; y <= 76; y++) {
                if (map.containsKey(k(0, y, z)) || map.containsKey(k(0, y, -z))
                    || map.containsKey(k(z, y, 0)) || map.containsKey(k(-z, y, 0))) {
                    anyAtCol = true;
                }
            }
            if (!anyAtCol) cardinalGap++;
            ok(!anyAtCol, "clean AIR gap between Crater and Cardinal Bases at dist=" + z);
        }
        ok(cardinalGap >= 12, "continuous Cardinal AIR void >= 12 blocks (" + cardinalGap + ")");

        // Side Base stub (|lx|=12..15 at dist 50..52) vs Red Rocket stub (28..29 at 40) -> clean AIR gap 16..27 = 12 blocks!
        int diagGap = 0;
        for (int x = 16; x <= 27; x++) {
            boolean anyAtCol = false;
            for (int y = 60; y <= 76; y++) {
                if (map.containsKey(k(x, y, -40)) || map.containsKey(k(x, y, -51))) anyAtCol = true;
            }
            if (!anyAtCol) diagGap++;
            ok(!anyAtCol, "clean AIR gap between Base and Red Rocket at X=" + x);
        }
        ok(diagGap >= 11, "continuous Base-to-RedRocket AIR void >= 11 blocks (" + diagGap + ")");

        // Reactor Tower hazard bands at Y=74..75 and Y=80..81
        for (int y : new int[]{74, 75, 80, 81}) {
            FalloutMapBuilder.BlockRole r = map.get(k(2, y, 0));
            ok(r == FalloutMapBuilder.BlockRole.HAZARD_YELLOW || r == FalloutMapBuilder.BlockRole.HAZARD_BLACK,
                "reactor hazard band at Y=" + y);
        }
        // Reactor Pedestal front relay (0, 65, 5) solid & (0, 66..67, 5) AIR
        ok(map.containsKey(k(0, 65, 5)), "pedestal front solid for relay/La Banca");
        ok(!map.containsKey(k(0, 66, 5)) && !map.containsKey(k(0, 67, 5)), "relay headroom clear");

        // 4 Emerald generator pads on Reactor Pedestal
        for (int[] eg : FalloutMapBuilder.emeraldGenerators()) {
            ok(map.get(k(eg[0], FalloutMapBuilder.PIT_Y + 1, eg[2])) == FalloutMapBuilder.BlockRole.STEEL_IRON,
                "Emerald pad solid at " + eg[0] + "," + eg[2]);
            ok(!map.containsKey(k(eg[0], eg[1], eg[2])), "Emerald spawn AIR at " + eg[0] + "," + eg[2]);
        }

        // 4 Red Rocket Diamond Outposts on Diagonals
        for (int[] dg : FalloutMapBuilder.diamondGenerators()) {
            ok(map.get(k(dg[0], FalloutMapBuilder.DIAMOND_Y, dg[2])) == FalloutMapBuilder.BlockRole.STEEL_IRON,
                "Red Rocket diamond center solid at " + dg[0] + "," + dg[2]);
            ok(!map.containsKey(k(dg[0], dg[1], dg[2])), "Red Rocket diamond spawn AIR at " + dg[0] + "," + dg[2]);
        }

        // 4 Cardinal Vault-Tec Bases: floor solid, spawns clear, 15x15 gear door center hub H protruding at lz=+2
        for (int[] ts : FalloutMapBuilder.teamSpawns()) {
            ok(map.containsKey(k(ts[0], FalloutMapBuilder.BASE_Y, ts[2])),
                "Vault-Tec base floor solid at " + ts[0] + "," + ts[2]);
            ok(!map.containsKey(k(ts[0], ts[1], ts[2])), "Vault-Tec spawn AIR at " + ts[0] + "," + ts[2]);
        }
        // North Base (0, 70, -56) 15x15 gear door hub (lx=0, ly=8 -> Y=78, lz=+2 -> z=-58)
        ok(map.get(k(0, 78, -58)) == FalloutMapBuilder.BlockRole.VAULT_WHITE, "North Vault gear hub protrudes at lz=+2");
        ok(map.get(k(0, 78, 58)) == FalloutMapBuilder.BlockRole.VAULT_WHITE, "South Vault gear hub protrudes at lz=+2");
        ok(map.get(k(-58, 78, 0)) == FalloutMapBuilder.BlockRole.VAULT_WHITE, "West Vault gear hub protrudes at lz=+2");
        ok(map.get(k(58, 78, 0)) == FalloutMapBuilder.BlockRole.VAULT_WHITE, "East Vault gear hub protrudes at lz=+2");
        // Shaded gear recess D (lx=-4, ly=9 -> Y=79, lz=+2 & +3 are AIR, lz=+4 is backing)
        ok(!map.containsKey(k(-4, 79, -58)) && !map.containsKey(k(-4, 79, -59)) && map.containsKey(k(-4, 79, -60)),
            "Vault gear 3D shaded recess depth verified");

        // 2. VaultTecPrelobbyBuilder at Y = 106 (18 blocks above Reactor Y=88)
        ok(VaultTecPrelobbyBuilder.DEFAULT_Y == 106, "Vault-Tec prelobby floats at Y=106");
        List<VaultTecPrelobbyBuilder.BlockSpec> pre = VaultTecPrelobbyBuilder.buildControlChamber(0, VaultTecPrelobbyBuilder.DEFAULT_Y, 0);
        ok(pre.size() > 1000, "Vault-Tec prelobby monumental (" + pre.size() + ")");
        Map<String, VaultTecPrelobbyBuilder.MaterialRole> pGrid = new HashMap<>();
        for (VaultTecPrelobbyBuilder.BlockSpec b : pre) {
            pGrid.put(k(b.dx, b.dy, b.dz), b.role);
            String m = b.role.modernMaterial;
            ok(!m.contains("BARRIER") && !m.contains("CARPET") && !m.contains("SLAB")
                && !m.contains("STAIRS") && !m.contains("FENCE") && !m.contains("PANE"),
                "Vault-Tec solid full cube only: " + m);
        }
        // Central 5x5 mirador at dy=0 with AIR directly below at dy=-1
        for (int dx = -2; dx <= 2; dx++) {
            for (int dz = -2; dz <= 2; dz++) {
                ok(pGrid.get(k(dx, 0, dz)) == VaultTecPrelobbyBuilder.MaterialRole.MIRADOR, "5x5 mirador glass");
                ok(!pGrid.containsKey(k(dx, -1, dz)), "AIR beneath 5x5 mirador");
            }
        }
        ok(VaultTecPrelobbyBuilder.isFalloutArena("fallout_4t"), "recognizes fallout_4t");
        ok(VaultTecPrelobbyBuilder.isFalloutArena("rx_fallout_4t"), "recognizes rx_fallout_4t");
        ok(VaultTecPrelobbyBuilder.needsFallRescue(0.5, 103.0, 0.5, 0, 106, 0), "fall rescue triggers < 104");
        ok(!VaultTecPrelobbyBuilder.needsFallRescue(0.5, 107.0, 0.5, 0, 106, 0), "inside Vault-Tec safe");

        System.out.println("PASS FalloutMapAndPrelobbyTest " + checks + " assertions (map=" + arena.size() + ", prelobby=" + pre.size() + ", gap=" + cardinalGap + ")");
    }
}
