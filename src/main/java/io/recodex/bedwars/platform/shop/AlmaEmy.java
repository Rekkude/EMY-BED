package io.recodex.bedwars.platform.shop;

import java.util.*;

/**
 * Clean-room MIT pure-Java helpers for EMY-BED Alma EMY (FASE B.6),
 * CombatProfile, real Base Forge scaling, entity caps, MatchAwardsTracker,
 * TeamPing cooldowns, and LootPop formatting. Zero Bukkit dependency.
 */
public final class AlmaEmy {
    public enum CombatProfile { FAST, TACTICAL }

    /** Real Base Forge scaling: Nv.0 normal, Nv.1 +50%, Nv.2 +100%, Nv.3 +100% + base Emerald (30s), Nv.4 +200% + base Emerald (20s). */
    public static int forgeInterval(int baseInterval, int forgeLevel, boolean turbo) {
        int lv = Math.max(0, Math.min(4, forgeLevel));
        double speedMult = 1.0;
        if (lv == 1) speedMult = 1.5;
        else if (lv == 2 || lv == 3) speedMult = 2.0;
        else if (lv >= 4) speedMult = 3.0;
        if (turbo) speedMult *= 1.25;
        return Math.max(1, (int) Math.round(baseInterval / speedMult));
    }

    /** Base island Emerald interval unlocked at Forge level 3 (30s) and accelerated at level 4 (20s). */
    public static int forgeBaseEmeraldInterval(int forgeLevel, boolean turbo) {
        if (forgeLevel < 3) return -1;
        int base = forgeLevel >= 4 ? 20 : 30;
        if (turbo) base = Math.max(1, (int) Math.round(base / 1.25));
        return base;
    }

    /** Per-player tactical ping cooldown (3s) and active duration (4s). */
    public static final class TeamPing {
        public static final long COOLDOWN_MS = 3000L;
        public static final long DURATION_MS = 4000L;
        private final Map<UUID, Long> lastMs = new HashMap<>();

        public boolean allow(UUID player, long nowMs) {
            Long prev = lastMs.get(player);
            if (prev != null && nowMs - prev < COOLDOWN_MS) return false;
            lastMs.put(player, nowMs);
            return true;
        }

        public void remove(UUID player) { lastMs.remove(player); }
        public void clearAll() { lastMs.clear(); }
    }

    /** Loot Pop exact mineral pickup formatter. */
    public static String lootPopText(String materialName, int amount) {
        int amt = Math.max(1, amount);
        if (materialName == null) return "";
        String m = materialName.toUpperCase(Locale.ROOT);
        if (m.equals("IRON_INGOT")) return "\u00a7f+" + amt + " Hierro";
        if (m.equals("GOLD_INGOT")) return "\u00a76+" + amt + " Oro";
        if (m.equals("DIAMOND")) return "\u00a7b+" + amt + " Diamante";
        if (m.equals("EMERALD")) return "\u00a7a+" + amt + " Esmeralda";
        return "";
    }

    /** Clutch detection (<= 4 HP remaining on elimination/kill). */
    public static boolean isClutchKill(double hpRemaining) {
        return hpRemaining > 0.0 && hpRemaining <= 4.0;
    }

    /** Bounded per-team utility caps (Silverfish <= 4, IronGolem <= 2, SlimePad <= 2). */
    public static final int MAX_SILVERFISH_PER_TEAM = 4;
    public static final int MAX_GOLEM_PER_TEAM = 2;
    public static final int MAX_SLIMEPAD_PER_TEAM = 2;
    public static final int SILVERFISH_TTL_SEC = 15;
    public static final int GOLEM_TTL_SEC = 240;
    public static final int SLIMEPAD_TTL_SEC = 15;

    public static boolean canSpawnForTeam(int activeCount, int maxAllowed) {
        return activeCount < maxAllowed;
    }

