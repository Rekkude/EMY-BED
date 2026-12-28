package io.recodex.bedwars.platform;

import io.recodex.bedwars.core.Match;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

public final class BlitzCitadelArenaTest {
    private static int assertions = 0;

    private static void check(boolean cond, String msg) {
        if (!cond) throw new AssertionError("FAIL: " + msg);
        assertions++;
    }

    public static void main(String[] args) throws Exception {
        // 1. Scoreboard BLITZ with 8 teams MUST fit <= 15 lines without truncation!
        check(ExperienceService.modeTitle(Match.Mode.BLITZ).equals("\u00a7b\u00a7lBEDWARS \u00a78- \u00a76\u00a7lBLITZ"), "BLITZ bold title");
        check(ExperienceService.shortMapLabel("blitz_citadel_8t").equals("Ciudadela"), "shortMapLabel Ciudadela");

        Match m = new Match(8, 1, Match.Mode.BLITZ, 808L);
        List<UUID> ids = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            UUID u = new UUID(9, i + 1);
            ids.add(u);
            m.join(u);
        }
        m.start();
        int[] charges = {3, 3, 2, 2, 1, 1, 3, 0};
        List<String> lines = ExperienceService.blitz2Sidebar(m, m.member(ids.get(0)), 8, 120, "-1/4s", charges, 0, true, "blitz_citadel_8t");
        check(lines.size() <= 15, "BLITZ 8-team scoreboard <= 15 lines (got " + lines.size() + ")");
        check(lines.get(0).contains("Ciudadela"), "line 1 shows Ciudadela");
        check(lines.stream().anyMatch(l -> l.contains("Oro:") && l.contains("Pozo:")), "compact Oro + Pozo line");
        check(lines.stream().anyMatch(l -> l.contains("\u00a7a\u25cf\u25cf\u25cf")), "3-dot bed indicator present");
        check(lines.stream().anyMatch(l -> l.contains("Bajas:") && l.contains("Fin:")), "compact Bajas/Fin present");
        check(lines.get(lines.size() - 1).contains("play.emy.lat"), "footer present");

        // 2. NPC BLITZ routing includes blitz_citadel_8t ahead of demo_blitz
        check(ArenaRouting.arenaPriorityRank(Match.Mode.BLITZ, "blitz_citadel_8t") < ArenaRouting.arenaPriorityRank(Match.Mode.BLITZ, "demo_blitz"),
                "blitz_citadel_8t ranked ahead of demo_blitz");
        List<ArenaRouting.Candidate> cands = Arrays.asList(
            new ArenaRouting.Candidate("demo_blitz", Match.Mode.BLITZ, 1, 0, 4, true),
            new ArenaRouting.Candidate("blitz_citadel_8t", Match.Mode.BLITZ, 1, 0, 8, true)
        );
        check("blitz_citadel_8t".equals(ArenaRouting.pickBestArenaId(Match.Mode.BLITZ, 1, cands)),
                "BLITZ quick-join picks blitz_citadel_8t ahead of demo_blitz");

        // 3. Verify metadata, arena.yml, 4 official cameras & La Banca center
        Path metaPath = Paths.get("tools/mapgen/out/blitz_citadel_8t/metadata.json");
        Path bpPath = Paths.get("tools/mapgen/out/blitz_citadel_8t/construccion.txt");
        Path prePath = Paths.get("tools/mapgen/out/blitz_citadel_8t/prelobby.txt");
        Path ymlPath = Paths.get("tools/mapgen/out/blitz_citadel_8t/arena.yml");
        check(Files.isRegularFile(metaPath) && Files.isRegularFile(bpPath) && Files.isRegularFile(prePath) && Files.isRegularFile(ymlPath), "all artifacts exist");

        String meta = new String(Files.readAllBytes(metaPath), StandardCharsets.UTF_8);
        check(meta.contains("\"teams\": 8"), "8 teams");
        check(meta.contains("\"void_y\": 38"), "void_y 38");
        check(meta.contains("\"prelobby_y\": 95"), "prelobby_y 95");
        check(meta.contains("\"bed_count\": 8"), "8 beds");
        check(meta.contains("\"forge_count\": 8"), "8 forges");
        check(meta.contains("\"npc_count\": 16"), "16 NPCs");
        check(meta.contains("\"outpost_count\": 4"), "4 outposts");
        check(meta.contains("\"la_banca_pos\""), "La Banca marker present");
        check(meta.contains("\"symmetry_center_dist\": 66.098411"), "exact center distance");
        check(meta.contains("\"symmetry_outpost_dist\": 34.481879"), "exact outpost distance");
        check(meta.contains("\"id\": \"hero\"") && meta.contains("\"id\": \"bank_pavilion\"")
                && meta.contains("\"id\": \"citadel_ramparts\"") && meta.contains("\"id\": \"island_showcase\"")
                && meta.contains("\"id\": \"prelobby_vault\""), "5 cameras in metadata");

