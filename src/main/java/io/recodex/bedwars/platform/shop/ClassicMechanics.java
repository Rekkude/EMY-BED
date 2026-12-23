package io.recodex.bedwars.platform.shop;

import java.util.*;

/**
 * Clean-room MIT pure-Java mechanics for EMY-BED CLASSIC:
 * - Adaptive 5-tier bed defense evolution + recycling
 * - Calibrated TNT / Fireball linear falloff impulses
 * - Siege Pulse cooldown, Bounty streaks, Recall channeling, Clutch Pad geometry
 */
public final class ClassicMechanics {
    public enum ClassicProfile { PURO, PLUS }

    public enum DefenseLayer {
        NONE(0, "Sin capa", "AIR", "AIR", 1, 0, ShopCatalog.Currency.IRON),
        WOOL(1, "Lana", "WHITE_WOOL", "WOOL", 16, 4, ShopCatalog.Currency.IRON),
        WOOD(2, "Madera", "OAK_PLANKS", "WOOD", 16, 4, ShopCatalog.Currency.GOLD),
        END_STONE(3, "Piedra del End", "END_STONE", "ENDER_STONE", 12, 24, ShopCatalog.Currency.IRON),
        GLASS(4, "Cristal Anti-TNT", "GLASS", "GLASS", 4, 12, ShopCatalog.Currency.IRON),
        OBSIDIAN(5, "Obsidiana", "OBSIDIAN", "OBSIDIAN", 4, 4, ShopCatalog.Currency.EMERALD);

        public final int level;
        public final String displayEs;
        public final String materialModern;
        public final String materialLegacy;
        public final int bundleSize;
        public final int bundlePrice;
        public final ShopCatalog.Currency currency;

        DefenseLayer(int level, String displayEs, String materialModern, String materialLegacy,
                     int bundleSize, int bundlePrice, ShopCatalog.Currency currency) {
            this.level = level;
            this.displayEs = displayEs;
            this.materialModern = materialModern;
            this.materialLegacy = materialLegacy;
            this.bundleSize = bundleSize;
            this.bundlePrice = bundlePrice;
            this.currency = currency;
        }

        public static DefenseLayer byLevel(int lv) {
            for (DefenseLayer l : values()) if (l.level == lv) return l;
            return NONE;
        }

        public static DefenseLayer fromMaterialName(String name) {
            if (name == null) return NONE;
            String m = name.toUpperCase(Locale.ROOT);
            if (m.equals("AIR")) return NONE;
            if (m.endsWith("WOOL")) return WOOL;
            if (m.endsWith("PLANKS") || m.equals("WOOD")) return WOOD;
            if (m.equals("END_STONE") || m.equals("ENDER_STONE")) return END_STONE;
            if (m.contains("GLASS")) return GLASS;
            if (m.equals("OBSIDIAN")) return OBSIDIAN;
            return NONE;
        }
    }

    public static final class AdaptivePlan {
        public final int currentMinLevel;
        public final int coveredCount; // blocks >= 1
        public final DefenseLayer nextLayer; // null if all 8 are OBSIDIAN
        public final List<Integer> indicesToReplace;
        public final Map<DefenseLayer, Integer> recycledCounts;

        public AdaptivePlan(int currentMinLevel, int coveredCount, DefenseLayer nextLayer,
                            List<Integer> indicesToReplace, Map<DefenseLayer, Integer> recycledCounts) {
            this.currentMinLevel = currentMinLevel;
            this.coveredCount = coveredCount;
            this.nextLayer = nextLayer;
            this.indicesToReplace = indicesToReplace;
            this.recycledCounts = recycledCounts;
        }

        public boolean isMaxed() { return nextLayer == null; }
        public int neededBlocks() { return indicesToReplace.size(); }
    }

