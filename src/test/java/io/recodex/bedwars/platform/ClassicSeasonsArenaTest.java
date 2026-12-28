package io.recodex.bedwars.platform;

import io.recodex.bedwars.core.Match;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

public final class ClassicSeasonsArenaTest {
    private static int assertions = 0;

    private static void check(boolean cond, String msg) {
        if (!cond) throw new AssertionError("FAIL: " + msg);
        assertions++;
    }

    public static void main(String[] args) throws Exception {
        // 1. Scoreboard shows §b§lBEDWARS §8- §a§lCLASSIC and §7<dd/MM/yy> §8· §7Estaciones, <= 15 lines for 8 teams!
        check(ExperienceService.modeTitle(Match.Mode.CLASSIC).equals("\u00a7b\u00a7lBEDWARS \u00a78- \u00a7a\u00a7lCLASSIC"), "CLASSIC bold title");
        check(ExperienceService.shortMapLabel("classic_seasons_8t").equals("Estaciones"), "shortMapLabel Estaciones");

        Match m = new Match(8, 1, Match.Mode.CLASSIC, 404L);
        List<UUID> ids = new ArrayList<>();
        for (int i = 0; i < 8; i++) {
            UUID u = new UUID(8, i + 1);
            ids.add(u);
            m.join(u);
        }
        m.start();
        List<String> lines = ExperienceService.sidebar(m, m.member(ids.get(0)), 8, "classic_seasons_8t");
        check(lines.size() <= 15, "8-team scoreboard <= 15 lines (got " + lines.size() + ")");
        check(lines.get(0).contains("Estaciones"), "line 1 contains Estaciones");
        check(lines.get(lines.size() - 1).contains("play.emy.lat"), "footer contains play.emy.lat");

        // 2. Verify generated blueprint, metadata & strict symmetry (when running from repo root)
        Path metaPath = Paths.get("tools/mapgen/out/classic_seasons_8t/metadata.json");
        Path bpPath = Paths.get("tools/mapgen/out/classic_seasons_8t/construccion.txt");
        Path prePath = Paths.get("tools/mapgen/out/classic_seasons_8t/prelobby.txt");
        Path ymlPath = Paths.get("tools/mapgen/out/classic_seasons_8t/arena.yml");
        check(Files.isRegularFile(metaPath), "metadata.json exists");
        check(Files.isRegularFile(bpPath), "construccion.txt exists");
        check(Files.isRegularFile(prePath), "prelobby.txt exists");
        check(Files.isRegularFile(ymlPath), "arena.yml exists");

        String meta = new String(Files.readAllBytes(metaPath), StandardCharsets.UTF_8);
        check(meta.contains("\"teams\": 8"), "8 teams");
        check(meta.contains("\"void_y\": 38"), "void_y 38");
        check(meta.contains("\"prelobby_y\": 95"), "prelobby_y 95");
        check(meta.contains("\"bed_count\": 8"), "8 beds");
        check(meta.contains("\"forge_count\": 8"), "8 forges");
        check(meta.contains("\"npc_count\": 16"), "16 NPCs");
        check(meta.contains("\"diamond_gens\": 4"), "4 diamond gens");
        check(meta.contains("\"emerald_gens\": 4"), "4 emerald gens");
        check(meta.contains("\"symmetry_center_dist\": 66.098411"), "exact center distance");
        check(meta.contains("\"symmetry_diamond_dist\": 34.481879"), "exact diamond distance");

        String yml = new String(Files.readAllBytes(ymlPath), StandardCharsets.UTF_8);
        check(yml.contains("display-name: Estaciones"), "arena.yml display-name");
        check(yml.contains("floor: 38"), "arena.yml floor 38");
        check(yml.contains("teams: 8"), "arena.yml teams 8");
        check(yml.contains("WHITE_BED") && yml.contains("CYAN_BED") && yml.contains("PINK_BED")
                && yml.contains("GREEN_BED") && yml.contains("RED_BED") && yml.contains("GRAY_BED")
                && yml.contains("YELLOW_BED") && yml.contains("BLUE_BED"), "all 8 team beds present");

        // 3. Scan actual construccion.txt: 0 blocks below Y=46 & 0 blocks outside radius 90
        int minY = Integer.MAX_VALUE;
        int blocks = 0;
        int chests = 0, enders = 0, dias = 0;
        for (String line : Files.readAllLines(bpPath, StandardCharsets.UTF_8)) {
            if (line.isEmpty() || line.startsWith("#")) continue;
            String[] p = line.split(" ");
            if (p.length < 4) continue;
            int x = Integer.parseInt(p[0]);
            int y = Integer.parseInt(p[1]);
            int z = Integer.parseInt(p[2]);
            String mat = p[3];
            if (y < minY) minY = y;
            check(y >= 46, "no block below Y=46 at " + x + "," + y + "," + z);
            check(Math.hypot(x, z) <= 90.0, "no block outside radius 90 at " + x + "," + y + "," + z);
            if (mat.equals("CHEST")) chests++;
            if (mat.equals("ENDER_CHEST")) enders++;
            if (mat.equals("DIAMOND_BLOCK")) dias++;
            blocks++;
        }
        check(blocks > 15000, "rich map >15k blocks (got " + blocks + ")");
        check(minY >= 54, "island hull minY >= 54 (got " + minY + ")");
        check(chests == 8, "8 team chests (got " + chests + ")");
        check(enders == 8, "8 ender chests (got " + enders + ")");
        check(dias == 4, "4 diamond blocks (got " + dias + ")");

        System.out.println("PASS ClassicSeasonsArenaTest " + assertions + " assertions (blocks=" + blocks + ", minY=" + minY + ")");
    }
}