        String yml = new String(Files.readAllBytes(ymlPath), StandardCharsets.UTF_8);
        check(yml.contains("mode: BLITZ") && yml.contains("display-name: Ciudadela"), "arena.yml BLITZ Ciudadela");
        check(yml.contains("B\u00f3veda del Cielo") && yml.contains("spawn: [0.5, 96.0, 5.5]"), "La Boveda del Cielo spawn");
        check(yml.contains("hero:") && yml.contains("bank_pavilion:")
                && yml.contains("citadel_ramparts:") && yml.contains("island_showcase:")
                && yml.contains("prelobby_vault:"), "5 cameras in arena.yml");

        // 4. Scan construccion.txt: 0 blocks below Y=46, 0 outside r=90, exact chests/enders
        int minY = Integer.MAX_VALUE, blocks = 0, chests = 0, enders = 0;
        for (String line : Files.readAllLines(bpPath, StandardCharsets.UTF_8)) {
            if (line.isEmpty() || line.startsWith("#")) continue;
            String[] p = line.split(" ");
            if (p.length < 4) continue;
            int x = Integer.parseInt(p[0]), y = Integer.parseInt(p[1]), z = Integer.parseInt(p[2]);
            if (y < minY) minY = y;
            check(y >= 46, "no block below Y=46 at " + x + "," + y + "," + z);
            check(Math.hypot(x, z) <= 90.0, "no block outside radius 90 at " + x + "," + y + "," + z);
            if (p[3].equals("CHEST")) chests++;
            if (p[3].equals("ENDER_CHEST")) enders++;
            blocks++;
        }
        check(blocks > 20000 && minY >= 54, "rich citadel >20k blocks, minY>=54 (got " + blocks + ", " + minY + ")");
        check(chests == 8 && enders == 8, "8 chests + 8 ender_chests");

        // 5. Verify closed La Bóveda del Cielo (Y=87..107, safe spawn (0,96,5), skylight, parkour & launchpads)
        Set<String> obs = new HashSet<>();
        boolean hasPlate = false, hasStart = false, hasLaunch = false, hasSkylight = false;
        int obsMinY = Integer.MAX_VALUE, obsMaxY = Integer.MIN_VALUE;
        for (String line : Files.readAllLines(prePath, StandardCharsets.UTF_8)) {
            if (line.isEmpty() || line.startsWith("#")) continue;
            String[] p = line.split(" ");
            if (p.length < 4) continue;
            int px = Integer.parseInt(p[0]), py = Integer.parseInt(p[1]), pz = Integer.parseInt(p[2]);
            obs.add(px + ":" + py + ":" + pz);
            if (py < obsMinY) obsMinY = py;
            if (py > obsMaxY) obsMaxY = py;
            if (p[3].equals("LIGHT_WEIGHTED_PRESSURE_PLATE")) hasPlate = true;
            if (p[3].equals("STONE_PRESSURE_PLATE")) hasStart = true;
            if (p[3].equals("HEAVY_WEIGHTED_PRESSURE_PLATE")) hasLaunch = true;
            if (px == 0 && py == 95 && pz == 0 && p[3].equals("GLASS")) hasSkylight = true;
        }
        check(obs.size() >= 1000 && obsMinY >= 87 && obsMaxY >= 104, "La Boveda del Cielo hull Y>=87..104+ (got " + obsMinY + ".." + obsMaxY + ", blocks=" + obs.size() + ")");
        check(hasSkylight && hasStart && hasPlate && hasLaunch && obs.contains("0:95:5") && !obs.contains("0:96:5"), "skylight, parkour, launchpads & safe spawn (0,96,5)");

        System.out.println("PASS BlitzCitadelArenaTest " + assertions + " assertions (blocks=" + blocks + ", minY=" + minY + ")");
    }
}
