package io.recodex.bedwars.platform;

import java.util.UUID;

public final class HallOfLegendsTest {
    private static int assertions = 0;

    private static void check(boolean cond, String msg) {
        assertions++;
        if (!cond) throw new AssertionError("HallOfLegendsTest FAILED: " + msg);
    }

    public static void main(String[] args) {
        // 1. Style presets & fallback
        check(HallOfLegendsRules.Style.parseSafe("emy") == HallOfLegendsRules.Style.EMY, "emy preset");
        check(HallOfLegendsRules.Style.parseSafe("MEDIEVAL") == HallOfLegendsRules.Style.MEDIEVAL, "medieval preset");
        check(HallOfLegendsRules.Style.parseSafe("obsidian") == HallOfLegendsRules.Style.OBSIDIAN, "obsidian preset");
        check(HallOfLegendsRules.Style.parseSafe("minimal") == HallOfLegendsRules.Style.MINIMAL, "minimal preset");
        check(HallOfLegendsRules.Style.parseSafe("unknown") == HallOfLegendsRules.Style.EMY, "invalid falls back to emy");
        check(HallOfLegendsRules.Style.EMY.placesBlocks(), "emy places blocks");
        check(!HallOfLegendsRules.Style.MINIMAL.placesBlocks(), "minimal does not place blocks");

        // 2. Render-distance gate & rotation wrap
        check(HallOfLegendsRules.shouldAnimate(100.0, 48.0), "animates within 48 blocks");
        check(!HallOfLegendsRules.shouldAnimate(49.0 * 49.0, 48.0), "stops animating beyond 48 blocks");
        check(HallOfLegendsRules.nextRotationYaw(358.0, 2.5) == 0.5, "yaw wraps cleanly modulo 360");

        // 3. Hologram & click summary formatting
        HallOfLegendsRules.LegendSnapshot snap = new HallOfLegendsRules.LegendSnapshot(
                1, UUID.randomUUID(), "ElRecode", 42L, 19L, "F\u00e9nix Dorado");
        String line1 = HallOfLegendsRules.formatLine("&6&l#%rank% &f%player%", snap);
        check(line1.contains("#1") && line1.contains("ElRecode"), "hologram line formatted");
        String summary = HallOfLegendsRules.formatSummary(snap, HallOfLegendsRules.Style.OBSIDIAN);
        check(summary.contains("Top #1") && summary.contains("42") && summary.contains("19") && summary.contains("F\u00e9nix Dorado"), "click summary contains all fields");

        // 4. Pedestal heights
        check(HallOfLegendsRules.pedestalHeightForRank(1) > HallOfLegendsRules.pedestalHeightForRank(2), "top 1 taller than top 2");
        check(HallOfLegendsRules.pedestalHeightForRank(2) > HallOfLegendsRules.pedestalHeightForRank(3), "top 2 taller than top 3");

        System.out.println("PASS HallOfLegendsTest " + assertions + " assertions");
    }
}
