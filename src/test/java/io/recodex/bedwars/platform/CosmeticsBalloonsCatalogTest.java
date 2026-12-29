package io.recodex.bedwars.platform;

import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Deterministic unit tests for BalloonCatalog:
 * - Dynamic PLAYER_HEAD ("Tu Cabeza") exists and is marked dynamic
 * - Zero duplicate IDs & 100% retrocompatibility with all 16 legacy IDs
 * - Non-empty modern & legacy icons (1.8.8 / 1.21.4 safe)
 * - Balanced, positive, monotonically increasing prices by rarity tier
 * - Editable price override & enabled toggle
 */
public final class CosmeticsBalloonsCatalogTest {
    private static int checks = 0;

    private static void ok(boolean cond, String msg) {
        checks++;
        if (!cond) throw new AssertionError("FAIL: " + msg);
    }

    public static void main(String[] args) {
        List<BalloonCatalog.BalloonDef> all = BalloonCatalog.all();
        ok(all.size() >= 28, "catalog expanded (" + all.size() + " balloons)");
        ok(!BalloonCatalog.hasDuplicates(), "zero duplicate balloon IDs");

        // Dynamic PLAYER_HEAD ("Tu Cabeza")
        BalloonCatalog.BalloonDef ph = BalloonCatalog.find("PLAYER_HEAD");
        ok(ph != null && ph.isDynamicPlayerHead() && ph.label.equals("Tu Cabeza"), "PLAYER_HEAD Tu Cabeza present & dynamic");
        ok(ph.rarity == BalloonCatalog.Rarity.EPIC, "PLAYER_HEAD is EPIC tier");

        // Retrocompatibility with all 16 previous IDs + legacy aliases
        String[] legacyIds = {
                "NONE", "CLASSIC", "CASINO_CHIP", "AMETHYST_CRYSTAL", "GOLD", "EMERALD",
                "DIAMOND", "CRIMSON", "OBSIDIAN", "BLAZE", "ICE", "POKEBALL",
                "PLANET", "DRAGON", "STEAMPUNK", "PLAYER_HEAD", "BLAZE_FIRE", "ICE_CYAN"
        };
        for (String lid : legacyIds) {
            ok(BalloonCatalog.find(lid) != null, "legacy ID preserved: " + lid);
        }

        // New requested balloons present
        String[] newIds = {"SLIME", "SEA_LANTERN", "CLASSIC_CYAN", "CREEPER", "ENDERMAN", "TNT", "MAGMA", "GOLDEN_APPLE", "FLYING_BED", "FALLOUT_CORE", "BACKROOMS_ZERO", "ROYAL_CROWN", "WITHER", "COSMIC_STAR"};
        for (String nid : newIds) {
            ok(BalloonCatalog.find(nid) != null, "new balloon present: " + nid);
        }

        // Icons & prices strictly valid and increasing by rarity tier
        long maxFree = 0, minCommon = Long.MAX_VALUE, maxCommon = 0;
        long minRare = Long.MAX_VALUE, maxRare = 0;
        long minEpic = Long.MAX_VALUE, maxEpic = 0;
        long minLeg = Long.MAX_VALUE;
        for (BalloonCatalog.BalloonDef d : all) {
            ok(d.modernIcon != null && !d.modernIcon.isEmpty(), d.id + " has modernIcon");
            ok(d.legacyIcon != null && !d.legacyIcon.isEmpty(), d.id + " has legacyIcon");
            ok(d.defaultPrice >= 0L, d.id + " non-negative price");
            ok(d.shortDesc != null && !d.shortDesc.isEmpty(), d.id + " has shortDesc");
            switch (d.rarity) {
                case FREE: maxFree = Math.max(maxFree, d.defaultPrice); break;
                case COMMON: minCommon = Math.min(minCommon, d.defaultPrice); maxCommon = Math.max(maxCommon, d.defaultPrice); break;
                case RARE: minRare = Math.min(minRare, d.defaultPrice); maxRare = Math.max(maxRare, d.defaultPrice); break;
                case EPIC: minEpic = Math.min(minEpic, d.defaultPrice); maxEpic = Math.max(maxEpic, d.defaultPrice); break;
                case LEGENDARY: minLeg = Math.min(minLeg, d.defaultPrice); break;
            }
        }
        ok(maxFree == 0L, "FREE tier price is 0");
        ok(minCommon >= BalloonCatalog.BASE_PRICE && maxCommon < minRare, "COMMON < RARE monotonic");
        ok(maxRare < minEpic, "RARE < EPIC monotonic");
        ok(maxEpic < minLeg, "EPIC < LEGENDARY monotonic");

        // Editable price overrides & enable toggles
        Map<String, Long> ov = new HashMap<>();
        ov.put("PLAYER_HEAD", 3500L);
        ok(BalloonCatalog.effectivePrice("PLAYER_HEAD", ov) == 3500L, "price override applied");
        ok(BalloonCatalog.effectivePrice("SLIME", ov) == 800L, "unoverridden balloon uses default");
        Map<String, Boolean> en = new HashMap<>();
        en.put("TNT", Boolean.FALSE);
        ok(!BalloonCatalog.isEnabled("TNT", en), "toggle OFF respected");
        ok(BalloonCatalog.isEnabled("SLIME", Collections.emptyMap()), "default enabled true");

        System.out.println("PASS CosmeticsBalloonsCatalogTest " + checks + " assertions (balloons=" + all.size() + ")");
    }
}
