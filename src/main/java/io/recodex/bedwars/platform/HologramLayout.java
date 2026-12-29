package io.recodex.bedwars.platform;

import java.util.Locale;

/**
 * Single source of truth for clean, legible hologram & floating-item heights
 * across Java 1.8.8, 1.21.4+, 26.x, and Bedrock/Geyser.
 * Zero Bukkit dependencies for deterministic unit testing.
 */
public final class HologramLayout {
    public static final double SPINNER_Y_OFFSET = 0.45;
    public static final double HOLO_LINE_STEP = 0.28;
    public static final double GEN_HOLO_BOTTOM_OFFSET = 2.00;
    public static final double GEN_HOLO_TOP_OFFSET = GEN_HOLO_BOTTOM_OFFSET + HOLO_LINE_STEP; // 2.28
    public static final double NPC_HOLO_BOTTOM_OFFSET = 1.85;
    public static final double NPC_HOLO_TOP_OFFSET = NPC_HOLO_BOTTOM_OFFSET + HOLO_LINE_STEP; // 2.13
    public static final double BLAZE_NPC_BOOST = 0.30;

    private HologramLayout() {}

    public static double spinnerY(double floorY) {
        return floorY + SPINNER_Y_OFFSET;
    }

    public static double genBottomY(double floorY) {
        return floorY + GEN_HOLO_BOTTOM_OFFSET;
    }

    public static double genTopY(double floorY) {
        return floorY + GEN_HOLO_TOP_OFFSET;
    }

    public static double npcBottomY(double floorY, boolean blaze) {
        return floorY + NPC_HOLO_BOTTOM_OFFSET + (blaze ? BLAZE_NPC_BOOST : 0.0);
    }

    public static double npcTopY(double floorY, boolean blaze) {
        return floorY + NPC_HOLO_TOP_OFFSET + (blaze ? BLAZE_NPC_BOOST : 0.0);
    }

    /** Canonical block-cell key used to deduplicate overlapping Diamond/Emerald generators. */
    public static String cellKey(int x, int y, int z) {
        return x + "," + y + "," + z;
    }

    public static double centerCoord(int blockCoord) {
        return blockCoord + 0.5;
    }

    public static boolean isCentered(double coord) {
        if (!Double.isFinite(coord)) return false;
        double frac = coord - Math.floor(coord);
        return Math.abs(frac - 0.5) <= 0.05;
    }

    public static boolean isValidLayout(double floorY) {
        if (!Double.isFinite(floorY)) return false;
        double sp = spinnerY(floorY);
        double bot = genBottomY(floorY);
        double top = genTopY(floorY);
        return sp > floorY && bot > sp + 1.0 && top > bot;
    }

    public static String formatHeightSummary(double floorY) {
        return String.format(Locale.ROOT, "floor=%.1f spinner=%.2f holo=%.2f/%.2f",
                floorY, spinnerY(floorY), genBottomY(floorY), genTopY(floorY));
    }
}
