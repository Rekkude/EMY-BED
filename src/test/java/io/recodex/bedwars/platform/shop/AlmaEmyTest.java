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
        // 1. Calmed Forge scaling 0 -> 4 + costs + Diamond/Emerald tiers + caps + NpcTheme
        check(Math.abs(AlmaEmy.forgeIntervalSec(AlmaEmy.BASE_IRON_INTERVAL_SEC, 0, false) - 1.8) < 1e-6, "base iron 1.8s");
        check(Math.abs(AlmaEmy.forgeIntervalSec(AlmaEmy.BASE_GOLD_INTERVAL_SEC, 0, false) - 7.0) < 1e-6, "base gold 7.0s");
        check(AlmaEmy.forgeInterval(9, 1, false) == 6, "forge lv 1 +50%");
        check(AlmaEmy.forgeInterval(10, 2, false) == 5, "forge lv 2 +100%");
        check(AlmaEmy.forgeInterval(12, 4, false) == 4, "forge lv 4 +200%");
        check(AlmaEmy.forgeCostDiamonds(1, false) == 2 && AlmaEmy.forgeCostDiamonds(4, false) == 8, "forge costs solo/duo 2/4/6/8");
        check(AlmaEmy.forgeCostDiamonds(1, true) == 4 && AlmaEmy.forgeCostDiamonds(4, true) == 16, "forge costs 3v3/4v4 4/8/12/16");
        check(AlmaEmy.forgeBaseEmeraldInterval(2, false) == -1, "no base emerald below lv 3");
        check(AlmaEmy.forgeBaseEmeraldInterval(3, false) == 45, "base emerald 45s at lv 3");
        check(AlmaEmy.forgeBaseEmeraldInterval(4, false) == 25, "base emerald 25s at lv 4");
        check(AlmaEmy.diamondIntervalSec(0) == 30 && AlmaEmy.diamondIntervalSec(240) == 20 && AlmaEmy.diamondIntervalSec(720) == 12, "diamond tiers 30/20/12 (4-min)");
        check(AlmaEmy.emeraldIntervalSec(0) == 55 && AlmaEmy.emeraldIntervalSec(480) == 40 && AlmaEmy.emeraldIntervalSec(960) == 25, "emerald tiers 55/40/25 (4-min)");
        check(AlmaEmy.groundCapIron(false) == 32 && AlmaEmy.groundCapIron(true) == 40, "iron caps 32/40");
        check(AlmaEmy.groundCapGold(false) == 12 && AlmaEmy.groundCapGold(true) == 12, "gold cap 12");
        check(AlmaEmy.groundCapDiamond(false) == 4 && AlmaEmy.groundCapDiamond(true) == 4, "diamond cap 4");
        check(AlmaEmy.groundCapEmerald(false) == 4 && AlmaEmy.groundCapEmerald(true) == 4, "emerald cap 4");
        check(AlmaEmy.NpcTheme.parse("golem") == AlmaEmy.NpcTheme.IRON_GOLEM, "golem alias");
        check(AlmaEmy.NpcTheme.parse("blaze") == AlmaEmy.NpcTheme.BLAZE, "blaze theme");
        check(AlmaEmy.NpcTheme.parse("unknown") == AlmaEmy.NpcTheme.VILLAGER, "fallback villager");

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
        check(AlmaEmy.canSpawnForTeam(2, AlmaEmy.MAX_SILVERFISH_PER_TEAM), "silverfish allowed at 2/3");
        check(!AlmaEmy.canSpawnForTeam(3, AlmaEmy.MAX_SILVERFISH_PER_TEAM), "silverfish blocked at 3/3");
        check(AlmaEmy.canSpawnForTeam(2, AlmaEmy.MAX_GOLEM_PER_TEAM), "golem allowed at 2/3");
        check(!AlmaEmy.canSpawnForTeam(3, AlmaEmy.MAX_GOLEM_PER_TEAM), "golem blocked at 3/3");
        check(!AlmaEmy.canSpawnForTeam(2, AlmaEmy.MAX_SLIMEPAD_PER_TEAM), "slimepad blocked at 2/2");
        // Verify Fireball/TNT 0s cooldown, Golem 3s, Silverfish 5s, SlimePad 20s
        AlmaEmy.CooldownTracker fbCd = new AlmaEmy.CooldownTracker(AlmaEmy.FIREBALL_COOLDOWN_MS);
        AlmaEmy.CooldownTracker tntCd = new AlmaEmy.CooldownTracker(AlmaEmy.TNT_COOLDOWN_MS);
        AlmaEmy.CooldownTracker golemCd = new AlmaEmy.CooldownTracker(AlmaEmy.GOLEM_COOLDOWN_MS);
        AlmaEmy.CooldownTracker slimeCd = new AlmaEmy.CooldownTracker(AlmaEmy.SLIMEPAD_COOLDOWN_MS);
        check(fbCd.allow(u1, 100L) && fbCd.allow(u1, 101L), "fireball has 0s cooldown");
        check(tntCd.allow(u1, 100L) && tntCd.allow(u1, 101L), "tnt has 0s cooldown");
        check(golemCd.allow(u1, 1000L) && !golemCd.allow(u1, 3000L) && golemCd.allow(u1, 4000L), "golem cooldown 3s");
        check(slimeCd.allow(u1, 1000L) && !slimeCd.allow(u1, 19_000L) && slimeCd.allow(u1, 21_000L), "slime pad cooldown 20s");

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

        // 7. Confirm Bomba de Humo removed and replaced by Red de Retención
        check(ShopCatalog.byId("smoke_bomb") == null, "smoke_bomb removed from catalog");
        check(ShopCatalog.byId("trap_web") != null, "trap_web present in catalog");
        check(ShopCatalog.byId("slime_pad") != null, "slime_pad in catalog");

        // 8. SpectatorSocial: 20s cheer cooldown, cheersSent/cheersReceived, Team Cam lock, mute toggle, titles <= 30
        AlmaEmy.SpectatorSocial social = new AlmaEmy.SpectatorSocial();
        check(AlmaEmy.SpectatorSocial.mustLockTeamCam(2), "Team Cam locked with 2 alive allies");
        check(AlmaEmy.SpectatorSocial.mustLockTeamCam(1), "Team Cam locked with 1 alive ally");
        check(!AlmaEmy.SpectatorSocial.mustLockTeamCam(0), "Team Cam unlocked when 0 alive allies");
        check(AlmaEmy.SpectatorSocial.CHEER_MESSAGES.length == 3, "3 short cheer messages defined");
        check(social.allowCheer(u1, 1000L), "first cheer allowed");
        check(!social.allowCheer(u1, 15_000L), "cheer blocked inside 20s cooldown");
        check(social.remainingCooldownSec(u1, 15_000L) == 6L, "remaining cooldown sec accurate");
        check(social.allowCheer(u1, 21_000L), "cheer allowed after 20s");
        check(!social.isMuted(u2), "cheers unmuted by default");
        check(social.toggleMute(u2) && social.isMuted(u2), "toggleMute mutes target");
        check(!social.toggleMute(u2) && !social.isMuted(u2), "toggleMute unmutes target");
        awards.recordCheer(u1, u2);
        awards.recordCheer(u1, u2);
        check(awards.cheersSent(u1) == 2 && awards.cheersReceived(u2) == 2, "cheersSent/cheersReceived tracked");
        check(awards.computeAwards(u1).stream().anyMatch(a -> a.title.equals("Compa\u00f1erismo") && a.winner.equals(u2)), "cheer award computed");
        check(AlmaEmy.SpectatorSocial.formatCheerActionBar("ElRecode", "\u00a1Buen clutch!").equals("\u00a7b\u2726 ElRecode: \u00a7f\u00a1Buen clutch!"), "action bar cheer format");
        for (String t : new String[]{
                AlmaEmy.SpectatorSocial.TITLE_ALLIES,
                AlmaEmy.SpectatorSocial.TITLE_CHEERS,
                AlmaEmy.SpectatorSocial.TITLE_STYLE
        }) {
            check(t.length() <= AlmaEmy.SpectatorSocial.MAX_MENU_TITLE_188, "Spectator menu title <= 30 chars (len=" + t.length() + "): " + t);
            check(t.startsWith("\u00a78"), "Spectator menu title uses dark EMY header");
        }

        System.out.println("PASS AlmaEmyTest " + assertions + " assertions");
    }
}
