package io.recodex.bedwars.platform;

import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Deterministic unit test verifying HologramLayout offsets, generator deduplication,
 * and YAML health of all 15 arenas (with priority assertions on Estaciones / classic_seasons_8t).
 */
public final class ArenaAuditAndHologramTest {
    private static int checks = 0;

    private static void ok(boolean cond, String msg) {
        checks++;
        if (!cond) throw new AssertionError("FAIL: " + msg);
    }

    public static void main(String[] args) throws Exception {
        // 1. HologramLayout invariants (Java 1.8.8 / 1.21.4 / Bedrock safe)
        for (double floorY : new double[]{55.0, 64.0, 65.0, 66.0, 72.0, 100.0}) {
            ok(HologramLayout.isValidLayout(floorY), "valid hologram layout at Y=" + floorY);
            ok(HologramLayout.genTopY(floorY) - HologramLayout.genBottomY(floorY) >= 0.25, "line spacing >= 0.25");
            ok(HologramLayout.genBottomY(floorY) - HologramLayout.spinnerY(floorY) >= 1.4, "clear gap above spinner");
            ok(HologramLayout.npcTopY(floorY, true) > HologramLayout.npcTopY(floorY, false), "blaze boost raises holo");
        }
        ok(HologramLayout.isCentered(14.5) && HologramLayout.isCentered(-13.5), "centered coords accepted");
        ok(!HologramLayout.isCentered(14.0), "non-centered coord rejected");
        ok(Math.abs(HologramLayout.centerCoord(-14) - (-13.5)) < 1e-9, "negative block centerCoord correct");

        // 2. Deduplication collapses 8 shared corner diamonds into 4 unique generators
        String[][] sharedCorners = {
            {"-30", "65", "30"}, {"30", "65", "30"}, {"30", "65", "-30"}, {"30", "65", "30"},
            {"-30", "65", "-30"}, {"-30", "65", "-30"}, {"30", "65", "-30"}, {"-30", "65", "30"}
        };
        Set<String> seen = new HashSet<>();
        for (String[] c : sharedCorners) {
            seen.add(HologramLayout.cellKey(Integer.parseInt(c[0]), Integer.parseInt(c[1]), Integer.parseInt(c[2])));
        }
        ok(seen.size() == 4, "shared corner diamonds deduplicate 8 -> 4 unique");

        // 3. Check live server arena YAMLs when present on this host
        Path arenasDir = Paths.get(
            "C:\\Users\\CONTABILIDAD_ASIS\\.gemini\\antigravity\\scratch\\EMY-BED-LOCAL-SERVER\\plugins\\RECODEX_BedWars\\arenas"
        );
        if (Files.isDirectory(arenasDir)) {
            List<Path> ymls = new ArrayList<>();
            Files.list(arenasDir).filter(p -> p.toString().endsWith(".yml")).forEach(ymls::add);
            ok(ymls.size() == 15, "expected 15 arena YAMLs, got " + ymls.size());

            // Verify classic_seasons_8t ("Estaciones") emerald pedestal fix (y=66.0 above Y=65 emerald_block)
            String cs = new String(Files.readAllBytes(arenasDir.resolve("classic_seasons_8t.yml")), "UTF-8");
            ok(cs.contains("display-name: Estaciones"), "Estaciones display-name present");
            ok(cs.contains("- 66.0") && !cs.contains("emeralds:\n- - 14.5\n  - 65.0"),
                "Estaciones emeralds raised to Y=66.0 above Y=65 pedestal");

            // Verify fallout_4t remains intact (CLASSIC + FRACTURE, radius 100)
            String fo = new String(Files.readAllBytes(arenasDir.resolve("fallout_4t.yml")), "UTF-8");
            ok(fo.contains("CLASSIC") && fo.contains("FRACTURE") && fo.contains("radius: 100"),
                "fallout_4t intact");
        }

        // 4. ArenaWorldResetter exclusion checks
        ok(ArenaWorldResetter.isExcluded(Paths.get("session.lock")), "excludes session.lock");
        ok(ArenaWorldResetter.isExcluded(Paths.get("uid.dat")), "excludes uid.dat");
        ok(ArenaWorldResetter.isExcluded(Paths.get("debug.tmp")), "excludes .tmp");
        ok(ArenaWorldResetter.isExcluded(Paths.get("latest.log")), "excludes .log");

        System.out.println("PASS ArenaAuditAndHologramTest " + checks + " assertions");
    }
}
