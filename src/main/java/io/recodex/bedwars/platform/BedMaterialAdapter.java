package io.recodex.bedwars.platform;

import java.util.Collections;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Dual-version team bed color/material adapter (1.8.8 BED_BLOCK <-> 1.21.4 *_BED).
 * Pure Java — zero Bukkit linkage so it stays 1.8.8-safe and directly unit-testable.
 */
public final class BedMaterialAdapter {
    private static final String[] TEAM_DEFAULTS = {
            "RED", "BLUE", "LIME", "YELLOW", "AQUA", "WHITE", "PINK", "GRAY"
    };

    private static final Map<String, String> ALIASES;
    private static final Map<String, Byte> LEGACY_WOOL_DATA;

    static {
        Map<String, String> a = new HashMap<>();
        a.put("RED", "RED");
        a.put("BLUE", "BLUE");
        a.put("GREEN", "GREEN");
        a.put("LIME", "LIME");
        a.put("YELLOW", "YELLOW");
        a.put("AQUA", "LIGHT_BLUE");
        a.put("LIGHT_BLUE", "LIGHT_BLUE");
        a.put("CYAN", "CYAN");
        a.put("WHITE", "WHITE");
        a.put("PINK", "PINK");
        a.put("PURPLE", "PURPLE");
        a.put("MAGENTA", "MAGENTA");
        a.put("ORANGE", "ORANGE");
        a.put("GRAY", "GRAY");
        a.put("LIGHT_GRAY", "LIGHT_GRAY");
        a.put("BLACK", "BLACK");
        ALIASES = Collections.unmodifiableMap(a);

        Map<String, Byte> d = new HashMap<>();
        d.put("WHITE", (byte) 0);
        d.put("ORANGE", (byte) 1);
        d.put("MAGENTA", (byte) 2);
        d.put("LIGHT_BLUE", (byte) 3);
        d.put("YELLOW", (byte) 4);
        d.put("LIME", (byte) 5);
        d.put("PINK", (byte) 6);
        d.put("GRAY", (byte) 7);
        d.put("LIGHT_GRAY", (byte) 8);
        d.put("CYAN", (byte) 9);
        d.put("PURPLE", (byte) 10);
        d.put("BLUE", (byte) 11);
        d.put("GREEN", (byte) 13);
        d.put("RED", (byte) 14);
        d.put("BLACK", (byte) 15);
        LEGACY_WOOL_DATA = Collections.unmodifiableMap(d);
    }

    private BedMaterialAdapter() {}

    public static String normalizeColor(String raw) {
        if (raw == null || raw.trim().isEmpty()) return "RED";
        String k = raw.trim().toUpperCase(Locale.ROOT);
        if (k.endsWith("_BED")) k = k.substring(0, k.length() - 4);
        return ALIASES.getOrDefault(k, "RED");
    }

    public static String defaultColorForTeam(int teamIndex) {
        int idx = Math.floorMod(teamIndex, TEAM_DEFAULTS.length);
        return normalizeColor(TEAM_DEFAULTS[idx]);
    }

    public static String modernBedMaterial(String color) {
        return normalizeColor(color) + "_BED";
    }

    public static String bedMaterialForRuntime(String color, boolean isModern) {
        return isModern ? modernBedMaterial(color) : "BED_BLOCK";
    }

    public static byte legacyWoolData(String color) {
        return LEGACY_WOOL_DATA.getOrDefault(normalizeColor(color), (byte) 14);
    }
}