    /** Compact tower blueprint offsets (forward, up, right) for incremental 3-4 blocks/tick placement. */
    public static List<int[]> compactTowerOffsets() {
        List<int[]> out = new ArrayList<>();
        // Small 3x3 ring walls height 3 + ladder column + small top lip
        for (int y = 0; y < 3; y++) {
            out.add(new int[]{1, y, -1}); out.add(new int[]{1, y, 0}); out.add(new int[]{1, y, 1});
            out.add(new int[]{0, y, -1}); out.add(new int[]{0, y, 1});
            out.add(new int[]{-1, y, -1}); out.add(new int[]{-1, y, 1});
            if (y > 0) out.add(new int[]{-1, y, 0});
        }
        // Top lip
        out.add(new int[]{1, 3, -1}); out.add(new int[]{1, 3, 0}); out.add(new int[]{1, 3, 1});
        out.add(new int[]{0, 3, -1}); out.add(new int[]{0, 3, 1});
        out.add(new int[]{-1, 3, -1}); out.add(new int[]{-1, 3, 0}); out.add(new int[]{-1, 3, 1});
        return out;
    }

    /** Fun MVP awards tracker + 1-per-player GG tracker. */
    public static final class MatchAwardsTracker {
        private final Map<UUID, Integer> beds = new HashMap<>();
        private final Map<UUID, Integer> voidKills = new HashMap<>();
        private final Map<UUID, Integer> blocksPlaced = new HashMap<>();
        private final Map<UUID, Integer> clutchKills = new HashMap<>();
        private final Map<UUID, Integer> shadowKills = new HashMap<>();
        private final Set<UUID> ggSent = new HashSet<>();

        public void recordBed(UUID id) { if (id != null) beds.put(id, beds.getOrDefault(id, 0) + 1); }
        public void recordVoidKill(UUID id) { if (id != null) voidKills.put(id, voidKills.getOrDefault(id, 0) + 1); }
        public void recordBlock(UUID id) { if (id != null) blocksPlaced.put(id, blocksPlaced.getOrDefault(id, 0) + 1); }
        public void recordClutch(UUID id) { if (id != null) clutchKills.put(id, clutchKills.getOrDefault(id, 0) + 1); }
        public void recordShadowKill(UUID id) { if (id != null) shadowKills.put(id, shadowKills.getOrDefault(id, 0) + 1); }

        public boolean claimGg(UUID id) { return id != null && ggSent.add(id); }

        public static final class Award {
            public final String title;
            public final UUID winner;
            public final int value;
            public Award(String title, UUID winner, int value) {
                this.title = title; this.winner = winner; this.value = value;
            }
        }

        private static Award top(String title, Map<UUID, Integer> map) {
            UUID best = null;
            int bestVal = 0;
            for (Map.Entry<UUID, Integer> en : map.entrySet()) {
                if (en.getValue() > bestVal) { best = en.getKey(); bestVal = en.getValue(); }
            }
            return best == null ? null : new Award(title, best, bestVal);
        }

        public List<Award> computeAwards(UUID lastStanding) {
            List<Award> out = new ArrayList<>();
            Award a;
            if ((a = top("Demolici\u00f3n", beds)) != null) out.add(a);
            if ((a = top("Pesadilla del Vac\u00edo", voidKills)) != null) out.add(a);
            if ((a = top("Arquitecto", blocksPlaced)) != null) out.add(a);
            if ((a = top("Sombra", shadowKills)) != null) out.add(a);
            if ((a = top("\u00a1CLUTCH!", clutchKills)) != null) out.add(a);
            if (lastStanding != null) out.add(new Award("\u00daltimo en pie", lastStanding, 1));
            return out;
        }

        public void clearAll() {
            beds.clear(); voidKills.clear(); blocksPlaced.clear();
            clutchKills.clear(); shadowKills.clear(); ggSent.clear();
        }
    }

    private AlmaEmy() {}
}
