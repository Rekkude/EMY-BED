package io.recodex.bedwars.platform.shop;

import java.util.*;

/** Unit tests for AlmaEmy (Forge scaling, TeamPing, LootPop, MatchAwardsTracker, GG, entity caps, Tower). */
public final class AlmaEmyTest {
    private static int assertions;

    private static void check(boolean cond, String msg) {
        assertions++;
        if (!cond) throw new AssertionError("FAIL: " + msg);
    }

    public static void main(String[] args) {
        // 1. Forge scaling 0 -> 4 + turbo
        check(AlmaEmy.forgeInterval(8, 0, false) == 8, "forge lv 0 normal");
        check(AlmaEmy.forgeInterval(8, 1, false) == 5, "forge lv 1 +50%");
        check(AlmaEmy.forgeInterval(8, 2, false) == 4, "forge lv 2 +100%");
        check(AlmaEmy.forgeInterval(8, 3, false) == 4, "forge lv 3 +100%");
        check(AlmaEmy.forgeInterval(9, 4, false) == 3, "forge lv 4 +200%");
        check(AlmaEmy.forgeInterval(10, 0, true) == 8, "turbo +25% on lv 0");
        check(AlmaEmy.forgeBaseEmeraldInterval(2, false) == -1, "no base emerald below lv 3");
        check(AlmaEmy.forgeBaseEmeraldInterval(3, false) == 30, "base emerald 30s at lv 3");
        check(AlmaEmy.forgeBaseEmeraldInterval(4, false) == 20, "base emerald 20s at lv 4");

        // 2. TeamPing cooldown 3s
        AlmaEmy.TeamPing ping = new AlmaEmy.TeamPing();
        UUID u1 = UUID.randomUUID();
        UUID u2 = UUID.randomUUID();
        check(ping.allow(u1, 1000L), "first ping allowed");
        check(!ping.allow(u1, 2500L), "ping blocked inside 3s");
        check(ping.allow(u1, 4100L), "ping allowed after 3s");

        // 3. LootPop
        check(AlmaEmy.lootPopText("IRON_INGOT", 4).equals("\u00a7f+4 Hierro"), "loot pop iron");
        check(AlmaEmy.lootPopText("DIAMOND", 1).equals("\u00a7b+1 Diamante"), "loot pop diamond");
        check(AlmaEmy.lootPopText("EMERALD", 2).equals("\u00a7a+2 Esmeralda"), "loot pop emerald");

        // 4. Clutch & entity caps
        check(AlmaEmy.isClutchKill(3.5) && AlmaEmy.isClutchKill(4.0), "clutch <= 4 HP");
        check(!AlmaEmy.isClutchKill(4.1) && !AlmaEmy.isClutchKill(0.0), "not clutch above 4 HP or dead");
        check(AlmaEmy.canSpawnForTeam(3, AlmaEmy.MAX_SILVERFISH_PER_TEAM), "silverfish allowed at 3/4");
        check(!AlmaEmy.canSpawnForTeam(4, AlmaEmy.MAX_SILVERFISH_PER_TEAM), "silverfish blocked at 4/4");
        check(!AlmaEmy.canSpawnForTeam(2, AlmaEmy.MAX_GOLEM_PER_TEAM), "golem blocked at 2/2");
        check(!AlmaEmy.canSpawnForTeam(2, AlmaEmy.MAX_SLIMEPAD_PER_TEAM), "slimepad blocked at 2/2");

        // 5. Compact tower blueprint bounded
        List<int[]> tower = AlmaEmy.compactTowerOffsets();
        check(tower.size() >= 20 && tower.size() <= 40, "compact tower bounded size: " + tower.size());

        // 6. MatchAwardsTracker & 1-per-player GG
        AlmaEmy.MatchAwardsTracker awards = new AlmaEmy.MatchAwardsTracker();
        awards.recordBed(u1); awards.recordBed(u1);
        awards.recordVoidKill(u2);
        awards.recordBlock(u1);
        awards.recordClutch(u2);
        awards.recordShadowKill(u2);
        List<AlmaEmy.MatchAwardsTracker.Award> list = awards.computeAwards(u1);
        check(list.size() == 6, "all 6 awards produced");
        check(list.get(0).title.equals("Demolici\u00f3n") && list.get(0).winner.equals(u1), "Demolicion winner u1");
        check(awards.claimGg(u1) && !awards.claimGg(u1), "GG allowed once per player");

        // 7. Also verify ShopCatalog PLUS utilities exist
        check(ShopCatalog.byId("smoke_bomb") != null, "smoke_bomb in catalog");
        check(ShopCatalog.byId("slime_pad") != null, "slime_pad in catalog");

        System.out.println("PASS AlmaEmyTest " + assertions + " assertions");
    }
}
