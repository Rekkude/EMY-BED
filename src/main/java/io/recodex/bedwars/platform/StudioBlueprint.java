package io.recodex.bedwars.platform;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.FileVisitResult;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.SimpleFileVisitor;
import java.nio.file.StandardCopyOption;
import java.nio.file.attribute.BasicFileAttributes;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Pure-Java portable Blueprint engine for EMY-BED Studio (Commit B).
 * Single source of truth for construccion.txt format, SHA-256 verification,
 * anti path-traversal checks, metadata.json, and strict single-line JSON output.
 * Zero Bukkit linkage — safe for both 1.8.8 and 1.21.4.
 */
public final class StudioBlueprint {
    public static final int SCHEMA_VERSION = 1;
    private static final Pattern SAFE_ID = Pattern.compile("[a-z0-9][a-z0-9_-]{0,23}");

    private StudioBlueprint() {}

    public static final class BlockEntry {
        public final int x;
        public final int y;
        public final int z;
        public final String material;
        public final String blockData; // nullable on 1.8.8 or plain blocks

        public BlockEntry(int x, int y, int z, String material, String blockData) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.material = material;
            this.blockData = (blockData == null || blockData.isEmpty()) ? null : blockData;
        }

        public String formatLine() {
            return x + " " + y + " " + z + " " + material + (blockData != null ? " " + blockData : "");
        }
    }

    public static final class Issue {
        public final int line; // 0 if general error
        public final String code;
        public final String message;

        public Issue(int line, String code, String message) {
            this.line = line;
            this.code = code == null ? "" : code;
            this.message = message == null ? "" : message;
        }
    }

    public static final class ValidationResult {
        public final boolean ok;
        public final String savedMcVersion;
        public final String biome;
        public final String expectedSha256;
        public final String actualSha256;
        public final int blockCount;
        public final List<BlockEntry> entries;
        public final List<Issue> errors;
        public final List<String> warnings;

        public ValidationResult(
                boolean ok, String savedMcVersion, String biome,
                String expectedSha256, String actualSha256, int blockCount,
                List<BlockEntry> entries, List<Issue> errors, List<String> warnings) {
            this.ok = ok;
            this.savedMcVersion = savedMcVersion == null ? "" : savedMcVersion;
            this.biome = biome == null ? "" : biome;
            this.expectedSha256 = expectedSha256 == null ? "" : expectedSha256;
            this.actualSha256 = actualSha256 == null ? "" : actualSha256;
            this.blockCount = blockCount;
            this.entries = entries;
            this.errors = errors;
            this.warnings = warnings;
        }
    }

    /** Anti path-traversal check for arena IDs. */
    public static boolean isSafeArenaId(String id) {
        if (id == null || id.isEmpty()) return false;
        if (id.contains("..") || id.contains("/") || id.contains("\\") || id.indexOf('\0') >= 0) return false;
        return SAFE_ID.matcher(id).matches();
    }

    /** Strip Minecraft § color codes and ANSI escape sequences so JSON output is strictly clean. */
    public static String stripCodes(String s) {
        if (s == null) return "";
        String noAnsi = s.replaceAll("\u001B\\[[;\\d]*m", "");
        StringBuilder out = new StringBuilder(noAnsi.length());
        for (int i = 0; i < noAnsi.length(); i++) {
            char c = noAnsi.charAt(i);
            if (c == '\u00a7' && i + 1 < noAnsi.length()) {
                i++;
                continue;
            }
            out.append(c);
        }
        return out.toString();
    }

    public static String jsonEscape(String raw) {
        String s = stripCodes(raw);
        StringBuilder sb = new StringBuilder(s.length() + 4);
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '\\': sb.append("\\\\"); break;
                case '"': sb.append("\\\""); break;
                case '\b': sb.append("\\b"); break;
                case '\f': sb.append("\\f"); break;
                case '\n': sb.append("\\n"); break;
                case '\r': sb.append("\\r"); break;
                case '\t': sb.append("\\t"); break;
                default:
                    if (c < 0x20) sb.append(String.format(Locale.ROOT, "\\u%04x", (int) c));
                    else sb.append(c);
            }
        }
        return sb.toString();
    }

    /** Build a single-line strict JSON response object. */
    public static String buildJsonResponse(
            boolean ok,
            String command,
            String arena,
            String mcVersion,
            Boolean dryRun,
            List<Issue> errors,
            List<String> warnings,
            Map<String, Object> stats) {
        StringBuilder sb = new StringBuilder(256);
        sb.append("{\"ok\":").append(ok);
        sb.append(",\"command\":\"").append(jsonEscape(command)).append('"');
        sb.append(",\"arena\":\"").append(jsonEscape(arena == null ? "" : arena)).append('"');
        sb.append(",\"mc_version\":\"").append(jsonEscape(mcVersion == null ? "" : mcVersion)).append('"');
        if (dryRun != null) {
            sb.append(",\"dry_run\":").append(dryRun);
        }
        sb.append(",\"errors\":[");
        if (errors != null) {
            for (int i = 0; i < errors.size(); i++) {
                if (i > 0) sb.append(',');
                Issue it = errors.get(i);
                sb.append('{');
                if (it.line > 0) {
                    sb.append("\"line\":").append(it.line).append(',');
                } else if (!it.code.isEmpty()) {
                    sb.append("\"code\":\"").append(jsonEscape(it.code)).append("\",");
                }
                sb.append("\"message\":\"").append(jsonEscape(it.message)).append("\"}");
            }
        }
        sb.append("],\"warnings\":[");
        if (warnings != null) {
            for (int i = 0; i < warnings.size(); i++) {
                if (i > 0) sb.append(',');
                sb.append('"').append(jsonEscape(warnings.get(i))).append('"');
            }
        }
        sb.append(']');
        if (stats != null && !stats.isEmpty()) {
            sb.append(",\"stats\":{");
            boolean first = true;
            for (Map.Entry<String, Object> en : stats.entrySet()) {
                if (!first) sb.append(',');
                first = false;
                sb.append('"').append(jsonEscape(en.getKey())).append("\":");
                Object v = en.getValue();
                if (v == null) sb.append("null");
                else if (v instanceof Number || v instanceof Boolean) sb.append(v);
                else sb.append('"').append(jsonEscape(String.valueOf(v))).append('"');
            }
            sb.append('}');
        } else {
            sb.append(",\"stats\":{}");
        }
        sb.append('}');
        return sb.toString();
    }

    /** Parse a single line from construccion.txt. Returns null for blank/comment lines. */
    public static BlockEntry parseLine(String rawLine, int lineNumber) {
        if (rawLine == null) return null;
        String line = rawLine.trim();
        if (line.isEmpty() || line.startsWith("#")) return null;
        String[] parts = line.split("\\s+", 5);
        if (parts.length < 4) {
            throw new IllegalArgumentException("Linea " + lineNumber + ": se esperaba 'x y z MATERIAL [blockData]'");
        }
        int x, y, z;
        try {
            x = Integer.parseInt(parts[0]);
            y = Integer.parseInt(parts[1]);
            z = Integer.parseInt(parts[2]);
        } catch (NumberFormatException ex) {
            throw new IllegalArgumentException("Linea " + lineNumber + ": coordenadas invalidas");
        }
        String mat = parts[3].toUpperCase(Locale.ROOT);
        if (!mat.matches("[A-Z0-9_]+")) {
            throw new IllegalArgumentException("Linea " + lineNumber + ": material invalido '" + parts[3] + "'");
        }
        String data = parts.length >= 5 ? parts[4].trim() : null;
        return new BlockEntry(x, y, z, mat, data);
    }

    public static String sha256Hex(byte[] data) {
        try {
            MessageDigest md = MessageDigest.getInstance("SHA-256");
            byte[] dig = md.digest(data == null ? new byte[0] : data);
            StringBuilder sb = new StringBuilder(dig.length * 2);
            for (byte b : dig) sb.append(String.format(Locale.ROOT, "%02x", b & 0xff));
            return sb.toString();
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException("SHA-256 unavailable", e);
        }
    }

    public static String buildMetadataJson(
            String arenaId,
            String mcVersion,
            String biome,
            int blockCount,
            int chunkCount,
            int bedCount,
            int generatorCount,
            int npcCount,
            int minX, int minY, int minZ,
            int maxX, int maxY, int maxZ,
            String sha256Construccion,
            String savedAtIso) {
        return "{\"schema_version\":" + SCHEMA_VERSION
                + ",\"arena_id\":\"" + jsonEscape(arenaId) + "\""
                + ",\"mc_version\":\"" + jsonEscape(mcVersion) + "\""
                + ",\"biome\":\"" + jsonEscape(biome == null ? "" : biome) + "\""
                + ",\"block_count\":" + blockCount
                + ",\"chunk_count\":" + chunkCount
                + ",\"bed_count\":" + bedCount
                + ",\"generator_count\":" + generatorCount
                + ",\"npc_count\":" + npcCount
                + ",\"bounds\":{\"min\":[" + minX + "," + minY + "," + minZ + "],\"max\":[" + maxX + "," + maxY + "," + maxZ + "]}"
                + ",\"sha256_construccion\":\"" + jsonEscape(sha256Construccion) + "\""
                + ",\"saved_at\":\"" + jsonEscape(savedAtIso) + "\"}";
    }

    public static String extractJsonString(String json, String key) {
        if (json == null || key == null) return null;
        Pattern p = Pattern.compile("\"" + Pattern.quote(key) + "\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\"");
        Matcher m = p.matcher(json);
        if (!m.find()) return null;
        return m.group(1).replace("\\\"", "\"").replace("\\\\", "\\");
    }

    /** Validates blueprint directory: checks required files, SHA-256 integrity, lines & MC version compatibility. */
    public static ValidationResult validateBlueprintDir(Path bpDir, String targetMcVersion) {
        List<Issue> errors = new ArrayList<>();
        List<String> warnings = new ArrayList<>();
        List<BlockEntry> entries = new ArrayList<>();
        if (bpDir == null || !Files.isDirectory(bpDir)) {
            errors.add(new Issue(0, "MISSING_DIR", "No existe la carpeta del blueprint"));
            return new ValidationResult(false, "", "", "", "", 0, entries, errors, warnings);
        }
        Path arenaYml = bpDir.resolve("arena.yml");
        Path buildTxt = bpDir.resolve("construccion.txt");
        Path metaJson = bpDir.resolve("metadata.json");
        if (!Files.isRegularFile(arenaYml)) errors.add(new Issue(0, "MISSING_ARENA_YML", "Falta arena.yml en blueprint"));
        if (!Files.isRegularFile(buildTxt)) errors.add(new Issue(0, "MISSING_CONSTRUCCION", "Falta construccion.txt en blueprint"));
        if (!Files.isRegularFile(metaJson)) errors.add(new Issue(0, "MISSING_METADATA", "Falta metadata.json en blueprint"));
        if (!errors.isEmpty()) {
            return new ValidationResult(false, "", "", "", "", 0, entries, errors, warnings);
        }
        String savedVer = "";
        String biome = "";
        String expectedSha = "";
        String actualSha = "";
        try {
            String meta = new String(Files.readAllBytes(metaJson), StandardCharsets.UTF_8);
            String sv = extractJsonString(meta, "mc_version");
            if (sv != null) savedVer = sv;
            String bi = extractJsonString(meta, "biome");
            if (bi != null) biome = bi;
            String sh = extractJsonString(meta, "sha256_construccion");
            if (sh != null) expectedSha = sh;
            byte[] buildBytes = Files.readAllBytes(buildTxt);
            actualSha = sha256Hex(buildBytes);
            if (!expectedSha.isEmpty() && !expectedSha.equalsIgnoreCase(actualSha)) {
                errors.add(new Issue(0, "SHA256_MISMATCH", "construccion.txt alterado (esperado=" + expectedSha + ", real=" + actualSha + ")"));
            }
            if (targetMcVersion != null && !targetMcVersion.isEmpty() && !savedVer.isEmpty()) {
                if (savedVer.startsWith("1.21") && targetMcVersion.startsWith("1.8")) {
                    warnings.add("Blueprint guardado en " + savedVer + "; aplicando en " + targetMcVersion + " (algunos bloques modernos usaran fallback)");
                } else if (!savedVer.equals(targetMcVersion)) {
                    warnings.add("Version diferente: blueprint=" + savedVer + ", servidor=" + targetMcVersion);
                }
            }
            String content = new String(buildBytes, StandardCharsets.UTF_8);
            String[] lines = content.split("\\r?\\n");
            for (int i = 0; i < lines.length; i++) {
                try {
                    BlockEntry be = parseLine(lines[i], i + 1);
                    if (be != null) entries.add(be);
                } catch (IllegalArgumentException ex) {
                    errors.add(new Issue(i + 1, "PARSE_ERROR", ex.getMessage()));
                }
            }
        } catch (IOException ex) {
            errors.add(new Issue(0, "IO_ERROR", ex.getMessage()));
        }
        boolean ok = errors.isEmpty();
        return new ValidationResult(ok, savedVer, biome, expectedSha, actualSha, entries.size(), entries, errors, warnings);
    }

    /** Atomically writes temp blueprint directory over target blueprint directory. */
    public static void atomicReplaceDir(Path tmpDir, Path targetDir) throws IOException {
        Path parent = targetDir.getParent();
        if (parent != null) Files.createDirectories(parent);
        Path bak = targetDir.resolveSibling(targetDir.getFileName().toString() + ".bak-" + System.nanoTime());
        if (Files.exists(targetDir)) Files.move(targetDir, bak, StandardCopyOption.REPLACE_EXISTING);
        try {
            Files.move(tmpDir, targetDir, StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException ex) {
            if (Files.exists(bak) && !Files.exists(targetDir)) {
                Files.move(bak, targetDir, StandardCopyOption.REPLACE_EXISTING);
            }
            throw ex;
        }
        if (Files.exists(bak)) deleteTree(bak);
    }

    public static long folderSizeBytes(Path dir) {
        if (dir == null || !Files.isDirectory(dir)) return 0L;
        final long[] total = {0L};
        try {
            Files.walkFileTree(dir, new SimpleFileVisitor<Path>() {
                @Override
                public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) {
                    total[0] += attrs.size();
                    return FileVisitResult.CONTINUE;
                }
            });
        } catch (IOException ignored) {}
        return total[0];
    }

    public static void deleteTree(Path root) throws IOException {
        if (root == null || !Files.exists(root)) return;
        Files.walkFileTree(root, new SimpleFileVisitor<Path>() {
            @Override
            public FileVisitResult visitFile(Path file, BasicFileAttributes attrs) throws IOException {
                Files.deleteIfExists(file);
                return FileVisitResult.CONTINUE;
            }

            @Override
            public FileVisitResult postVisitDirectory(Path dir, IOException exc) throws IOException {
                Files.deleteIfExists(dir);
                return FileVisitResult.CONTINUE;
            }
        });
    }

    /** Safe check for light-emitting block names across 1.8.8 and 1.21.4. */
    public static boolean isLightEmitting(String matName) {
        if (matName == null) return false;
        String n = matName.toUpperCase(Locale.ROOT);
        return n.contains("SEA_LANTERN") || n.contains("GLOWSTONE") || n.equals("END_ROD")
                || n.contains("LANTERN") || n.contains("TORCH") || n.contains("SHROOMLIGHT")
                || n.equals("BEACON") || n.contains("JACK_O_LANTERN");
    }
}