    /**
     * Plans a 1-click adaptive upgrade over the 8 bed shell positions.
     * Replaces ONLY AIR or player-placed blocks strictly weaker than nextLayer.
     * Never touches protected/map blocks or the bed itself.
     */
    public static AdaptivePlan planAdaptiveDefense(int[] shellLevels, boolean[] playerPlaced, boolean[] blocked) {
        int minLv = 5;
        int covered = 0;
        boolean anyUpgradable = false;
        for (int i = 0; i < shellLevels.length; i++) {
            int lv = Math.max(0, Math.min(5, shellLevels[i]));
            if (lv > 0) covered++;
            if (blocked[i]) continue;
            if (lv == 0 || playerPlaced[i]) {
                if (lv < minLv) minLv = lv;
                if (lv < 5) anyUpgradable = true;
            }
        }
        if (!anyUpgradable || minLv >= 5) {
            return new AdaptivePlan(5, covered, null, Collections.emptyList(), Collections.emptyMap());
        }
        DefenseLayer target = DefenseLayer.byLevel(minLv + 1);
        List<Integer> toReplace = new ArrayList<>();
        Map<DefenseLayer, Integer> recycled = new LinkedHashMap<>();
        for (int i = 0; i < shellLevels.length; i++) {
            if (blocked[i]) continue;
            int lv = Math.max(0, Math.min(5, shellLevels[i]));
            if (lv == 0) {
                toReplace.add(i);
            } else if (playerPlaced[i] && lv < target.level) {
                toReplace.add(i);
                DefenseLayer old = DefenseLayer.byLevel(lv);
                recycled.put(old, recycled.getOrDefault(old, 0) + 1);
            }
        }
        return new AdaptivePlan(minLv, covered, target, toReplace, recycled);
    }

    public static final class BlastVelocity {
        public final double vx, vy, vz;
        public final double damage;
        public final boolean hit;

        public BlastVelocity(double vx, double vy, double vz, double damage, boolean hit) {
            this.vx = vx;
            this.vy = vy;
            this.vz = vz;
            this.damage = damage;
            this.hit = hit;
        }
    }

    public static final double TNT_RADIUS = 4.8;
    public static final double TNT_MAX_HORIZ = 1.15;
    public static final double TNT_MAX_VERT = 0.88;
    public static final double TNT_EXTRA_Y = 0.28;
    public static final double TNT_SELF_MAX_DMG = 4.0;

    public static final double FIREBALL_RADIUS = 3.8;
    public static final double FIREBALL_MAX_HORIZ = 0.98;
    public static final double FIREBALL_MAX_VERT = 0.78;
    public static final double FIREBALL_EXTRA_Y = 0.24;
    public static final double FIREBALL_SELF_MAX_DMG = 3.0;

    /** Linear falloff blast velocity and bounded damage (replaces velocity cleanly, never stacks unboundedly). */
    public static BlastVelocity computeBlastVelocity(boolean isFireball, double dx, double dy, double dz, boolean isSelf) {
        double radius = isFireball ? FIREBALL_RADIUS : TNT_RADIUS;
        double maxH = isFireball ? FIREBALL_MAX_HORIZ : TNT_MAX_HORIZ;
        double maxV = isFireball ? FIREBALL_MAX_VERT : TNT_MAX_VERT;
        double extraY = isFireball ? FIREBALL_EXTRA_Y : TNT_EXTRA_Y;
        double selfCap = isFireball ? FIREBALL_SELF_MAX_DMG : TNT_SELF_MAX_DMG;
        double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (dist >= radius) return new BlastVelocity(0, 0, 0, 0, false);
        double falloff = Math.max(0.0, 1.0 - dist / radius);
        double safeDist = Math.max(0.35, dist);
        double nx = dx / safeDist;
        double ny = dy / safeDist;
        double nz = dz / safeDist;
        double hScale = maxH * falloff;
        double vx = clamp(nx * hScale, -maxH, maxH);
        double vz = clamp(nz * hScale, -maxH, maxH);
        double vy = clamp((ny * 0.45 + 0.55) * maxV * falloff + extraY * falloff, 0.0, maxV);
        double dmg = isSelf ? clamp(selfCap * falloff, 0.0, selfCap) : clamp(7.0 * falloff + 1.0, 0.0, 8.0);
        return new BlastVelocity(vx, vy, vz, dmg, true);
    }

