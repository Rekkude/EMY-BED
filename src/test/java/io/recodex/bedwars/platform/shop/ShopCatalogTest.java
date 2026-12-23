package io.recodex.bedwars.platform.shop;

import java.util.*;

/** Unit tests for ShopCatalog, PlayerLoadout, tab filtering, scaling, and explosion matrix. */
public final class ShopCatalogTest {
    private static int assertions;

    private static void check(boolean cond, String msg) {
        assertions++;
        if (!cond) throw new AssertionError("FAIL: " + msg);
    }

    public static void main(String[] args) {
        // 1. Strict tab filtering for all 8 tabs
        List<ShopCatalog.OfferDef> quick = ShopCatalog.offersForTab(ShopCatalog.Tab.QUICK);
        check(quick.size() == 21, "QUICK has exact 21 slots");
        Set<String> quickIds = new HashSet<>();
        for (ShopCatalog.OfferDef d : quick) check(quickIds.add(d.id), "no duplicate in QUICK: " + d.id);

        List<ShopCatalog.OfferDef> weapons = ShopCatalog.offersForTab(ShopCatalog.Tab.WEAPONS);
        check(weapons.size() == 4, "WEAPONS has 4 items");
        check(weapons.stream().allMatch(o -> o.category == ShopCatalog.Tab.WEAPONS), "WEAPONS strictly filtered");

        List<ShopCatalog.OfferDef> armor = ShopCatalog.offersForTab(ShopCatalog.Tab.ARMOR);
        check(armor.size() == 3, "ARMOR has 3 sets");
        check(armor.stream().allMatch(o -> o.category == ShopCatalog.Tab.ARMOR), "ARMOR strictly filtered");

        List<ShopCatalog.OfferDef> ranged = ShopCatalog.offersForTab(ShopCatalog.Tab.RANGED);
        check(ranged.size() == 4, "RANGED has 4 items");
        check(ranged.stream().allMatch(o -> o.category == ShopCatalog.Tab.RANGED), "RANGED strictly filtered");

        List<ShopCatalog.OfferDef> tools = ShopCatalog.offersForTab(ShopCatalog.Tab.TOOLS);
        check(tools.size() == 3, "TOOLS has 3 items");

        List<ShopCatalog.OfferDef> blocks = ShopCatalog.offersForTab(ShopCatalog.Tab.BLOCKS);
        check(blocks.size() == 7, "BLOCKS has 7 items");

        List<ShopCatalog.OfferDef> potions = ShopCatalog.offersForTab(ShopCatalog.Tab.POTIONS);
        check(potions.size() == 5, "POTIONS has 5 items");

        List<ShopCatalog.OfferDef> utility = ShopCatalog.offersForTab(ShopCatalog.Tab.UTILITY);
        check(utility.size() == 14, "UTILITY has 14 items (incl. Clutch Pad, Recall, Smoke, SlimePad)");

        // 2. Progress bars (0%, partial, 100%, overflow)
        String b0 = ShopCatalog.progressBar(0, 40, 5);
        check(b0.contains("\u25b1\u25b1\u25b1\u25b1\u25b1") && !b0.contains("\u25b0"), "0% bar empty");
        String bHalf = ShopCatalog.progressBar(24, 40, 5);
        check(bHalf.contains("\u25b0\u25b0\u25b0") && bHalf.contains("\u25b1\u25b1"), "partial bar 3/5");
        String bFull = ShopCatalog.progressBar(40, 40, 5);
        check(bFull.contains("\u25b0\u25b0\u25b0\u25b0\u25b0") && !bFull.contains("\u25b1"), "100% bar full");
        String bOver = ShopCatalog.progressBar(99, 40, 5);
        check(bOver.equals(bFull), "overflow bar clamps to 100%");

        // 3. PlayerLoadout progression & death rules
        PlayerLoadout.Registry reg = new PlayerLoadout.Registry();
        UUID id = UUID.randomUUID();
        PlayerLoadout l = reg.get(id);
        check(l.canBuy(ShopCatalog.TierGroup.SWORD, 1), "can buy stone sword");
        check(l.applyBuy(ShopCatalog.TierGroup.SWORD, 2), "buy iron sword");
        check(!l.canBuy(ShopCatalog.TierGroup.SWORD, 1), "cannot downgrade sword");
        check(!l.canBuy(ShopCatalog.TierGroup.SWORD, 2), "cannot rebuy same sword");
        check(l.applyBuy(ShopCatalog.TierGroup.ARMOR, 2), "buy iron armor");
        check(!l.canBuy(ShopCatalog.TierGroup.ARMOR, 1), "cannot downgrade armor");
        check(l.applyBuy(ShopCatalog.TierGroup.PICKAXE, 1), "pick 1");
        check(l.applyBuy(ShopCatalog.TierGroup.PICKAXE, 1), "pick 2");
        check(l.applyBuy(ShopCatalog.TierGroup.PICKAXE, 1), "pick 3");
        check(l.applyBuy(ShopCatalog.TierGroup.SHEARS, 1), "buy shears");
        check(!l.canBuy(ShopCatalog.TierGroup.SHEARS, 1), "cannot rebuy shears");
        l.onDeath();
        check(l.swordTier() == 0, "sword resets to wood on death");
        check(l.armorTier() == 2, "permanent armor survives death");
        check(l.pickaxeTier() == 2, "pickaxe degrades -1 on death");
        check(l.hasShears(), "shears survive death");
        l.onDeath();
        check(l.pickaxeTier() == 1, "pickaxe degrades to 1");
        l.onDeath();
        check(l.pickaxeTier() == 1, "pickaxe never drops below 1");
        reg.remove(id);
        check(reg.size() == 0, "anti-cache cleanup removes UUID");

        // 4. Team-size scaling & escalated trap costs
        ShopCatalog.OfferDef tnt = ShopCatalog.byId("tnt");
        check(tnt != null && tnt.cost(false) == 8 && tnt.cost(true) == 4, "TNT scaling 8->4");
        ShopCatalog.OfferDef egg = ShopCatalog.byId("bridge_egg");
        check(egg != null && egg.cost(false) == 2 && egg.cost(true) == 1, "Bridge egg scaling 2->1");
        check(ShopCatalog.trapCost(0) == 1 && ShopCatalog.trapCost(1) == 2 && ShopCatalog.trapCost(2) == 4, "trap queue cost 1->2->4");

        // 5. Explosion matrix
        check(ShopCatalog.explosionBreaks(true, "RED_WOOL"), "fireball breaks wool");
        check(ShopCatalog.explosionBreaks(true, "OAK_PLANKS"), "fireball breaks wood");
        check(!ShopCatalog.explosionBreaks(true, "END_STONE"), "fireball blocked by end stone");
        check(!ShopCatalog.explosionBreaks(true, "GLASS"), "fireball blocked by glass");
        check(!ShopCatalog.explosionBreaks(true, "OBSIDIAN"), "fireball blocked by obsidian");
        check(ShopCatalog.explosionBreaks(false, "END_STONE"), "TNT breaks end stone");
        check(!ShopCatalog.explosionBreaks(false, "GLASS"), "TNT blocked by glass");
        check(!ShopCatalog.explosionBreaks(false, "OBSIDIAN"), "TNT blocked by obsidian");
        check(!ShopCatalog.explosionBreaks(false, "STONE"), "TNT never breaks map stone");

        // 6. Smart Defense 1-click mineral math
        check(ShopCatalog.defenseBlockCost(8, 16, 4) == 2, "8 wool costs 2 iron");
        check(ShopCatalog.defenseBlockCost(8, 4, 12) == 24, "8 glass costs 24 iron");
        check(ShopCatalog.defenseBlockCost(0, 4, 4) == 0, "0 missing costs 0");

        System.out.println("PASS ShopCatalogTest " + assertions + " assertions");
    }
}
