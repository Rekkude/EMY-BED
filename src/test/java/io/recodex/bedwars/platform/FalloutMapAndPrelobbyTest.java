package io.recodex.bedwars.platform;

import io.recodex.bedwars.core.Match;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Strict anti-simplification deterministic unit tests for monumental rx_fallout_4t
 * ("FALLOUT - Refugio 77", fusing Aerial Image A + Reactor Image B) and its
 * Vault-Tec Control Chamber prelobby at (0, 114, 0).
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
        // 1. Monumental FalloutMapBuilder (>= 40,000 blocks)
        List<FalloutMapBuilder.BlockSpec> arena = FalloutMapBuilder.buildArena();
        ok(arena.size() >= 40000, "monumental fallout map >= 40k blocks (" + arena.size() + ")");

        Map<String, FalloutMapBuilder.BlockRole> map = new HashMap<>(arena.size() * 2);
        int craterBlocks = 0, baseBlocks = 0, rocketBlocks = 0;
        int maxReactorY = 0, maxNorthDomeY = 0, maxRocketY = 0;
        for (FalloutMapBuilder.BlockSpec b : arena) {
            map.put(k(b.x, b.y, b.z), b.role);
            String m = b.role.modernMaterial;
            ok(!m.contains("BARRIER") && !m.contains("CARPET") && !m.equals("WATER") && !m.equals("LAVA")
                && !m.contains("SLAB") && !m.contains("FENCE") && !m.contains("PANE"),
                "no forbidden block: " + m);
            double r = Math.hypot(b.x, b.z);
            if (r <= 34.0) craterBlocks++;
            if (Math.abs(b.x) <= 3 && Math.abs(b.z) <= 3 && b.y > maxReactorY) maxReactorY = b.y;
            if (b.z <= -48 && Math.abs(b.x) <= 18 && b.y > maxNorthDomeY) maxNorthDomeY = b.y;
            if (b.x >= 30 && b.z >= 30) {
                rocketBlocks++;
                if (b.y > maxRocketY) maxRocketY = b.y;
            }
            if (Math.abs(b.x) >= 48 || Math.abs(b.z) >= 48) {
                if (Math.abs(b.x) <= 18 || Math.abs(b.z) <= 18) baseBlocks++;
            }
        }

        // Crater scale & multi-layer acid lagoon (Y=63..66)
        ok(FalloutMapBuilder.CRATER_RADIUS >= 25, "Crater R >= 25");
        ok(FalloutMapBuilder.MID_Y == 72 && FalloutMapBuilder.PIT_Y == 66, "Crater ring Y=72, pit Y=66");
        for (int y = 63; y <= 66; y++) {
            ok(map.containsKey(k(10, y, 10)), "Acid lagoon layer at Y=" + y);
        }
        ok(map.get(k(10, 66, 10)) == FalloutMapBuilder.BlockRole.ACID_GLASS_TOP, "Lime acid top at Y=66");
        ok(maxReactorY >= 92, "Reactor tower reaches >= Y=92 (" + maxReactorY + ")");

        // 2 thick diagonal hazard bands at Y=77..78 & Y=84..85
        for (int y : new int[]{77, 78, 84, 85}) {
            FalloutMapBuilder.BlockRole hr = map.get(k(2, y, 0));
            ok(hr == FalloutMapBuilder.BlockRole.HAZARD_YELLOW || hr == FalloutMapBuilder.BlockRole.HAZARD_BLACK,
                "reactor hazard band at Y=" + y);
        }
        // Reactor Pedestal relay (0, 67, 5) solid & (0, 68..69, 5) AIR
        ok(map.containsKey(k(0, 67, 5)), "pedestal front solid for relay/La Banca");
        ok(!map.containsKey(k(0, 68, 5)) && !map.containsKey(k(0, 69, 5)), "relay headroom clear");

        // 4 Emerald generator pads
        for (int[] eg : FalloutMapBuilder.emeraldGenerators()) {
            ok(map.get(k(eg[0], FalloutMapBuilder.PIT_Y + 1, eg[2])) == FalloutMapBuilder.BlockRole.STEEL_IRON,
                "Emerald pad solid at " + eg[0] + "," + eg[2]);
            ok(!map.containsKey(k(eg[0], eg[1], eg[2])), "Emerald spawn AIR at " + eg[0] + "," + eg[2]);
        }

        // Broken bridge gap verification: Crater stub ends at 33, Base stub starts at 50 -> 16 AIR blocks!
        int cardinalGap = 0;
        for (int d = 34; d <= 49; d++) {
            boolean anyAtCol = false;
            for (int y = 55; y <= 78; y++) {
                if (map.containsKey(k(0, y, d)) || map.containsKey(k(0, y, -d))
                    || map.containsKey(k(d, y, 0)) || map.containsKey(k(-d, y, 0))) anyAtCol = true;
            }
            if (!anyAtCol) cardinalGap++;
            ok(!anyAtCol, "clean AIR gap Crater<->Base at dist=" + d);
        }
        ok(cardinalGap >= 11, "continuous Cardinal AIR void >= 11 (" + cardinalGap + ")");

        // Base side stub (|lx|<=17 at dist ~61..63) vs Red Rocket stub (dist 32..35 at 48) -> clean AIR gap >= 12!
        int baseToRocketGap = 0;
        for (int x = 18; x <= 31; x++) {
            boolean anyAtCol = false;
            for (int y = 60; y <= 80; y++) {
                if (map.containsKey(k(x, y, -48)) || map.containsKey(k(x, y, -62))) anyAtCol = true;
            }
            if (!anyAtCol) baseToRocketGap++;
            ok(!anyAtCol, "clean AIR gap Base<->RedRocket at X=" + x);
        }
        ok(baseToRocketGap >= 11, "continuous Base<->RedRocket AIR void >= 11 (" + baseToRocketGap + ")");

        // 4 Red Rocket outposts: canopy, tower >= Y=89, cyan diamond pad
        ok(maxRocketY >= 89, "Red Rocket tower reaches >= Y=89 (" + maxRocketY + ")");
        for (int[] dg : FalloutMapBuilder.diamondGenerators()) {
            ok(map.get(k(dg[0], FalloutMapBuilder.DIAMOND_Y, dg[2])) == FalloutMapBuilder.BlockRole.GLASS_BLUE_PAD,
                "Red Rocket cyan diamond pad at " + dg[0] + "," + dg[2]);
            ok(!map.containsKey(k(dg[0], dg[1], dg[2])), "Red Rocket diamond spawn AIR");
        }

        // 4 Cardinal Vault-Tec Bases: rocky dome >= Y=91, 15x15 3-layer gear door, 2 team-colored stalls
        ok(maxNorthDomeY >= 91, "Vault-Tec rocky dome reaches >= Y=91 (" + maxNorthDomeY + ")");
        for (int[] ts : FalloutMapBuilder.teamSpawns()) {
            ok(map.containsKey(k(ts[0], FalloutMapBuilder.BASE_Y, ts[2])), "Base floor solid");
            ok(!map.containsKey(k(ts[0], ts[1], ts[2])), "Base spawn AIR");
        }
        // Vault-Tec gear door 3-layer depth on North Base (0, 72, -68)
        ok(map.get(k(0, 80, -70)) == FalloutMapBuilder.BlockRole.VAULT_WHITE, "North Vault hub protrudes at lz=+2");
        ok(map.get(k(0, 80, 70)) == FalloutMapBuilder.BlockRole.VAULT_WHITE, "South Vault hub protrudes at lz=+2");
        ok(map.get(k(-70, 80, 0)) == FalloutMapBuilder.BlockRole.VAULT_WHITE, "West Vault hub protrudes at lz=+2");
        ok(map.get(k(70, 80, 0)) == FalloutMapBuilder.BlockRole.VAULT_WHITE, "East Vault hub protrudes at lz=+2");
        ok(!map.containsKey(k(-4, 81, -70)) && !map.containsKey(k(-4, 81, -71)) && map.containsKey(k(-4, 81, -72)),
            "Vault gear 3-layer shaded recess depth verified");

        // Verify 2 team-colored stall canopies per team (ly=4 -> Y=76, shifted outward/forward lx=+-11, lz=-6)
        ok(map.get(k(-11, 76, -62)) == FalloutMapBuilder.BlockRole.TEAM_RED
            && map.get(k(11, 76, -62)) == FalloutMapBuilder.BlockRole.TEAM_RED, "North team RED canopies");
        ok(map.get(k(11, 76, 62)) == FalloutMapBuilder.BlockRole.TEAM_BLUE
            && map.get(k(-11, 76, 62)) == FalloutMapBuilder.BlockRole.TEAM_BLUE, "South team BLUE canopies");
        ok(map.get(k(-62, 76, 11)) == FalloutMapBuilder.BlockRole.TEAM_GREEN
            && map.get(k(-62, 76, -11)) == FalloutMapBuilder.BlockRole.TEAM_GREEN, "West team GREEN canopies");
        ok(map.get(k(62, 76, -11)) == FalloutMapBuilder.BlockRole.TEAM_YELLOW
            && map.get(k(62, 76, 11)) == FalloutMapBuilder.BlockRole.TEAM_YELLOW, "East team YELLOW canopies");

        // Polish assertions: ZERO STEEL_DARK speckles in cliff rock & 1-block wide yellow dashed line on Red Rocket!
        for (int ly = 2; ly <= 10; ly++) {
            for (int lx = 9; lx <= 12; lx++) {
                FalloutMapBuilder.BlockRole rr = map.get(k(lx, 72 + ly, -74));
                if (rr != null) {
                    ok(rr != FalloutMapBuilder.BlockRole.STEEL_DARK, "no STEEL_DARK speckles in cliff rock at " + lx + "," + (72 + ly));
                }
            }
        }
        // At Red Rocket (48, 72, -48), dx=+-1 off the center road MUST be ASPHALT_DARK (not yellow checker!)
        ok(map.get(k(48 + 1, 72, -48 - 7)) == FalloutMapBuilder.BlockRole.ASPHALT_DARK
            && map.get(k(48 - 1, 72, -48 - 7)) == FalloutMapBuilder.BlockRole.ASPHALT_DARK,
            "Red Rocket road has clean 1-block wide center line (no checkerboard)");

        // 2. VaultTecPrelobbyBuilder at (0, 114, 0), >= 1,500 blocks, 0 BARRIER/CARPET, dy=+7 crest, dy=+17 antenna
        ok(VaultTecPrelobbyBuilder.DEFAULT_Y == 114, "Vault-Tec prelobby floats at Y=114");
        List<VaultTecPrelobbyBuilder.BlockSpec> pre = VaultTecPrelobbyBuilder.buildControlChamber(0, VaultTecPrelobbyBuilder.DEFAULT_Y, 0);
        ok(pre.size() >= 1500, "Vault-Tec prelobby >= 1500 blocks (" + pre.size() + ")");
        Map<String, VaultTecPrelobbyBuilder.MaterialRole> pGrid = new HashMap<>();
        boolean hasDy7Yellow = false, hasDy17Antenna = false;
        for (VaultTecPrelobbyBuilder.BlockSpec b : pre) {
            pGrid.put(k(b.dx, b.dy, b.dz), b.role);
            String m = b.role.modernMaterial;
            ok(!m.contains("BARRIER") && !m.contains("CARPET") && !m.contains("SLAB")
                && !m.contains("STAIRS") && !m.contains("FENCE") && !m.contains("PANE"),
                "Vault-Tec solid full cube only: " + m);
            if (b.dy == 7 && (b.role == VaultTecPrelobbyBuilder.MaterialRole.VAULT_YELLOW || b.role == VaultTecPrelobbyBuilder.MaterialRole.VAULT_GOLD)) {
                hasDy7Yellow = true;
            }
            if (b.dy == 17) hasDy17Antenna = true;
        }
        ok(hasDy7Yellow, "stepped yellow/gold crest reaches dy=+7");
        ok(hasDy17Antenna, "comms antenna reaches dy=+17");
        // Circular clear glass mirador (dx^2 + dz^2 <= 16) with AIR directly underneath
        for (int dx = -4; dx <= 4; dx++) {
            for (int dz = -4; dz <= 4; dz++) {
                if (dx * dx + dz * dz <= 16) {
                    ok(pGrid.get(k(dx, 0, dz)) == VaultTecPrelobbyBuilder.MaterialRole.MIRADOR, "circular mirador glass");
                    ok(!pGrid.containsKey(k(dx, -1, dz)), "AIR beneath circular mirador");
                }
            }
        }
        ok(VaultTecPrelobbyBuilder.needsFallRescue(0.5, 109.0, 0.5, 0, 114, 0), "fall rescue triggers < 110");
        ok(!VaultTecPrelobbyBuilder.needsFallRescue(0.5, 115.0, 0.5, 0, 114, 0), "inside Vault-Tec safe");

        // 3. CLASSIC (Equipos) + FRACTURE registration & RadialRadiation safety at start
        Set<Match.Mode> fm = ArenaRouting.defaultLobbyModes("fallout_4t", Match.Mode.CLASSIC);
        ok(fm.contains(Match.Mode.CLASSIC) && fm.contains(Match.Mode.FRACTURE) && !fm.contains(Match.Mode.BLITZ),
            "fallout_4t registered in CLASSIC & FRACTURE (excluded from BLITZ)");
        RadialRadiation rad = new RadialRadiation();
        double startRad = rad.safeRadiusFor(FalloutMapBuilder.RADIAL_BASE_RADIUS, 0);
        double ceil = rad.ceilingYFor(FalloutMapBuilder.MID_Y);
        for (int[] ts : FalloutMapBuilder.teamSpawns()) {
            ok(!rad.isOutsideCylinder(ts[0] + 0.5, ts[1], ts[2] + 0.5, 0.5, 0.5, startRad, ceil),
                "Vault-Tec base safe from RadialRadiation at match start");
        }
        ok(!rad.isOutsideCylinder(0.5, 93.0, -78.0, 0.5, 0.5, startRad, ceil), "Vault-Tec cliff top safe from radiation ceiling");

        System.out.println("PASS FalloutMapAndPrelobbyTest " + checks + " assertions"
            + " (total=" + arena.size() + ", crater=" + craterBlocks + ", bases=" + baseBlocks
            + ", oneRocket=" + rocketBlocks + ", prelobby=" + pre.size()
            + ", cardinalGap=" + cardinalGap + ", baseToRocketGap=" + baseToRocketGap
            + ", maxReactorY=" + maxReactorY + ", maxDomeY=" + maxNorthDomeY + ", maxRocketY=" + maxRocketY + ")");
    }
}
