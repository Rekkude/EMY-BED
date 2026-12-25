package io.recodex.bedwars.platform;

import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import java.util.Random;

/**
 * Pure-Java rules for EMY Tools cross-mode availability + BLITZ-exclusive
 * rotating mini-events & Night Gold discounts (1.8.8 & 1.21.4 safe).
 */
public final class BlitzMiniEvents {
    public enum MiniEvent {
        TAILWIND("Viento a Favor", 20),
        FREE_BLOCKS("Bloques Gratis", 15),
        CENTER_SPARKS("Chispas del Centro", 20),
        NIGHT_GOLD("NIGHT GOLD", 10);

        public final String displayName;
        public final int durationSeconds;

        MiniEvent(String displayName, int durationSeconds) {
            this.displayName = displayName;
            this.durationSeconds = durationSeconds;
        }

        public boolean isCommon() {
            return this != NIGHT_GOLD;
        }
    }

    public enum DiscountTier {
        BLOCKS_UTILITY(0.30),
        EMY_TOOLS(0.25),
        MID_GEAR(0.18),
        NONE(0.0);

        public final double rate;

        DiscountTier(double rate) {
            this.rate = rate;
        }
    }

    public static final int[] WINDOW_SECONDS = {105, 240, 420, 570}; // 01:45, 04:00, 07:00, 09:30
    public static final int PREWARN_SECONDS = 3;
    public static final double FREE_BLOCK_CHANCE = 0.35;

    private BlitzMiniEvents() {}

    /** All 5 EMY Tools are enabled in Clásico Puro, Táctico EMY, and BLITZ. */
    public static boolean areEmyToolsEnabledForMode(String mode) {
        return mode != null && !mode.trim().isEmpty();
    }

    /** Mini-events & Night Gold are strictly exclusive to BLITZ. */
    public static boolean allowsMiniEvents(String mode) {
        return mode != null && "BLITZ".equalsIgnoreCase(mode.trim());
    }

    /** Central Supply (02:30 / 05:30) is exclusive to Táctico EMY. */
    public static boolean allowsCentralSupply(String mode) {
        return mode != null && "TACTICAL_EMY".equalsIgnoreCase(mode.trim());
    }

    /** Computes exact event weights for the given window, excluding consecutive repeat & 2nd Night Gold. */
    public static Map<MiniEvent, Integer> weightsFor(int matchSeconds, MiniEvent lastCommon, boolean nightGoldUsed) {
        Map<MiniEvent, Integer> w = new EnumMap<>(MiniEvent.class);
        if (matchSeconds < 240) {
            w.put(MiniEvent.TAILWIND, 40);
            w.put(MiniEvent.FREE_BLOCKS, 35);
            w.put(MiniEvent.CENTER_SPARKS, 25);
            w.put(MiniEvent.NIGHT_GOLD, 0);
        } else if (!nightGoldUsed) {
            w.put(MiniEvent.TAILWIND, 36);
            w.put(MiniEvent.FREE_BLOCKS, 32);
            w.put(MiniEvent.CENTER_SPARKS, 28);
            w.put(MiniEvent.NIGHT_GOLD, 4);
        } else {
            w.put(MiniEvent.TAILWIND, 38); // +2%
            w.put(MiniEvent.FREE_BLOCKS, 32);
            w.put(MiniEvent.CENTER_SPARKS, 30); // +2%
            w.put(MiniEvent.NIGHT_GOLD, 0);
        }

        if (lastCommon != null && lastCommon.isCommon()) {
            int removed = w.getOrDefault(lastCommon, 0);
            w.put(lastCommon, 0);
            if (removed > 0) {
                int remaining = 0;
                for (MiniEvent ev : MiniEvent.values()) {
                    if (ev.isCommon() && ev != lastCommon) remaining++;
                }
                int share = removed / remaining;
                int extra = removed % remaining;
                for (MiniEvent ev : MiniEvent.values()) {
                    if (ev.isCommon() && ev != lastCommon) {
                        int add = share + (extra > 0 ? 1 : 0);
                        if (extra > 0) extra--;
                        w.put(ev, w.get(ev) + add);
                    }
                }
            }
        }
        return w;
    }

