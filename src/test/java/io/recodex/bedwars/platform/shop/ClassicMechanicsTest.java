package io.recodex.bedwars.platform.shop;

import java.util.*;

/** Unit tests for ClassicMechanics: adaptive defense + recycling, blast falloff, Bounty, Recall, Siege Pulse, Clutch Pad. */
public final class ClassicMechanicsTest {
    private static int assertions;

    private static void check(boolean cond, String msg) {
        assertions++;
        if (!cond) throw new AssertionError("FAIL: " + msg);
    }

    public static void main(String[] args) {
        // 1. Adaptive Defense evolution 0 -> 1 -> 2 -> 3 -> 4 -> 5 with recycling
        int[] empty = {0, 0, 0, 0, 0, 0, 0, 0};
        boolean[] pp = {false, false, false, false, false, false, false, false};
        boolean[] blocked = new boolean[8];
        ClassicMechanics.AdaptivePlan p0 = ClassicMechanics.planAdaptiveDefense(empty, pp, blocked);
        check(p0.nextLayer == ClassicMechanics.DefenseLayer.WOOL, "empty upgrades to WOOL");
        check(p0.neededBlocks() == 8 && p0.recycledCounts.isEmpty(), "8 empty blocks needed, 0 recycled");

        int[] woolShell = {1, 1, 1, 1, 1, 1, 1, 1};
        boolean[] ppAll = {true, true, true, true, true, true, true, true};
        ClassicMechanics.AdaptivePlan p1 = ClassicMechanics.planAdaptiveDefense(woolShell, ppAll, blocked);
        check(p1.nextLayer == ClassicMechanics.DefenseLayer.WOOD, "wool upgrades to WOOD");
        check(p1.neededBlocks() == 8 && p1.recycledCounts.get(ClassicMechanics.DefenseLayer.WOOL) == 8, "recycles 8 wool");

        int[] mixed = {1, 2, 2, 2, 2, 2, 2, 2};
        ClassicMechanics.AdaptivePlan pm = ClassicMechanics.planAdaptiveDefense(mixed, ppAll, blocked);
        check(pm.nextLayer == ClassicMechanics.DefenseLayer.WOOD, "mixed upgrades lowest to WOOD");
        check(pm.neededBlocks() == 1 && pm.recycledCounts.get(ClassicMechanics.DefenseLayer.WOOL) == 1, "replaces only 1 weak wool");

        int[] withMapBlock = {1, 1, 1, 1, 1, 1, 1, 2};
        boolean[] ppMap = {true, true, true, true, true, true, true, false};
        ClassicMechanics.AdaptivePlan pMap = ClassicMechanics.planAdaptiveDefense(withMapBlock, ppMap, blocked);
        check(pMap.neededBlocks() == 7, "never replaces non-player-placed block");

        int[] maxShell = {5, 5, 5, 5, 5, 5, 5, 5};
        ClassicMechanics.AdaptivePlan pMax = ClassicMechanics.planAdaptiveDefense(maxShell, ppAll, blocked);
        check(pMax.isMaxed() && pMax.coveredCount == 8, "5/5 obsidian maxed");

        // 2. TNT & Fireball tuned jump profiles (soft minFalloff, look priority, airborne +10%, zero NaN, strict caps)
        ClassicMechanics.BlastVelocity tntNear = ClassicMechanics.computeBlastVelocity(ClassicMechanics.TNT_JUMP_DEFAULT, 0.4, 0.1, 0.0, 1.0, 0.0, true, true);
        check(tntNear.hit && Math.hypot(tntNear.vx, tntNear.vz) <= 1.90 + 1e-6, "TNT horiz <= 1.90");
        check(tntNear.vy <= 1.08 + 1e-6, "TNT vert <= 1.08");
        check(tntNear.damage <= 4.0 + 1e-6, "TNT self damage <= 4 HP");
        ClassicMechanics.BlastVelocity tntAir = ClassicMechanics.computeBlastVelocity(ClassicMechanics.TNT_JUMP_DEFAULT, 2.0, 0.1, 0.0, 1.0, 0.0, false, true);
        ClassicMechanics.BlastVelocity tntGnd = ClassicMechanics.computeBlastVelocity(ClassicMechanics.TNT_JUMP_DEFAULT, 2.0, 0.1, 0.0, 1.0, 0.0, true, true);
        check(tntAir.vx > tntGnd.vx, "TNT airborne gives +10% horizontal boost");
        ClassicMechanics.BlastVelocity tntEdge = ClassicMechanics.computeBlastVelocity(ClassicMechanics.TNT_JUMP_DEFAULT, 6.1, 0.0, 0.0, 0.0, 0.0, true, true);
        check(tntEdge.hit && tntEdge.vx >= 1.82 * 0.20 - 1e-6, "TNT soft minFalloff 0.20 near edge");
        ClassicMechanics.BlastVelocity tntOut = ClassicMechanics.computeBlastVelocity(ClassicMechanics.TNT_JUMP_DEFAULT, 6.3, 0.0, 0.0, 0.0, 0.0, true, true);
        check(!tntOut.hit && tntOut.damage == 0, "TNT outside 6.2 radius has 0 effect");
        ClassicMechanics.BlastVelocity tntZero = ClassicMechanics.computeBlastVelocity(ClassicMechanics.TNT_JUMP_DEFAULT, 0.0, 0.0, 0.0, 1.0, 0.0, true, true);
        check(tntZero.hit && !Double.isNaN(tntZero.vx) && !Double.isNaN(tntZero.vy) && !Double.isNaN(tntZero.vz), "TNT dist==0 zero NaN");

        ClassicMechanics.BlastVelocity fbNear = ClassicMechanics.computeBlastVelocity(ClassicMechanics.FIREBALL_JUMP_DEFAULT, 0.5, 0.1, 0.0, 1.0, 0.0, true, true);
        check(fbNear.hit && Math.hypot(fbNear.vx, fbNear.vz) <= ClassicMechanics.FIREBALL_MAX_HORIZ + 1e-6, "FB horiz <= 2.40");
        check(fbNear.vy <= ClassicMechanics.FIREBALL_MAX_VERT + 1e-6, "FB vert <= 1.50");
        check(fbNear.damage <= ClassicMechanics.FIREBALL_SELF_MAX_DMG + 1e-6, "FB self damage <= 2 HP");
        ClassicMechanics.BlastVelocity fbUnder = ClassicMechanics.computeBlastVelocity(ClassicMechanics.FIREBALL_JUMP_DEFAULT, -0.1, 0.1, 0.0, 0.0, 1.0, true, true);
        check(fbUnder.hit && Math.abs(fbUnder.vx) < 1e-6 && Math.abs(fbUnder.vz) < 1e-6 && fbUnder.vy > 0.3, "FB distHoriz < 0.30 gives strictly neutral vertical jump");
        ClassicMechanics.BlastVelocity fbEdge = ClassicMechanics.computeBlastVelocity(ClassicMechanics.FIREBALL_JUMP_DEFAULT, 4.5, 0.0, 0.0, 0.0, 0.0, true, true);
        check(fbEdge.hit && fbEdge.vx >= 2.0 * 0.55 - 1e-6, "FB smooth minFalloff 0.55 near edge");
        ClassicMechanics.BlastVelocity fbOut = ClassicMechanics.computeBlastVelocity(ClassicMechanics.FIREBALL_JUMP_DEFAULT, 5.3, 0.0, 0.0, 0.0, 0.0, true, true);
        check(!fbOut.hit, "FB outside 5.2 radius has 0 effect");
        ClassicMechanics.BlastVelocity fbMid = ClassicMechanics.computeBlastVelocity(ClassicMechanics.FIREBALL_JUMP_DEFAULT, 2.0, 0.0, 0.0, 0.0, 0.0, true, true);
        check(fbMid.vx < fbNear.vx, "FB linear falloff decreases with distance");

        // 3. Minimalist 0.00s TNT countdown (Locale.US, exact 50ms steps, color thresholds, milestones)
        check(ClassicMechanics.tntCountdownLabel(50).equals("\u00a7a2.50s"), "TNT 50 ticks -> green 2.50s");
        check(ClassicMechanics.tntCountdownLabel(49).equals("\u00a7a2.45s"), "TNT 49 ticks -> green 2.45s");
        check(ClassicMechanics.tntCountdownLabel(30).equals("\u00a7e1.50s"), "TNT 30 ticks -> yellow 1.50s");
        check(ClassicMechanics.tntCountdownLabel(15).equals("\u00a7e0.75s"), "TNT 15 ticks -> yellow 0.75s");
        check(ClassicMechanics.tntCountdownLabel(14).equals("\u00a7c\u00a7l0.70s"), "TNT 14 ticks -> bold red 0.70s");
        check(ClassicMechanics.tntCountdownLabel(1).equals("\u00a7c\u00a7l0.05s"), "TNT 1 tick -> bold red 0.05s");
        check(ClassicMechanics.isTntFuseMilestone(40) && ClassicMechanics.isTntFuseMilestone(30) && ClassicMechanics.isTntFuseMilestone(20) && ClassicMechanics.isTntFuseMilestone(10) && ClassicMechanics.isTntFuseMilestone(5), "milestones at 2.0/1.5/1.0/0.5/0.25s");
        check(!ClassicMechanics.isTntFuseMilestone(39) && !ClassicMechanics.isTntFuseMilestone(1), "no sound spam between milestones");

        // 4. Siege Pulse cooldown
        ClassicMechanics.SiegePulseCooldown sp = new ClassicMechanics.SiegePulseCooldown();
        check(sp.allow("a#0", 1000L), "first siege pulse allowed");
        check(!sp.allow("a#0", 2000L), "pulse blocked within 2.5s");
        check(sp.allow("a#0", 3600L), "pulse allowed after 2.5s");

        // 5. Bounty streak
        ClassicMechanics.BountyTracker bt = new ClassicMechanics.BountyTracker();
        UUID u1 = UUID.randomUUID();
        bt.onKill(u1); bt.onKill(u1);
        check(!bt.hasBounty(u1), "no bounty at 2 kills");
        bt.onKill(u1);
        check(bt.hasBounty(u1), "bounty active at 3 kills");
        check(bt.onDeath(u1), "death returns true when bounty active");
        check(!bt.hasBounty(u1) && bt.streak(u1) == 0, "streak resets after death");

        // 6. Clutch Pad geometry
        int[][] pad = ClassicMechanics.clutchPadOffsets();
        check(pad.length >= 3 && pad.length <= 5, "clutch pad 3-5 blocks");

        // 7. Recall channeling cancellation & completion (5.0s, 90s cooldown, 3 Emeralds)
        ClassicMechanics.RecallChannel rc = new ClassicMechanics.RecallChannel(10.0, 64.0, 10.0, 0L);
        check(rc.check(1000L, 10.05, 64.0, 10.0, false) == ClassicMechanics.RecallChannel.Status.CHANNELING, "channels when still");
        check(rc.check(1500L, 10.5, 64.0, 10.0, false) == ClassicMechanics.RecallChannel.Status.CANCELLED_MOVE, "cancels on move");
        check(rc.check(1500L, 10.0, 64.0, 10.0, true) == ClassicMechanics.RecallChannel.Status.CANCELLED_DAMAGE, "cancels on damage");
        check(rc.check(4999L, 10.0, 64.0, 10.0, false) == ClassicMechanics.RecallChannel.Status.CHANNELING, "still channeling at 4.999s");
        check(rc.check(5000L, 10.0, 64.0, 10.0, false) == ClassicMechanics.RecallChannel.Status.COMPLETE, "completes at 5.0s");
        check(ClassicMechanics.RecallChannel.COOLDOWN_MS == 90000L, "recall cooldown 90s");
        check(ShopCatalog.byId("recall").cost(false) == 3, "recall costs 3 emeralds");
        check(ClassicMechanics.BountyTracker.isCleanDefense(100.0) && !ClassicMechanics.BountyTracker.isCleanDefense(101.0), "clean defense <= 10 blocks");
        check(ClassicMechanics.BountyTracker.MAX_BRIDGE_ANCHORS_PER_TEAM == 2, "bridge anchor cap 2");
        check(ClassicMechanics.BountyTracker.DECOY_COOLDOWN_MS == 8000L, "decoy cooldown 8s");
        check(ShopCatalog.byId("smoke_bomb") == null, "smoke_bomb removed from UTILITY");
        ShopCatalog.OfferDef trapWeb = ShopCatalog.byId("trap_web");
        check(trapWeb != null && trapWeb.cost(false) == 16 && trapWeb.category == ShopCatalog.Tab.UTILITY, "trap_web costs 16 iron in UTILITY");
        check(trapWeb.roleTag.contains("telara\u00f1as") && trapWeb.roleTag.contains("No afecta camas ni generadores"), "trap_web lore exact");
        ClassicMechanics.TrapWebTracker tw = new ClassicMechanics.TrapWebTracker();
        UUID w1 = UUID.randomUUID();
        check(tw.recordThrow(w1, 0, 1000L), "trap_web first throw allowed");
        check(!tw.canThrow(w1, 0, 4000L), "trap_web cooldown 4s blocks throw");
        check(tw.remainingCooldownSec(w1, 4000L) == 1L, "trap_web cooldown remaining sec");
        check(tw.canThrow(w1, 3, 5000L), "trap_web allows 4th active per team (3/4)");
        check(!tw.canThrow(w1, 4, 10000L), "trap_web blocks 5th active per team (4/4)");
        check(tw.recordThrow(w1, 3, 5000L), "trap_web allowed after 4s with < 4 active");
        check(ClassicMechanics.TrapWebTracker.MAX_ACTIVE_PER_TEAM == 4 && ClassicMechanics.TrapWebTracker.COOLDOWN_MS == 4000L, "trap_web 4/4 cap & 4s cooldown");
        tw.clearAll();
        check(tw.canThrow(w1, 0, 5001L), "trap_web cleared on abort/reset");

        // ClassicChat (! / /shout) routing
        check(ClassicMechanics.ClassicChat.shouldRouteToTeam(2, false), "team chat routes to team in 2s+");
        check(!ClassicMechanics.ClassicChat.shouldRouteToTeam(1, false), "solo match chat is global");
        check(!ClassicMechanics.ClassicChat.shouldRouteToTeam(2, true), "shout bypasses team chat");
        check(ClassicMechanics.ClassicChat.isBangShout("!hola"), "detects !shout");
        check(!ClassicMechanics.ClassicChat.isBangShout("!"), "ignores lone !");
        check(ClassicMechanics.ClassicChat.stripBangShout("!hola equipo").equals("hola equipo"), "strips ! prefix");

        // Rejoin 60s policy
        check(ClassicMechanics.ClassicEndgame.REJOIN_SECONDS == 60, "rejoin window is 60s");
        check(!ClassicMechanics.ClassicEndgame.rejoinAsSpectator(true), "bed alive -> rejoin team");
        check(ClassicMechanics.ClassicEndgame.rejoinAsSpectator(false), "bed broken -> rejoin as spectator social");

        // Dragon-free CLASSIC Endgame ladder (20:00 beds / 25:00 draw) + Radar UAV pulse (25s interval / 4s duration)
        check(!ClassicMechanics.ClassicEndgame.DRAGONS_ENABLED, "dragons disabled in CLASSIC endgame");
        check(ClassicMechanics.ClassicEndgame.stageAt(100, 4) == ClassicMechanics.ClassicEndgame.Stage.NORMAL, "normal before min 20");
        check(ClassicMechanics.ClassicEndgame.stageAt(1200, 4) == ClassicMechanics.ClassicEndgame.Stage.BED_DESTRUCTION, "bed destruction at min 20");
        check(ClassicMechanics.ClassicEndgame.stageAt(1200, 2) == ClassicMechanics.ClassicEndgame.Stage.FINAL_DUEL, "final duel 1v1 at min 20+");
        check(ClassicMechanics.ClassicEndgame.stageAt(1500, 2) == ClassicMechanics.ClassicEndgame.Stage.DRAW, "draw at min 25 if > 1 team");
        check(ClassicMechanics.ClassicEndgame.isUavActive(1200), "UAV active at t=1200");
        check(ClassicMechanics.ClassicEndgame.isUavActive(1203), "UAV active at t=1203 (4s pulse)");
        check(!ClassicMechanics.ClassicEndgame.isUavActive(1204), "UAV off at t=1204");
        check(ClassicMechanics.ClassicEndgame.isUavActive(1225), "UAV repeats every 25s");

        // Smart bed Action Bar reminder (ONLY first 10s of match)
        check(ClassicMechanics.ClassicBedGuard.isExposed(true, 0, 0), "exposed bed shows Action Bar at t=0");
        check(ClassicMechanics.ClassicBedGuard.isExposed(true, 0, 9), "exposed bed shows Action Bar at t=9");
        check(!ClassicMechanics.ClassicBedGuard.isExposed(true, 0, 10), "Action Bar expires at t=10s");
        check(!ClassicMechanics.ClassicBedGuard.isExposed(true, 1, 2), "protected bed hides Action Bar early");
        check(!ClassicMechanics.ClassicBedGuard.isExposed(false, 0, 2), "broken bed hides Action Bar");
        check(ClassicMechanics.ClassicBedGuard.EXPOSED_ACTION_BAR.contains("Protege tu cama"), "clear bed reminder text");

        // Mandatory Bed Destruction (20:00) synchronization & post-expiration final elimination
        io.recodex.bedwars.core.Match bd = new io.recodex.bedwars.core.Match(2, 1, io.recodex.bedwars.core.Match.Mode.CLASSIC, 99L);
        UUID bd1 = UUID.randomUUID(), bd2 = UUID.randomUUID();
        bd.join(bd1); bd.join(bd2); bd.start();
        for (int s = 0; s < 1199; s++) bd.tick(java.util.Collections.<UUID>emptySet(), -1);
        check(!bd.anchorsExpired() && bd.team(0).anchor() && bd.team(1).anchor(), "beds alive at 1199s");
        java.util.List<String> preExpireBoard = io.recodex.bedwars.platform.ExperienceService.sidebar(bd, bd.member(bd1), 2, "demo_classic");
        check(preExpireBoard.get(2).contains("00:01"), "scoreboard timer synced to 00:01 at t=1199s (20:00)");
        bd.tick(java.util.Collections.<UUID>emptySet(), -1);
        check(bd.anchorsExpired() && !bd.team(0).anchor() && !bd.team(1).anchor(), "all beds destroyed at 1200s (20:00)");
        check(!ClassicMechanics.ClassicBedGuard.isExposed(bd.team(0).anchor(), 0, 1200), "exposed Action Bar turns off after Bed Destruction");
        bd.defeat(bd2, bd1);
        check(!bd.member(bd2).alive(), "death after Bed Destruction is final elimination");

        // Boosted Hypixel-style Fireball knockback (radius 5.0, horiz ~2.0, vert ~1.2, 0s cd, inertia)
        check(ClassicMechanics.FIREBALL_RADIUS == 5.0, "fireball radius 5.0");
        ClassicMechanics.BlastVelocity fbRadial = ClassicMechanics.computeBlastVelocity(true, 1.0, 0.0, 0.0, true);
        check(fbRadial.hit && fbRadial.vx >= 1.4 && fbRadial.vy >= 0.95, "fireball strong radial push");
        ClassicMechanics.BlastVelocity fbFwd = ClassicMechanics.computeBlastVelocityWithInertia(
                ClassicMechanics.FIREBALL_JUMP_DEFAULT, 0.0, 0.5, 0.0, 0.4, 0.0, false, true);
        check(fbFwd.vx > 0.1 && fbFwd.vy >= 1.0, "fireball jump preserves forward inertia");
        ClassicMechanics.BlastVelocity fbBack = ClassicMechanics.computeBlastVelocityWithInertia(
                ClassicMechanics.FIREBALL_JUMP_DEFAULT, 0.0, 0.5, 0.0, -0.4, 0.0, false, true);
        check(fbBack.vx < -0.1 && fbBack.vy >= 1.0, "fireball jump preserves backward inertia");
        check(AlmaEmy.FIREBALL_COOLDOWN_MS == 0L, "fireball 0s cooldown");

        // Q-drop policy: allowed in PLAYING for resources/blocks/tools, blocked in prelobby/spectator/studio/base wood sword
        check(ClassicMechanics.ClassicDropPolicy.canDrop(true, false, false, false, false), "Q-drop allowed in PLAYING for resources/blocks");
        check(!ClassicMechanics.ClassicDropPolicy.canDrop(false, false, false, false, false), "Q-drop blocked in prelobby/waiting");
        check(!ClassicMechanics.ClassicDropPolicy.canDrop(true, true, false, false, false), "Q-drop blocked for spectator");
        check(!ClassicMechanics.ClassicDropPolicy.canDrop(true, false, true, false, false), "Q-drop blocked in Studio");
        check(!ClassicMechanics.ClassicDropPolicy.canDrop(true, false, false, true, false), "Q-drop blocked for lobby item");
        check(!ClassicMechanics.ClassicDropPolicy.canDrop(true, false, false, false, true), "Q-drop blocked for base wood sword");

        // DeathDropGuard anti-abuse (<= 5s before death invalidates resource drops for everyone)
        ClassicMechanics.DeathDropGuard ddg = new ClassicMechanics.DeathDropGuard();
        UUID drop1 = UUID.randomUUID(), drop2 = UUID.randomUUID(), victim = UUID.randomUUID();
        check(ClassicMechanics.DeathDropGuard.isResourceMaterial("IRON_INGOT") && ClassicMechanics.DeathDropGuard.isResourceMaterial("EMERALD"), "resource materials recognized");
        check(!ClassicMechanics.DeathDropGuard.isResourceMaterial("WOOL"), "non-resource not locked");
        ddg.recordDrop(drop1, victim, 10_000L, 5000L);
        List<UUID> inv = ddg.onOwnerDeath(victim, 13_000L, 5000L);
        check(inv.size() == 1 && inv.get(0).equals(drop1) && ddg.isBlocked(drop1), "drop <= 5s before death invalidated for everyone");
        ddg.recordDrop(drop2, victim, 20_000L, 5000L);
        List<UUID> invExpired = ddg.onOwnerDeath(victim, 26_000L, 5000L);
        check(invExpired.isEmpty() && !ddg.isBlocked(drop2), "drop > 5s (alive) allowed normally");
        ddg.clearAll();
        check(!ddg.isBlocked(drop1), "DeathDropGuard cleared on abort/onDisable");

        // ClassicPickupPolicy: free pickup in PLAYING (LIVE), blocked for spectators/respawning/prelobby
        check(ClassicMechanics.ClassicPickupPolicy.canPickup(true, true, true), "PLAYING living player can pick up any item");
        check(!ClassicMechanics.ClassicPickupPolicy.canPickup(true, false, true), "spectator or respawning blocked from pickup");
        check(!ClassicMechanics.ClassicPickupPolicy.canPickup(false, true, true), "other arena / prelobby blocked from pickup");

        // AutoLootTransfer: resource filter & formatting
        check(ClassicMechanics.AutoLootTransfer.isLootMaterial("IRON_INGOT")
                && ClassicMechanics.AutoLootTransfer.isLootMaterial("GOLD_INGOT")
                && ClassicMechanics.AutoLootTransfer.isLootMaterial("DIAMOND")
                && ClassicMechanics.AutoLootTransfer.isLootMaterial("EMERALD"), "auto-loot recognizes all 4 resources");
        check(!ClassicMechanics.AutoLootTransfer.isLootMaterial("STONE_SWORD"), "auto-loot ignores non-resources");
        ClassicMechanics.AutoLootTransfer emptyLoot = new ClassicMechanics.AutoLootTransfer(0, 0, 0, 0);
        check(emptyLoot.isEmpty() && emptyLoot.formatActionBar().isEmpty(), "empty loot produces no message");
        ClassicMechanics.AutoLootTransfer fullLoot = new ClassicMechanics.AutoLootTransfer(8, 3, 2, 1, 16, 2);
        String msg = fullLoot.formatActionBar();
        check(msg.contains("+8 Hierro") && msg.contains("+3 Oro") && msg.contains("+2 Diam.") && msg.contains("+1 Esm.")
                && msg.contains("+16 Bloq.") && msg.contains("+2 Util."),
                "auto-loot formats non-zero resources, blocks, and utilities");
        check(ClassicMechanics.AutoLootTransfer.isLootMaterial("WHITE_WOOL")
                && ClassicMechanics.AutoLootTransfer.isLootMaterial("FIRE_CHARGE")
                && ClassicMechanics.AutoLootTransfer.isLootMaterial("ENDER_PEARL")
                && !ClassicMechanics.AutoLootTransfer.isLootMaterial("WOODEN_SWORD")
                && !ClassicMechanics.AutoLootTransfer.isLootMaterial("WOODEN_PICKAXE"),
                "auto-loot includes blocks & utilities and excludes base sword/tools");

        ClassicMechanics.EpicMessages epic = new ClassicMechanics.EpicMessages();
        check(ClassicMechanics.EpicMessages.PREFIX_COMBAT.isEmpty(), "combat prefix is empty (no [EMY-BED])");
        check(ClassicMechanics.EpicMessages.PREFIX_SYSTEM.contains("EMY"), "system prefix uses EMY");
        String b1 = epic.bedDestroyed("\u00a7cRojo", "PlayerA");
        String b2 = epic.bedDestroyed("\u00a7cRojo", "PlayerA");
        check(!b1.equals(b2) && !b1.contains("[EMY-BED]") && b1.contains("\u2716"), "bed destroyed rotates without consecutive duplicates or [EMY-BED]");
        String bo1 = epic.bedDestroyedOwn();
        String bo2 = epic.bedDestroyedOwn();
        check(!bo1.equals(bo2) && bo1.contains("\u2716"), "bedDestroyedOwn rotates cleanly");
        String v1 = epic.voidSolo("\u00a79Azul", false);
        String v2 = epic.voidSolo("\u00a79Azul", true);
        check(!v1.equals(v2) && v2.contains("\u00a1FINAL!") && !v2.contains("[EMY-BED]"), "void solo rotates and highlights FINAL!");
        String vp1 = epic.voidPush("\u00a79Azul", "\u00a7cRojo", true);
        check(vp1.contains("\u00a1FINAL!") && !vp1.contains("[EMY-BED]"), "void push final highlights FINAL!");
        String pvp1 = epic.pvpKill("\u00a79Azul", "\u00a7cRojo", true);
        check(pvp1.contains("\u00a1FINAL!") && !pvp1.contains("[EMY-BED]"), "pvp final kill highlights FINAL!");
        check(fullLoot.formatChat().startsWith("\u00a78\u25b8 \u00a7eBot\u00edn:"), "auto-loot chat format uses clean discrete prefix");

        // NpcAccessPolicy: Red (0) clicking Blue (1) TIENDA / MEJORAS applies to Red (0) regardless of rival bed
        check(ClassicMechanics.NpcAccessPolicy.canInteract(true, true), "PLAYING living player can open any island NPC");
        check(!ClassicMechanics.NpcAccessPolicy.canInteract(true, false), "spectator/respawning cannot open island NPC");
        check(!ClassicMechanics.NpcAccessPolicy.canInteract(false, true), "prelobby cannot open island NPC");
        check(ClassicMechanics.NpcAccessPolicy.resolveTargetTeam(0, 1) == 0, "Red clicking Blue NPC applies to Red (0)");

        // TeamPingService: 4s manual cd, max 2/team, self-replacement, AutoPing ignores 4/4 invis, /bed pings mute
        ClassicMechanics.TeamPingService pings = new ClassicMechanics.TeamPingService();
        UUID tp1 = UUID.randomUUID(), tp2 = UUID.randomUUID(), tp3 = UUID.randomUUID();
        check(pings.triggerManual(tp1, 0, ClassicMechanics.TeamPingService.PingType.INCOMING, 10, 64, 10, 1000L) != null, "first manual ping allowed");
        check(pings.triggerManual(tp1, 0, ClassicMechanics.TeamPingService.PingType.DEFEND, 12, 64, 12, 2000L) == null, "4s cooldown blocks rapid manual ping");
        check(pings.triggerManual(tp1, 0, ClassicMechanics.TeamPingService.PingType.DEFEND, 12, 64, 12, 5500L) != null, "manual ping after 4s replaces own ping");
        check(pings.triggerManual(tp2, 0, ClassicMechanics.TeamPingService.PingType.ATTACK, 20, 64, 20, 5600L) != null, "teammate ping allowed");
        check(pings.triggerManual(tp3, 0, ClassicMechanics.TeamPingService.PingType.HELP, 30, 64, 30, 5700L) != null, "third ping caps team active at 2");
        check(pings.activeForTeam(0, 5800L).size() == 2 && pings.activeForTeam(1, 5800L).isEmpty(), "max 2 active pings for team 0, rival team 1 sees none");
        check(pings.triggerAuto("demo", 0, ClassicMechanics.TeamPingService.AutoPingType.INTRUDER, true, 5, 64, 5, 6000L) == null, "AutoPing ignores 4/4 invisible rival");
        check(pings.triggerAuto("demo", 0, ClassicMechanics.TeamPingService.AutoPingType.INTRUDER, false, 5, 64, 5, 6000L) != null, "AutoPing fires for visible rival");
        check(pings.toggleMute(tp1) && pings.isMuted(tp1) && !pings.toggleMute(tp1) && !pings.isMuted(tp1), "/bed pings toggles mute cleanly");
        pings.clearAll();
        check(pings.activeForTeam(0, 6100L).isEmpty(), "TeamPingService cleared on abort/onDisable");

        // FairSplitPolicy & RestockKitPolicy & ClutchPulseTracker
        check(ClassicMechanics.FairSplitPolicy.shouldSplit(true, 2) && !ClassicMechanics.FairSplitPolicy.shouldSplit(true, 1), "FairSplit requires >= 2 living teammates");
        check(ClassicMechanics.FairSplitPolicy.nextRecipientIndex(0, 2) == 1 && ClassicMechanics.FairSplitPolicy.nextRecipientIndex(1, 2) == 0, "FairSplit alternates atomically");
        check(ClassicMechanics.RestockKitPolicy.canRestock(16, 4, true) && !ClassicMechanics.RestockKitPolicy.canRestock(16, 4, false) && !ClassicMechanics.RestockKitPolicy.canRestock(2, 4, true), "RestockKitPolicy is atomic (balance + space)");
        ClassicMechanics.ClutchPulseTracker clutch = new ClassicMechanics.ClutchPulseTracker();
        check(clutch.checkTrigger(tp1, 4.0, 25.0, 10_000L) && !clutch.checkTrigger(tp1, 4.0, 25.0, 12_000L), "Clutch pulse triggers <= 4.0 HP near bed with 8s cd");
        check(clutch.consumeSuccessfulClutch(tp1, 14_000L), "Clutch survival within 5s recorded");

        // UnderdogBalancePolicy: anti-abuse safeguards
        ClassicMechanics.UnderdogBalancePolicy bal = new ClassicMechanics.UnderdogBalancePolicy();
        check(bal.evaluateTeamBoost("demo", 0, 1, 2, false, false, true, 20) == 0, "No boost while Rejoin 60s window is pending");
        check(bal.evaluateTeamBoost("demo", 0, 1, 2, true, false, false, 20) == 0, "No boost in Solo/1v1");
        check(bal.evaluateTeamBoost("demo", 0, 1, 2, false, true, false, 20) == 0, "No boost in Endgame");
        check(bal.evaluateTeamBoost("demo", 0, 1, 2, false, false, false, 35) == 25, "Boost capped at 25% max and non-stackable");
        check(bal.evaluateTeamBoost("demo", 0, 2, 2, false, false, false, 20) == 0 && !bal.isTeamBoosted("demo", 0), "Boost revoked immediately when teams equalize");
        bal.recordLeaveRejoinCycle(tp1);
        bal.recordLeaveRejoinCycle(tp1);
        check(bal.isAbuseBlocked(tp1), "Leave/rejoin loop >= 2 blocked");
        bal.clearAll();
        check(!bal.isAbuseBlocked(tp1), "UnderdogBalancePolicy cleared on abort/onDisable");

        // ArenaVisibilityService: Lobby <-> Arena A <-> Arena B + 4/4 invis + spectator
        check(ClassicMechanics.ArenaVisibilityService.canSee("LOBBY", "LOBBY", false, false, false), "Lobby sees Lobby");
        check(!ClassicMechanics.ArenaVisibilityService.canSee("LOBBY", "demo_classic", false, false, false), "Lobby does not see Arena A");
        check(!ClassicMechanics.ArenaVisibilityService.canSee("demo_classic", "demo_blitz", false, false, false), "Arena A does not see Arena B");
        check(!ClassicMechanics.ArenaVisibilityService.canSee("demo_classic", "demo_classic", true, false, false), "Living player does not see 4/4 invisible");
        check(ClassicMechanics.ArenaVisibilityService.canSee("demo_classic", "demo_classic", true, false, true), "Spectator sees 4/4 invisible");
        check(ClassicMechanics.ArenaVisibilityService.canReceiveChat("demo_classic", "demo_classic")
                && !ClassicMechanics.ArenaVisibilityService.canReceiveChat("LOBBY", "demo_classic")
                && !ClassicMechanics.ArenaVisibilityService.canReceiveChat("demo_classic", "demo_blitz"), "Chat strictly isolated per scope");

        // Motivational generator upgrade messages (no [EMY-BED])
        String d2 = epic.generatorUpgrade("diamond_2");
        String e2 = epic.generatorUpgrade("emerald_2");
        String d3 = epic.generatorUpgrade("diamond_3");
        String e3 = epic.generatorUpgrade("emerald_3");
        check(d2.contains("Diamante") && d2.contains("Nivel II") && !d2.contains("[EMY-BED]"), "Diamante II clean motivational message");
        check(e2.contains("Esmeralda") && e2.contains("Nivel II") && !e2.contains("[EMY-BED]"), "Esmeralda II clean motivational message");
        check(d3.contains("Diamante Nivel III") && e3.contains("Esmeralda Nivel III"), "Nivel III motivational messages");

        // ArenaCameraService MVP: geometry, obstruction adjustment, cycling, anti-ghosting, cleanup
        ClassicMechanics.ArenaCameraService cam = new ClassicMechanics.ArenaCameraService();
        double[][] cSpawns = { {0, 64, 40}, {0, 64, -40} };
        String[] cLabels = { "Rojo", "Azul" };
        List<ClassicMechanics.ArenaCameraService.CameraPoint> wps = cam.registerAutoWaystones("demo", 0, 64, 0, cSpawns, cLabels);
        check(wps.size() == 3 && "mid_overview".equals(wps.get(0).id) && wps.get(0).y == 75.5, "auto waystones compute diagonal Mid + islands");
        check(wps.get(0).pitch >= 20f && wps.get(0).pitch <= 48f, "mid_overview uses diagonal cinematic pitch (20-48 deg)");
        check("Demo Classic".equals(ClassicMechanics.ArenaCameraService.formatDisplayName("demo_classic", null)), "formatDisplayName cleans demo_classic -> Demo Classic");
        check("Mapa Custom".equals(ClassicMechanics.ArenaCameraService.formatDisplayName("demo_classic", "Mapa Custom")), "formatDisplayName prefers explicit displayName");
        double[] adj = ClassicMechanics.ArenaCameraService.adjustForObstruction(0, 64, 40, 0, 0, coords -> coords[1] < 67.0);
        check(adj[1] >= 68.0, "obstruction adjustment lifts camera out of solid block");
        check(cam.cycleWaystone(tp1, "demo").id.equals("mid_overview") && cam.cycleWaystone(tp1, "demo").id.equals("team_island_0"), "waystone cycling works");
        check(ClassicMechanics.ArenaCameraService.canSpectateTarget(0, 0, false, false), "ally visible in team cam");
        check(!ClassicMechanics.ArenaCameraService.canSpectateTarget(0, 1, false, false), "rival blocked in anti-ghosting team cam");
        check(!ClassicMechanics.ArenaCameraService.canSpectateTarget(0, 0, true, false), "4/4 invisible respected in camera");
        List<UUID> mates = Arrays.asList(tp2, tp3);
        check(tp2.equals(cam.cycleTeamCam(tp1, mates)) && tp3.equals(cam.cycleTeamCam(tp1, mates)), "team cam cycles alive teammates");
        cam.clearArena("demo");
        check(cam.waystones("demo").isEmpty(), "ArenaCameraService cleared on abort/onDisable");

        // 10s Intro Timeline: MID_PAN (0-4s) -> ISLAND_DESCENT (4-10s) -> COMPLETE (10s)
        check(ClassicMechanics.ArenaCameraService.introPhaseAt(0.0, 10.0) == ClassicMechanics.ArenaCameraService.IntroPhase.MID_PAN, "T-10s is MID_PAN");
        check(ClassicMechanics.ArenaCameraService.introPhaseAt(3.9, 10.0) == ClassicMechanics.ArenaCameraService.IntroPhase.MID_PAN, "T-6.1s is MID_PAN");
        check(ClassicMechanics.ArenaCameraService.introPhaseAt(4.0, 10.0) == ClassicMechanics.ArenaCameraService.IntroPhase.ISLAND_DESCENT, "T-6s is ISLAND_DESCENT");
        check(ClassicMechanics.ArenaCameraService.introPhaseAt(10.0, 10.0) == ClassicMechanics.ArenaCameraService.IntroPhase.COMPLETE, "T-0s is COMPLETE");
        double[] midPose = wps.get(0) != null ? ClassicMechanics.ArenaCameraService.sampleIntroPose(2.0, 10.0, wps.get(0), wps.get(1), 0, 64, 40) : null;
        double[] desc1 = ClassicMechanics.ArenaCameraService.sampleIntroPose(5.0, 10.0, wps.get(0), wps.get(1), 0, 64, 40);
        double[] desc2 = ClassicMechanics.ArenaCameraService.sampleIntroPose(9.0, 10.0, wps.get(0), wps.get(1), 0, 64, 40);
        double[] end = ClassicMechanics.ArenaCameraService.sampleIntroPose(10.0, 10.0, wps.get(0), wps.get(1), 0, 64, 40);
        check(midPose != null && midPose[1] == 75.5 && midPose[4] >= 20.0 && midPose[4] <= 48.0, "MID_PAN orbits diagonally at Mid height");
        check(desc1[1] > desc2[1] && desc2[1] > end[1] && end[0] == 0.0 && end[1] == 64.0 && end[2] == 40.0, "ISLAND_DESCENT descends monotonically to exact spawn");

        // shortestAngleDelta, IntroCueTracker (each cue fires exactly once), action bar text, and disabled sounds
        check(Math.abs(ClassicMechanics.ArenaCameraService.shortestAngleDelta(170f, -170f) - 20f) < 0.001f, "shortestAngleDelta wraps cleanly across +-180");
        check(ClassicMechanics.ArenaCameraService.introActionBar(ClassicMechanics.ArenaCameraService.IntroPhase.MID_PAN).contains("Mid"), "MID_PAN action bar mentions Mid");
        check(ClassicMechanics.ArenaCameraService.introActionBar(ClassicMechanics.ArenaCameraService.IntroPhase.ISLAND_DESCENT).contains("cama"), "ISLAND_DESCENT action bar mentions bed");
        ClassicMechanics.ArenaCameraService.IntroCueTracker ct = new ClassicMechanics.ArenaCameraService.IntroCueTracker();
        check(ct.pollDue(0.0, 10.0, false).isEmpty(), "no cues emitted when sounds disabled");
        check(ct.pollDue(0.0, 10.0, true).contains(ClassicMechanics.ArenaCameraService.IntroCue.START), "START fires at T-10s");
        check(ct.pollDue(0.05, 10.0, true).isEmpty(), "START does not fire twice at step-ticks 1");
        check(ct.pollDue(4.0, 10.0, true).contains(ClassicMechanics.ArenaCameraService.IntroCue.DESCENT), "DESCENT fires at T-6s");
        check(ct.pollDue(7.5, 10.0, true).contains(ClassicMechanics.ArenaCameraService.IntroCue.T3), "T3 fires once");
        check(ct.pollDue(8.5, 10.0, true).contains(ClassicMechanics.ArenaCameraService.IntroCue.T2), "T2 fires once");
        check(ct.pollDue(9.5, 10.0, true).contains(ClassicMechanics.ArenaCameraService.IntroCue.T1), "T1 fires once");
        check(ct.pollDue(10.0, 10.0, true).contains(ClassicMechanics.ArenaCameraService.IntroCue.SPAWN), "SPAWN fires once");
        check(ct.pollDue(10.0, 10.0, true).isEmpty(), "SPAWN does not repeat");

        // ArenaResetPolicy + 3 consecutive match cycles with zero residual state
        check(ClassicMechanics.ArenaResetPolicy.shouldSweepEntity("DROPPED_ITEM", false), "sweep removes dropped items");
        check(ClassicMechanics.ArenaResetPolicy.shouldSweepEntity("IRON_GOLEM", false), "sweep removes spawned golems");
        check(ClassicMechanics.ArenaResetPolicy.shouldSweepEntity("PRIMED_TNT", false), "sweep removes primed tnt");
        check(!ClassicMechanics.ArenaResetPolicy.shouldSweepEntity("VILLAGER", true), "sweep preserves shop/upgrades NPCs");
        check(!ClassicMechanics.ArenaResetPolicy.shouldSweepEntity("ARMOR_STAND", true), "sweep preserves NPC holograms");
        check(ClassicMechanics.ArenaResetPolicy.formatResetLog("demo_classic", 12, 45, 7)
                .equals("[EMY-BED] Arena demo_classic reseteada en 12 ms (bloques=45, entidades=7)"), "reset log format matches spec");
        for (int cycle = 0; cycle < 3; cycle++) {
            pings.triggerManual(tp1, 0, ClassicMechanics.TeamPingService.PingType.ATTACK, 1, 64, 1, 1000L + cycle * 10_000L);
            bal.evaluateTeamBoost("demo_classic", 0, 1, 2, false, false, false, 20);
            clutch.checkTrigger(tp1, 3.0, 16.0, 1000L + cycle * 10_000L);
            pings.clearAll();
            bal.clearArena("demo_classic");
            clutch.clearAll();
            check(pings.activeForTeam(0, 2000L + cycle * 10_000L).isEmpty() && !bal.isTeamBoosted("demo_classic", 0),
                    "cycle " + cycle + " leaves zero residual state");
        }

        // ArenaChecklistPolicy: rejects any missing element, passes when all 8 present
        check(ClassicMechanics.ArenaChecklistPolicy.validate(true, true, true, true, true, true, true, true).isEmpty(), "checklist PASS when all elements present");
        check(ClassicMechanics.ArenaChecklistPolicy.validate(false, true, true, true, true, true, true, true).contains("bed"), "checklist catches missing bed");
        check(ClassicMechanics.ArenaChecklistPolicy.validate(true, false, true, true, true, true, true, true).contains("npc_tienda"), "checklist catches missing shop NPC");
        check(ClassicMechanics.ArenaChecklistPolicy.validate(true, true, false, true, true, true, true, true).contains("npc_mejoras"), "checklist catches missing upgrades NPC");
        check(ClassicMechanics.ArenaChecklistPolicy.validate(true, true, true, false, true, true, true, true).contains("ender_chest"), "checklist catches missing ender chest");
        check(ClassicMechanics.ArenaChecklistPolicy.validate(true, true, true, true, false, true, true, true).contains("team_chest"), "checklist catches missing team chest");
        check(ClassicMechanics.ArenaChecklistPolicy.validate(true, true, true, true, true, false, false, false).size() == 3, "checklist catches missing generators");

        // DynamicTeamActivationPolicy: 6-team arena with only Red (0) active
        Set<Integer> active6 = ClassicMechanics.DynamicTeamActivationPolicy.computeActiveTeams(Collections.singletonList(0));
        check(ClassicMechanics.DynamicTeamActivationPolicy.shouldKeepBed(0, active6), "active team 0 keeps bed");
        check(!ClassicMechanics.DynamicTeamActivationPolicy.shouldKeepBed(1, active6) && !ClassicMechanics.DynamicTeamActivationPolicy.shouldKeepBed(5, active6), "empty teams 1..5 omit physical bed");
        check(ClassicMechanics.DynamicTeamActivationPolicy.bedStatusGlyph(0, active6, true).contains("\u2713"), "active living bed shows check");
        check(ClassicMechanics.DynamicTeamActivationPolicy.bedStatusGlyph(2, active6, true).contains("\u2717"), "empty team shows muted X");

        // PrelobbyBounds containment (no escape / fall from PRELOBBY)
        check(!ClassicMechanics.PrelobbyBounds.isOutOfBounds(0, 140, 0, 0, 140, 0, 18.0, 3.0, 10.0), "center of prelobby is in bounds");
        check(ClassicMechanics.PrelobbyBounds.isOutOfBounds(0, 136, 0, 0, 140, 0, 18.0, 3.0, 10.0), "dropping below y-3 triggers pullback");
        check(ClassicMechanics.PrelobbyBounds.isOutOfBounds(20, 140, 0, 0, 140, 0, 18.0, 3.0, 10.0), "leaving prelobby radius triggers pullback");
        check(ClassicMechanics.PrelobbyBounds.isOutOfBounds(0, 152, 0, 0, 140, 0, 18.0, 3.0, 10.0), "climbing above prelobby ceiling triggers pullback");

        // GeneratorNoBuild: blocks above (+0..+3) and 8 adjacent (3x3) rejected; distance >= 2 allowed
        int[][] gens = { {10, 64, 10}, {40, 65, 40}, {0, 64, 0} }; // island, diamond, emerald
        for (int[] g : gens) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    for (int dy = 0; dy <= 3; dy++) {
                        check(ClassicMechanics.GeneratorNoBuild.isInsideAny(g[0] + dx, g[1] + dy, g[2] + dz, gens, 1, 3),
                                "generator no-build blocks (" + dx + "," + dy + "," + dz + ")");
                    }
                }
            }
            check(!ClassicMechanics.GeneratorNoBuild.isInsideAny(g[0] + 2, g[1], g[2], gens, 1, 3), "distance +2 X allowed");
            check(!ClassicMechanics.GeneratorNoBuild.isInsideAny(g[0], g[1], g[2] - 2, gens, 1, 3), "distance -2 Z allowed");
            check(!ClassicMechanics.GeneratorNoBuild.isInsideAny(g[0], g[1] + 4, g[2], gens, 1, 3), "height +4 above generator allowed");
            check(!ClassicMechanics.GeneratorNoBuild.isInsideAny(g[0], g[1] - 1, g[2], gens, 1, 3), "below generator floor allowed");
        }
        check(ClassicMechanics.GeneratorNoBuild.WARNING_TEXT.contains("generador"), "generator no-build warning mentions generador");

        // Container interaction allowed in LIVE
        check(ClassicMechanics.isContainerMaterial("CHEST")
                && ClassicMechanics.isContainerMaterial("TRAPPED_CHEST")
                && ClassicMechanics.isContainerMaterial("ENDER_CHEST")
                && !ClassicMechanics.isContainerMaterial("TNT"), "container check allows CHEST/TRAPPED_CHEST/ENDER_CHEST only");

        // GeneratorAnim: bounded yaw [0,360) and smooth finite bob offset
        float yaw = 355.0f;
        yaw = ClassicMechanics.GeneratorAnim.nextYaw(yaw, ClassicMechanics.GeneratorAnim.DEFAULT_YAW_STEP);
        check(Float.isFinite(yaw) && yaw >= 0.0f && yaw < 360.0f && Math.abs(yaw - 2.0f) < 0.01f, "generator yaw wraps cleanly in [0,360)");
        check(Float.isFinite(ClassicMechanics.GeneratorAnim.nextYaw(Float.NaN, 7.0f)), "generator yaw sanitizes NaN");
        double bobMin = 10.0, bobMax = -10.0;
        for (long t = 0; t < 100; t += 2) {
            double b = ClassicMechanics.GeneratorAnim.bobOffsetY(t);
            check(Double.isFinite(b) && Math.abs(b) <= ClassicMechanics.GeneratorAnim.BOB_AMPLITUDE + 1e-6, "bob offset finite and bounded");
            if (b < bobMin) bobMin = b;
            if (b > bobMax) bobMax = b;
        }
        check(bobMax > 0.1 && bobMin < -0.1, "bob offset oscillates smoothly");

        // shouldPauseGenerator: ONLY pause empty-team IRON/GOLD, never DIAMOND/EMERALD
        Set<Integer> onlyRed = Collections.singleton(0);
        check(!ClassicMechanics.shouldPauseGenerator("IRON_INGOT", 0, onlyRed), "active team 0 IRON runs");
        check(ClassicMechanics.shouldPauseGenerator("IRON_INGOT", 1, onlyRed), "empty team 1 IRON paused");
        check(ClassicMechanics.shouldPauseGenerator("GOLD_INGOT", 2, onlyRed), "empty team 2 GOLD paused");
        check(!ClassicMechanics.shouldPauseGenerator("DIAMOND", 1, onlyRed), "empty team index DIAMOND NEVER paused");
        check(!ClassicMechanics.shouldPauseGenerator("DIAMOND", 5, onlyRed), "team 5 DIAMOND NEVER paused");
        check(!ClassicMechanics.shouldPauseGenerator("EMERALD", -1, onlyRed), "neutral EMERALD NEVER paused");

        // ArenaCameraService smoothstep, shortest-arc yaw, pitch clamp
        check(ClassicMechanics.ArenaCameraService.smoothstep(0.0) == 0.0, "smoothstep(0) == 0");
        check(ClassicMechanics.ArenaCameraService.smoothstep(1.0) == 1.0, "smoothstep(1) == 1");
        double prevSs = -1.0;
        for (int s = 0; s <= 10; s++) {
            double v = ClassicMechanics.ArenaCameraService.smoothstep(s / 10.0);
            check(Double.isFinite(v) && v >= prevSs, "smoothstep monotonic and finite");
            prevSs = v;
        }
        float midYaw = ClassicMechanics.ArenaCameraService.lerpYaw(350.0f, 10.0f, 0.5);
        check(Math.abs(midYaw - 0.0f) < 0.01f || Math.abs(midYaw - 360.0f) < 0.01f, "yaw 350->10 crosses 0 shortest arc");
        check(ClassicMechanics.ArenaCameraService.clampPitch(120.0f) == 90.0f
                && ClassicMechanics.ArenaCameraService.clampPitch(-120.0f) == -90.0f
                && Float.isFinite(ClassicMechanics.ArenaCameraService.clampPitch(Float.NaN)), "pitch clamped to [-90, 90]");

        // Swords non-droppable, real container types, prelobby absolute protection, trap_web lore <= 34 visible chars
        for (String sw : new String[]{"WOOD_SWORD", "WOODEN_SWORD", "STONE_SWORD", "IRON_SWORD", "GOLD_SWORD", "GOLDEN_SWORD", "DIAMOND_SWORD"}) {
            check(ClassicMechanics.isSwordMaterial(sw), "sword blocked: " + sw);
        }
        check(!ClassicMechanics.isSwordMaterial("IRON_INGOT") && !ClassicMechanics.isSwordMaterial("WOOL"), "resources/blocks allowed");
        check(ClassicMechanics.isContainerInventoryType("CHEST")
                && ClassicMechanics.isContainerInventoryType("ENDER_CHEST")
                && !ClassicMechanics.isContainerInventoryType("CRAFTING"), "container inventory types");
        check(ClassicMechanics.isPrelobbyProtected("WAITING", false, false)
                && ClassicMechanics.isPrelobbyProtected("COUNTDOWN", false, false)
                && ClassicMechanics.isPrelobbyProtected("LIVE", true, false)
                && !ClassicMechanics.isPrelobbyProtected("WAITING", false, true)
                && !ClassicMechanics.isPrelobbyProtected("LIVE", false, false), "prelobby protection covers WAITING/COUNTDOWN/INTRO");
        for (String line : ClassicMechanics.TRAP_WEB_LORE) {
            String vis = line.replaceAll("\u00a7[0-9a-fk-or]", "");
            check(vis.length() <= 34, "trap_web lore line <= 34 visible chars: " + vis);
        }

        System.out.println("PASS ClassicMechanicsTest " + assertions + " assertions");
    }
}
