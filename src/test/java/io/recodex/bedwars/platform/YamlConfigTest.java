package io.recodex.bedwars.platform;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

public final class YamlConfigTest {
    private static int assertions = 0;

    private static void check(boolean cond, String msg) {
        if (!cond) throw new AssertionError("FAIL: " + msg);
        assertions++;
    }

    public static void main(String[] args) throws IOException {
        Path res = Paths.get("src/main/resources");
        String[] required = {
                "config.yml", "pvp.yml", "messages.yml", "sounds.yml", "beds.yml", "npcs.yml",
                "prelobby.yml", "cameras.yml", "scoreboards.yml", "tab.yml", "cosmetics.yml",
                "shops/classic.yml", "shops/blitz.yml", "shops/fracture.yml",
                "upgrades/classic.yml", "upgrades/blitz.yml", "upgrades/fracture.yml",
                "events/classic.yml", "events/blitz.yml", "events/fracture.yml"
        };
        for (String rel : required) {
            Path p = res.resolve(rel);
            check(Files.exists(p), "resource exists: " + rel);
            String txt = new String(Files.readAllBytes(p), StandardCharsets.UTF_8);
            check(txt.trim().length() > 30, "resource non-empty: " + rel);
            check(!txt.contains("\t"), "no tabs in YAML: " + rel);
        }

        String blitzEv = new String(Files.readAllBytes(res.resolve("events/blitz.yml")), StandardCharsets.UTF_8);
        check(blitzEv.contains("calma") && blitzEv.contains("relevo") && blitzEv.contains("ascenso") && blitzEv.contains("ruptura") && blitzEv.contains("360"), "blitz events has 4 phases + 06:00 close");

        String shopClassic = new String(Files.readAllBytes(res.resolve("shops/classic.yml")), StandardCharsets.UTF_8);
        check(shopClassic.contains("size: 54") && shopClassic.contains("max-lore-width: 32"), "classic shop 54 slots + lore wrap 32");

        String shopBlitz = new String(Files.readAllBytes(res.resolve("shops/blitz.yml")), StandardCharsets.UTF_8);
        check(shopBlitz.contains("inherit: classic") && shopBlitz.contains("size: 54"), "blitz shop inherits full 54-slot layout");

        String upgClassic = new String(Files.readAllBytes(res.resolve("upgrades/classic.yml")), StandardCharsets.UTF_8);
        check(upgClassic.contains("adaptive-defense-base-level: 0"), "adaptive defense base level is 0");

        String beds = new String(Files.readAllBytes(res.resolve("beds.yml")), StandardCharsets.UTF_8);
        check(beds.contains("empty-team-omit-bed: true") && beds.contains("team-colors:"), "beds.yml defines colors and empty team rule");

        String sounds = new String(Files.readAllBytes(res.resolve("sounds.yml")), StandardCharsets.UTF_8);
        check(sounds.contains("victory:") && sounds.contains("bed-destroyed:"), "sounds.yml defines cues");

        // Atomic reload result contract (valid + invalid)
        CommandSurface.ReloadResult ok = new CommandSurface.ReloadResult(true, "", "15 YAMLs");
        CommandSurface.ReloadResult fail = new CommandSurface.ReloadResult(false, "shops/blitz.yml", "invalid YAML");
        check(ok.ok && ok.format().contains("15 YAMLs"), "reload OK message");
        check(!fail.ok && fail.format().contains("shops/blitz.yml") && fail.format().contains("mantiene config activa"), "reload fail preserves active config");

        System.out.println("PASS YamlConfigTest " + assertions + " assertions");
    }
}
