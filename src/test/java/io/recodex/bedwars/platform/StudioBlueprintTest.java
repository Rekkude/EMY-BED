package io.recodex.bedwars.platform;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;

public final class StudioBlueprintTest {
    private static int assertions = 0;

    private static void check(boolean cond, String msg) {
        if (!cond) throw new AssertionError("FAIL: " + msg);
        assertions++;
    }

    public static void main(String[] args) throws Exception {
        // 1. Anti path-traversal
        check(StudioBlueprint.isSafeArenaId("backrooms_4t"), "valid id accepted");
        check(StudioBlueprint.isSafeArenaId("demo-classic1"), "hyphen id accepted");
        check(!StudioBlueprint.isSafeArenaId("../evil"), "rejects ../");
        check(!StudioBlueprint.isSafeArenaId("a/b"), "rejects slash");
        check(!StudioBlueprint.isSafeArenaId("a\\b"), "rejects backslash");
        check(!StudioBlueprint.isSafeArenaId(".."), "rejects ..");
        check(!StudioBlueprint.isSafeArenaId(""), "rejects empty");

        // 2. construccion.txt round-trip parse & format
        StudioBlueprint.BlockEntry be = new StudioBlueprint.BlockEntry(10, 64, -5, "END_ROD", "minecraft:end_rod[facing=east]");
        String line = be.formatLine();
        StudioBlueprint.BlockEntry parsed = StudioBlueprint.parseLine(line, 1);
        check(parsed != null && parsed.x == 10 && parsed.y == 64 && parsed.z == -5, "coords round-trip");
        check("END_ROD".equals(parsed.material), "material round-trip");
        check("minecraft:end_rod[facing=east]".equals(parsed.blockData), "blockData round-trip");
        check(StudioBlueprint.parseLine("# comment", 2) == null, "comment ignored");
        check(StudioBlueprint.parseLine("   ", 3) == null, "blank line ignored");

        // 3. Strict single-line JSON escaping (no §, no ANSI, quotes/newlines escaped)
        Map<String, Object> stats = new LinkedHashMap<>();
        stats.put("blocks", 123);
        stats.put("label", "a\"b\nc");
        String json = StudioBlueprint.buildJsonResponse(
                true, "check", "backrooms_4t", "1.21.4", Boolean.TRUE,
                Collections.singletonList(new StudioBlueprint.Issue(4, "", "\u00a7cError \"x\"\nline2")),
                Arrays.asList("\u00a7eAviso simple"),
                stats
        );
        check(!json.contains("\n") && !json.contains("\r"), "JSON is strictly single-line");
        check(!json.contains("\u00a7"), "JSON strips § color codes");
        check(json.contains("\"ok\":true") && json.contains("\"dry_run\":true"), "JSON fields valid");
        check(json.contains("\\\"x\\\"") && json.contains("\\nline2"), "JSON escapes quotes/newlines");

        // 4. Blueprint validation & SHA-256 tamper detection
        Path tmp = Files.createTempDirectory("emy-bp-test");
        String buildTxt = "# EMY-BED blueprint\n0 64 0 EMERALD_BLOCK\n1 64 0 IRON_TRAPDOOR minecraft:iron_trapdoor[facing=north,half=top,open=false]\n";
        byte[] bytes = buildTxt.getBytes(StandardCharsets.UTF_8);
        String sha = StudioBlueprint.sha256Hex(bytes);
        Files.write(tmp.resolve("arena.yml"), "schema: 1\n".getBytes(StandardCharsets.UTF_8));
        Files.write(tmp.resolve("construccion.txt"), bytes);
        String meta = StudioBlueprint.buildMetadataJson("bp_test", "1.21.4", "emybed:backrooms_level0", 2, 1, 0, 1, 0, 0, 64, 0, 1, 64, 0, sha, "2026-12-26T10:00:00Z");
        Files.write(tmp.resolve("metadata.json"), meta.getBytes(StandardCharsets.UTF_8));

        StudioBlueprint.ValidationResult okRes = StudioBlueprint.validateBlueprintDir(tmp, "1.21.4");
        check(okRes.ok && okRes.blockCount == 2 && okRes.errors.isEmpty(), "valid blueprint passes");
        check("emybed:backrooms_level0".equals(okRes.biome), "biome parsed from metadata");

        // Cross-version warning 1.21.4 -> 1.8.8
        StudioBlueprint.ValidationResult cross = StudioBlueprint.validateBlueprintDir(tmp, "1.8.8");
        check(cross.ok && !cross.warnings.isEmpty(), "1.21.4->1.8.8 emits warning");

        // Alter 1 char -> SHA-256 mismatch must fail!
        Files.write(tmp.resolve("construccion.txt"), (buildTxt + " ").getBytes(StandardCharsets.UTF_8));
        StudioBlueprint.ValidationResult badRes = StudioBlueprint.validateBlueprintDir(tmp, "1.21.4");
        check(!badRes.ok && badRes.errors.stream().anyMatch(e -> "SHA256_MISMATCH".equals(e.code)), "tampered construccion.txt fails SHA-256");

        // 5. Light-emitting matcher
        check(StudioBlueprint.isLightEmitting("SEA_LANTERN") && StudioBlueprint.isLightEmitting("END_ROD"), "modern lights matched");
        check(StudioBlueprint.isLightEmitting("GLOWSTONE") && StudioBlueprint.isLightEmitting("TORCH"), "legacy lights matched");
        check(!StudioBlueprint.isLightEmitting("SANDSTONE"), "sandstone not light");

        StudioBlueprint.deleteTree(tmp);
        System.out.println("PASS StudioBlueprintTest " + assertions + " assertions");
    }
}
