package io.recodex.bedwars.platform.studio;

import java.io.*;
import java.util.*;

/**
 * Fail-closed text codec for reusable {@link IslandTemplate} definitions.
 * Uses a bounded, human-readable line format (schema=1) with zero arbitrary
 * object deserialization and zero Bukkit/external dependencies.
 */
public final class TemplateCodec {
    public static final int SCHEMA_VERSION = 1;
    public static final int MAX_INPUT_CHARS = 262_144;
    public static final int MAX_LINE_LENGTH = 128;
    public static final int MAX_LINES = IslandTemplate.MAX_BLOCKS + 64;
    private static final String MATERIAL_REGEX = "[A-Z0-9_]{1,48}";
    private static final int MAX_REL_COORD = 128;

    private TemplateCodec() {}

    public static String encode(IslandTemplate tpl) {
        Objects.requireNonNull(tpl, "template");
        StringBuilder sb = new StringBuilder(tpl.blocks().size() * 24 + 128);
        sb.append("schema=").append(SCHEMA_VERSION).append('\n');
        sb.append("id=").append(tpl.id()).append('\n');
        sb.append("biome=").append(sanitizeTag(tpl.biomeTag())).append('\n');
        appendMarker(sb, "spawn", tpl.spawn());
        appendMarker(sb, "anchor", tpl.anchor());
        appendMarker(sb, "generator", tpl.generator());
        appendMarker(sb, "alternateSocket", tpl.alternateSocket());
        appendMarker(sb, "shop", tpl.shop());
        for (Map.Entry<Vec3i, String> e : tpl.blocks().entrySet()) {
            Vec3i p = e.getKey();
            String mat = e.getValue();
            validateRelCoord(p);
            if (mat == null || !mat.matches(MATERIAL_REGEX)) {
                throw new IllegalArgumentException("Material invalido: " + mat);
            }
            sb.append("b=").append(p.x).append(',').append(p.y).append(',').append(p.z)
                    .append(':').append(mat).append('\n');
        }
        return sb.toString();
    }

    public static IslandTemplate decode(String raw) throws IOException {
        if (raw == null || raw.isEmpty()) {
            throw new IOException("Plantilla vacia");
        }
        if (raw.length() > MAX_INPUT_CHARS) {
            throw new IOException("Plantilla excede tamano maximo: " + raw.length());
        }
        String[] lines = raw.split("\\r?\\n", -1);
        if (lines.length > MAX_LINES) {
            throw new IOException("Plantilla excede limite de lineas: " + lines.length);
        }
        int schema = -1;
        String id = null;
        String biome = "default";
        Vec3i spawn = null, anchor = null, generator = null, alternate = null, shop = null;
        Set<String> seenUniqueKeys = new HashSet<>();
        Map<Vec3i, String> blocks = new LinkedHashMap<>();

        for (String line : lines) {
            if (line.length() > MAX_LINE_LENGTH) {
                throw new IOException("Linea excede longitud maxima: " + line.length());
            }
            String trimmed = line.trim();
            if (trimmed.isEmpty() || trimmed.startsWith("#")) continue;
            int eq = trimmed.indexOf('=');
            if (eq <= 0 || eq == trimmed.length() - 1) {
                throw new IOException("Linea invalida en plantilla: " + trimmed);
            }
            String key = trimmed.substring(0, eq);
            String val = trimmed.substring(eq + 1);
            if (!"b".equals(key) && !seenUniqueKeys.add(key)) {
                throw new IOException("Clave duplicada en plantilla: " + key);
            }
            switch (key) {
                case "schema":
                    schema = parseIntStrict(val, "schema");
                    if (schema != SCHEMA_VERSION) {
                        throw new IOException("Schema incompatible: " + schema);
                    }
                    break;
                case "id":
                    id = val;
                    break;
                case "biome":
                    biome = sanitizeTag(val);
                    break;
                case "spawn":
                    spawn = parseVec(val);
                    break;
                case "anchor":
                    anchor = parseVec(val);
                    break;
                case "generator":
                    generator = parseVec(val);
                    break;
                case "alternateSocket":
                    alternate = parseVec(val);
                    break;
                case "shop":
                    shop = parseVec(val);
                    break;
                case "b":
                    if (blocks.size() >= IslandTemplate.MAX_BLOCKS) {
                        throw new IOException("Bloques exceden maximo permitido: " + IslandTemplate.MAX_BLOCKS);
                    }
                    int colon = val.indexOf(':');
                    if (colon <= 0 || colon == val.length() - 1) {
                        throw new IOException("Bloque malformado: " + val);
                    }
                    Vec3i pos = parseVec(val.substring(0, colon));
                    String mat = val.substring(colon + 1);
                    if (!mat.matches(MATERIAL_REGEX)) {
                        throw new IOException("Material invalido: " + mat);
                    }
                    if (blocks.containsKey(pos)) {
                        throw new IOException("Coordenada de bloque duplicada: " + pos);
                    }
                    blocks.put(pos, mat);
                    break;
                default:
                    throw new IOException("Clave desconocida en plantilla: " + key);
            }
        }
        if (schema != SCHEMA_VERSION) {
            throw new IOException("Falta cabecera schema=" + SCHEMA_VERSION);
        }
        if (id == null) {
            throw new IOException("Falta id de plantilla");
        }
        try {
            return new IslandTemplate(id, biome, blocks, spawn, anchor, generator, alternate, shop);
        } catch (IllegalArgumentException e) {
            throw new IOException(e.getMessage(), e);
        }
    }

    private static void appendMarker(StringBuilder sb, String name, Vec3i v) {
        if (v == null) return;
        validateRelCoord(v);
        sb.append(name).append('=').append(v.x).append(',').append(v.y).append(',').append(v.z).append('\n');
    }

    private static Vec3i parseVec(String s) throws IOException {
        String[] parts = s.split(",", -1);
        if (parts.length != 3 || parts[0].isEmpty() || parts[1].isEmpty() || parts[2].isEmpty()) {
            throw new IOException("Coordenada invalida: " + s);
        }
        Vec3i v = new Vec3i(
                parseIntStrict(parts[0], "x"),
                parseIntStrict(parts[1], "y"),
                parseIntStrict(parts[2], "z"));
        try {
            validateRelCoord(v);
        } catch (IllegalArgumentException e) {
            throw new IOException(e.getMessage(), e);
        }
        return v;
    }

    private static int parseIntStrict(String s, String field) throws IOException {
        try {
            return Integer.parseInt(s);
        } catch (NumberFormatException e) {
            throw new IOException("Entero invalido en " + field + ": " + s, e);
        }
    }

    private static void validateRelCoord(Vec3i v) {
        if (v.x < -MAX_REL_COORD || v.x > MAX_REL_COORD
                || v.y < -MAX_REL_COORD || v.y > MAX_REL_COORD
                || v.z < -MAX_REL_COORD || v.z > MAX_REL_COORD) {
            throw new IllegalArgumentException("Coordenada relativa fuera de limite (+/-" + MAX_REL_COORD + "): " + v);
        }
    }

    private static String sanitizeTag(String raw) {
        if (raw == null) return "default";
        String clean = raw.trim().replaceAll("[^a-zA-Z0-9_-]", "_");
        if (clean.isEmpty()) return "default";
        return clean.length() > 32 ? clean.substring(0, 32) : clean;
    }
}