    private static double clamp(double v, double lo, double hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    /** Formats TNT countdown label for floating ArmorStand marker. */
    public static String tntCountdownLabel(int remainingTicks) {
        double secs = Math.max(0.0, remainingTicks / 20.0);
        if (secs > 1.8) return "\u00a7a\u00a7l" + String.format(Locale.ROOT, "%.1fs", secs);
        if (secs > 1.2) return "\u00a7e\u00a7l" + String.format(Locale.ROOT, "%.1fs", secs);
        if (secs > 0.7) return "\u00a76\u00a7l" + String.format(Locale.ROOT, "%.1fs", secs);
        return "\u00a7c\u00a7l" + String.format(Locale.ROOT, "%.1fs", secs);
    }

    /** Idea 2: Siege Pulse 2.5s per-team cooldown. */
    public static final class SiegePulseCooldown {
        public static final long COOLDOWN_MS = 2500L;
        private final Map<String, Long> lastMs = new HashMap<>();

        public boolean allow(String teamKey, long nowMs) {
            Long prev = lastMs.get(teamKey);
            if (prev != null && nowMs - prev < COOLDOWN_MS) return false;
            lastMs.put(teamKey, nowMs);
            return true;
        }

        public void clearTeam(String teamKey) { lastMs.remove(teamKey); }
        public void clearAll() { lastMs.clear(); }
    }

    /** Idea 3: Bounty streaks (3+ consecutive kills). */
    public static final class BountyTracker {
        public static final int THRESHOLD = 3;
        private final Map<UUID, Integer> streaks = new HashMap<>();

        public int onKill(UUID killer) {
            int next = streaks.getOrDefault(killer, 0) + 1;
            streaks.put(killer, next);
            return next;
        }

        public boolean hasBounty(UUID id) {
            return streaks.getOrDefault(id, 0) >= THRESHOLD;
        }

        public int streak(UUID id) {
            return streaks.getOrDefault(id, 0);
        }

        /** Resets victim streak and returns true if victim carried a bounty. */
        public boolean onDeath(UUID victim) {
            Integer prev = streaks.remove(victim);
            return prev != null && prev >= THRESHOLD;
        }

        public void remove(UUID id) { streaks.remove(id); }
        public void clearAll() { streaks.clear(); }
    }

    /** Idea 4: Clutch Pad temporary glass offsets (5-block cross beneath feet). */
    public static int[][] clutchPadOffsets() {
        return new int[][] { {0, -1, 0}, {1, -1, 0}, {-1, -1, 0}, {0, -1, 1}, {0, -1, -1} };
    }

    /** Idea 6: Recall channeling (stay still 4s, zero >=1 HP damage). */
    public static final class RecallChannel {
        public static final long DURATION_MS = 4000L;
        public static final double MAX_MOVE_SQ = 0.15 * 0.15;
        public final double ox, oy, oz;
        public final long startMs;

        public RecallChannel(double ox, double oy, double oz, long startMs) {
            this.ox = ox;
            this.oy = oy;
            this.oz = oz;
            this.startMs = startMs;
        }

        public enum Status { CHANNELING, CANCELLED_MOVE, CANCELLED_DAMAGE, COMPLETE }

        public Status check(long nowMs, double x, double y, double z, boolean tookSignificantDamage) {
            if (tookSignificantDamage) return Status.CANCELLED_DAMAGE;
            double dx = x - ox, dy = y - oy, dz = z - oz;
            if (dx * dx + dy * dy + dz * dz > MAX_MOVE_SQ) return Status.CANCELLED_MOVE;
            if (nowMs - startMs >= DURATION_MS) return Status.COMPLETE;
            return Status.CHANNELING;
        }
    }

    private ClassicMechanics() {}
}
