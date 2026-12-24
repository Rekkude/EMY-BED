package io.recodex.bedwars.platform;

import java.util.Collections;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/**
 * Dual-version sound name mapper (1.8.8 <-> 1.21.4+).
 * Pure Java — zero Bukkit linkage so it stays 1.8.8-safe and directly unit-testable.
 */
public final class SoundAdapter {
    private static final Map<String, String> MODERN_TO_LEGACY;
    private static final Map<String, String> LEGACY_TO_MODERN;

    static {
        Map<String, String> m = new java.util.LinkedHashMap<>();
        m.put("ENTITY_PLAYER_LEVELUP", "LEVEL_UP");
        m.put("ENTITY_FIREWORK_ROCKET_BLAST", "FIREWORK_BLAST");
        m.put("ENTITY_FIREWORK_ROCKET_LAUNCH", "FIREWORK_LAUNCH");
        m.put("BLOCK_NOTE_BLOCK_PLING", "NOTE_PLING");
        m.put("BLOCK_NOTE_BLOCK_BASS", "NOTE_BASS");
        m.put("BLOCK_NOTE_BLOCK_CHIME", "NOTE_PLING");
        m.put("ENTITY_EXPERIENCE_ORB_PICKUP", "ORB_PICKUP");
        m.put("ENTITY_TNT_PRIMED", "FUSE");
        m.put("ENTITY_WITHER_DEATH", "WITHER_DEATH");
        m.put("ENTITY_ENDER_DRAGON_GROWL", "ENDERDRAGON_GROWL");
        m.put("ENTITY_VILLAGER_NO", "VILLAGER_NO");
        m.put("ENTITY_VILLAGER_YES", "VILLAGER_YES");
        m.put("BLOCK_ANVIL_USE", "ANVIL_USE");
        m.put("BLOCK_CHEST_OPEN", "CHEST_OPEN");
        m.put("BLOCK_STONE_BREAK", "DIG_STONE");
        m.put("ENTITY_IRON_GOLEM_ATTACK", "IRONGOLEM_THROW");
        m.put("ENTITY_ENDERMAN_TELEPORT", "ENDERMAN_TELEPORT");
        MODERN_TO_LEGACY = Collections.unmodifiableMap(m);

        Map<String, String> rev = new HashMap<>();
        for (Map.Entry<String, String> en : m.entrySet()) {
            rev.putIfAbsent(en.getValue(), en.getKey());
        }
        LEGACY_TO_MODERN = Collections.unmodifiableMap(rev);
    }

    private SoundAdapter() {}

    public static String toModern(String name) {
        if (name == null || name.trim().isEmpty()) return "";
        String k = name.trim().toUpperCase(Locale.ROOT);
        if (MODERN_TO_LEGACY.containsKey(k)) return k;
        return LEGACY_TO_MODERN.getOrDefault(k, k);
    }

    public static String toLegacy(String name) {
        if (name == null || name.trim().isEmpty()) return "";
        String k = name.trim().toUpperCase(Locale.ROOT);
        if (LEGACY_TO_MODERN.containsKey(k)) return k;
        return MODERN_TO_LEGACY.getOrDefault(k, k);
    }

    /** Returns ordered candidate names for the target runtime (modern first if isModern, else legacy first). */
    public static String[] candidates(String name, boolean isModern) {
        String mod = toModern(name);
        String leg = toLegacy(name);
        if (mod.isEmpty()) return new String[0];
        if (mod.equals(leg)) return new String[]{mod};
        return isModern ? new String[]{mod, leg} : new String[]{leg, mod};
    }
}
