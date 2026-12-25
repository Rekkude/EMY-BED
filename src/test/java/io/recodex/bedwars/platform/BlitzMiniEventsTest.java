package io.recodex.bedwars.platform;

import java.util.Map;
import java.util.Random;

public final class BlitzMiniEventsTest {
    private static int assertions = 0;

    private static void check(boolean cond, String msg) {
        if (!cond) throw new AssertionError("FAIL: " + msg);
        assertions++;
    }

    public static void main(String[] args) {
        // 1. Mode isolation & EMY Tools across all modes
        check(BlitzMiniEvents.areEmyToolsEnabledForMode("CLASSIC_PURE"), "tools enabled in CLASSIC_PURE");
        check(BlitzMiniEvents.areEmyToolsEnabledForMode("TACTICAL_EMY"), "tools enabled in TACTICAL_EMY");
        check(BlitzMiniEvents.areEmyToolsEnabledForMode("BLITZ"), "tools enabled in BLITZ");

        check(!BlitzMiniEvents.allowsMiniEvents("CLASSIC_PURE"), "no mini-events in CLASSIC_PURE");
        check(!BlitzMiniEvents.allowsMiniEvents("TACTICAL_EMY"), "no mini-events in TACTICAL_EMY");
        check(BlitzMiniEvents.allowsMiniEvents("BLITZ"), "mini-events enabled in BLITZ");
        check(BlitzMiniEvents.allowsCentralSupply("TACTICAL_EMY"), "central supply in TACTICAL_EMY");
        check(!BlitzMiniEvents.allowsCentralSupply("CLASSIC_PURE"), "no central supply in CLASSIC_PURE");

        // 2. Weight distribution: 01:45 excludes Night Gold (0%)
        Map<BlitzMiniEvents.MiniEvent, Integer> w105 = BlitzMiniEvents.weightsFor(105, null, false);
        check(w105.get(BlitzMiniEvents.MiniEvent.TAILWIND) == 40, "01:45 tailwind 40%");
        check(w105.get(BlitzMiniEvents.MiniEvent.FREE_BLOCKS) == 35, "01:45 free blocks 35%");
        check(w105.get(BlitzMiniEvents.MiniEvent.CENTER_SPARKS) == 25, "01:45 center sparks 25%");
        check(w105.get(BlitzMiniEvents.MiniEvent.NIGHT_GOLD) == 0, "01:45 night gold 0%");

        // 3. 04:00+ full pool (36/32/28/4)
        Map<BlitzMiniEvents.MiniEvent, Integer> w240 = BlitzMiniEvents.weightsFor(240, null, false);
        check(w240.get(BlitzMiniEvents.MiniEvent.TAILWIND) == 36, "04:00 tailwind 36%");
        check(w240.get(BlitzMiniEvents.MiniEvent.FREE_BLOCKS) == 32, "04:00 free blocks 32%");
        check(w240.get(BlitzMiniEvents.MiniEvent.CENTER_SPARKS) == 28, "04:00 center sparks 28%");
        check(w240.get(BlitzMiniEvents.MiniEvent.NIGHT_GOLD) == 4, "04:00 night gold 4%");

        // 4. After Night Gold: +2% tailwind (38%), +2% sparks (30%), 0% Night Gold
        Map<BlitzMiniEvents.MiniEvent, Integer> wAfter = BlitzMiniEvents.weightsFor(420, null, true);
        check(wAfter.get(BlitzMiniEvents.MiniEvent.TAILWIND) == 38, "post-NG tailwind 38%");
        check(wAfter.get(BlitzMiniEvents.MiniEvent.FREE_BLOCKS) == 32, "post-NG free blocks 32%");
        check(wAfter.get(BlitzMiniEvents.MiniEvent.CENTER_SPARKS) == 30, "post-NG sparks 30%");
        check(wAfter.get(BlitzMiniEvents.MiniEvent.NIGHT_GOLD) == 0, "second Night Gold blocked");

        // 5. No consecutive repeat of common event
        Random rng = new Random(42L);
        for (int i = 0; i < 25; i++) {
            BlitzMiniEvents.MiniEvent ev = BlitzMiniEvents.rollEvent(240, BlitzMiniEvents.MiniEvent.TAILWIND, false, rng);
            check(ev != BlitzMiniEvents.MiniEvent.TAILWIND, "never repeats TAILWIND consecutively");
        }

        // 6. Casino-style virtual Oro conversion in BLITZ + Night Gold discounts (min 1, exclusions untouched)
        check(BlitzMiniEvents.blitzNativeGoldPrice("wool_16", 4) == 4, "BLITZ native wool 4 Oro");
        check(BlitzMiniEvents.blitzNativeGoldPrice("obsidian", 4) == 160, "BLITZ native obsidian 160 Oro");
        check(BlitzMiniEvents.blitzNativeGoldPrice("iron_armor", 12) == 70, "BLITZ native iron armor 70 Oro");
        check(BlitzMiniEvents.blitzNativeGoldPrice("recall_tool", 1) == 25, "BLITZ native EMY tool 25 Oro");
        check(BlitzMiniEvents.blitzUpgradeGoldPrice(2) == 30, "BLITZ upgrade 2 dia -> 30 Oro");
        check(BlitzMiniEvents.nightGoldPrice(BlitzMiniEvents.blitzNativeGoldPrice("wool_16", 4), BlitzMiniEvents.DiscountTier.BLOCKS_UTILITY) == 3, "Night Gold -30% on native wool");
        check(BlitzMiniEvents.blitzVirtualGoldPrice(4, "IRON_INGOT") == 4, "4 iron -> 4 virtual Oro");
        check(BlitzMiniEvents.blitzVirtualGoldPrice(4, "GOLD_INGOT") == 16, "4 gold -> 16 virtual Oro");
        check(BlitzMiniEvents.blitzVirtualGoldPrice(6, "EMERALD") == 120, "6 emerald -> 120 virtual Oro");
        check(BlitzMiniEvents.blitzVirtualGoldPrice(8, "DIAMOND") == 120, "8 diamond -> 120 virtual Oro");
        int ngBlocks = BlitzMiniEvents.nightGoldPrice(BlitzMiniEvents.blitzVirtualGoldPrice(10, "IRON_INGOT"), BlitzMiniEvents.DiscountTier.BLOCKS_UTILITY);
        check(ngBlocks == 7, "Night Gold -30% on 10 virtual Oro = 7");
        check(BlitzMiniEvents.nightGoldPrice(10, BlitzMiniEvents.DiscountTier.BLOCKS_UTILITY) == 7, "-30% of 10 = 7");
        check(BlitzMiniEvents.nightGoldPrice(1, BlitzMiniEvents.DiscountTier.BLOCKS_UTILITY) == 1, "min 1 resource");
        check(BlitzMiniEvents.nightGoldPrice(8, BlitzMiniEvents.DiscountTier.EMY_TOOLS) == 6, "-25% of 8 = 6");
        check(BlitzMiniEvents.nightGoldPrice(10, BlitzMiniEvents.DiscountTier.MID_GEAR) == 8, "-18% of 10 = 8");
        check(BlitzMiniEvents.nightGoldPrice(4, BlitzMiniEvents.DiscountTier.NONE) == 4, "NONE stays full price");

        // 7. Free Blocks eligibility (never obsidian)
        check(BlitzMiniEvents.isFreeBlockEligible("WHITE_WOOL"), "wool eligible");
        check(BlitzMiniEvents.isFreeBlockEligible("OAK_PLANKS"), "planks eligible");
        check(BlitzMiniEvents.isFreeBlockEligible("END_STONE"), "end stone eligible");
        check(!BlitzMiniEvents.isFreeBlockEligible("OBSIDIAN"), "obsidian excluded");
        check(!BlitzMiniEvents.isFreeBlockEligible("TNT"), "tactical/TNT excluded");

        System.out.println("PASS BlitzMiniEventsTest " + assertions + " assertions");
    }
}