    public static MiniEvent rollEvent(int matchSeconds, MiniEvent lastCommon, boolean nightGoldUsed, Random rng) {
        Map<MiniEvent, Integer> w = weightsFor(matchSeconds, lastCommon, nightGoldUsed);
        int total = 0;
        for (int v : w.values()) total += Math.max(0, v);
        if (total <= 0) return MiniEvent.TAILWIND;
        int roll = (rng == null ? new Random() : rng).nextInt(total);
        int acc = 0;
        for (MiniEvent ev : MiniEvent.values()) {
            acc += Math.max(0, w.getOrDefault(ev, 0));
            if (roll < acc) return ev;
        }
        return MiniEvent.TAILWIND;
    }

    /** Native direct Oro catalog for independent BLITZ shop (cheap rush, expensive defense). */
    public static int blitzNativeGoldPrice(String offerId, int fallbackCost) {
        if (offerId == null) return Math.max(1, fallbackCost);
        String id = offerId.trim().toLowerCase(Locale.ROOT);
        if (id.contains("wool") || id.contains("lana")) return 4;
        if (id.contains("planks") || id.contains("wood") || id.contains("madera")) return 6;
        if (id.contains("end_stone") || id.contains("piedra") || id.contains("glass") || id.contains("cristal")) return 10;
        if (id.contains("obsidian") || id.contains("obsidiana")) return 160;
        if (id.contains("diamond_sword") || id.contains("diamond_armor")) return 140;
        if (id.contains("iron_sword") || id.contains("iron_armor")) return 70;
        if (id.contains("stone_sword") || id.contains("chainmail") || id.contains("bow")) return 30;
        if (id.contains("pearl") || id.contains("perla")) return 120;
        if (id.contains("recall") || id.contains("crystal") || id.contains("anchor") || id.contains("compass") || id.contains("decoy")) return 25;
        return Math.max(1, fallbackCost);
    }

    /** Native Oro pricing for BLITZ team upgrades (replaces physical diamonds). */
    public static int blitzUpgradeGoldPrice(int diamondCost) {
        if (diamondCost <= 0) return 20;
        return Math.min(180, Math.max(20, diamondCost * 15));
    }

    /** Converts physical shop cost into balanced casino-style virtual Oro credits for BLITZ (min 1). */
    public static int blitzVirtualGoldPrice(int baseCost, String currencyMatName) {
        if (baseCost <= 0) return baseCost;
        String m = currencyMatName == null ? "" : currencyMatName.trim().toUpperCase(Locale.ROOT);
        int mult = 1;
        if (m.contains("GOLD")) mult = 4;
        else if (m.contains("DIAMOND")) mult = 15;
        else if (m.contains("EMERALD")) mult = 20;
        return Math.max(1, baseCost * mult);
    }

    /** Safe Night Gold discount: rounds down/nearest, never below 1 resource. */
    public static int nightGoldPrice(int basePrice, DiscountTier tier) {
        if (basePrice <= 0) return basePrice;
        if (tier == null || tier == DiscountTier.NONE) return basePrice;
        int discounted = (int) Math.round(basePrice * (1.0 - tier.rate));
        return Math.max(1, discounted);
    }

    /** Free Blocks applies only to basic shop building blocks (never obsidian or tactical items). */
    public static boolean isFreeBlockEligible(String matName) {
        if (matName == null) return false;
        String m = matName.trim().toUpperCase(Locale.ROOT);
        if (m.contains("OBSIDIAN") || m.contains("GLASS") && m.contains("BEACON")) return false;
        return m.endsWith("_WOOL") || "WOOL".equals(m)
                || m.endsWith("_PLANKS") || "WOOD".equals(m)
                || "END_STONE".equals(m) || "ENDER_STONE".equals(m)
                || m.endsWith("TERRACOTTA") || "HARD_CLAY".equals(m) || "STAINED_CLAY".equals(m);
    }
}
