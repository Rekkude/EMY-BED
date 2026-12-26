package io.recodex.bedwars.platform;

import java.util.UUID;

public final class TacticalEmyTest {
    private static int assertions = 0;

    private static void check(boolean cond, String msg) {
        if (!cond) throw new AssertionError("FAIL: " + msg);
        assertions++;
    }

    public static void main(String[] args) {
        check(TacticalEmyRules.resolveVote(2, 2) == TacticalEmyRules.Variant.CLASSIC_PURE, "tie defaults CLASSIC_PURE");
        check(TacticalEmyRules.resolveVote(1, 2) == TacticalEmyRules.Variant.TACTICAL_EMY, "majority selects TACTICAL_EMY");

        check(TacticalEmyRules.isPulseWarning(135, TacticalEmyRules.PULSE_FIRST_SEC), "warns within 20s of 02:30");
        check(!TacticalEmyRules.isPulseWarning(120, TacticalEmyRules.PULSE_FIRST_SEC), "no warn at 30s before 02:30");
        check(!TacticalEmyRules.isPulseCaptureComplete(0L, 3000L, true), "pulse cancelled by damage");
        check(TacticalEmyRules.isPulseCaptureComplete(0L, 2500L, false), "pulse completes at 2.5s");

        check(!TacticalEmyRules.isRecallComplete(0L, 3500L, true, false), "recall cancelled by damage");
        check(!TacticalEmyRules.isRecallComplete(0L, 3500L, false, true), "recall cancelled by move");
        check(TacticalEmyRules.isRecallComplete(0L, 3000L, false, false), "recall completes at 3.0s");

        check(TacticalEmyRules.clampKnockPulseDamage(5.0) == 1.0, "knock pulse capped at 0.5 heart (1.0)");
        check(TacticalEmyRules.clampKnockPulseDamage(-1.0) == 0.0, "knock pulse sanitizes negative");

        TacticalEmyRules rules = new TacticalEmyRules();
        UUID id = UUID.randomUUID();
        check(rules.tryUseRecall(id, 1000L), "recall allowed initially");
        check(!rules.tryUseRecall(id, 2000L), "recall blocked during 30s cooldown");
        check(rules.tryUseRecall(id, 31_000L), "recall allowed after 30s");

        check(rules.tryUseTempWall(id, 1000L), "temp wall allowed initially");
        check(!rules.tryUseTempWall(id, 5000L), "temp wall blocked during 15s cooldown");
        check(rules.tryUseTempWall(id, 16_000L), "temp wall allowed after 15s");

        check(rules.tryUseKnockPulse(id, 1000L), "knock pulse allowed initially");
        check(!rules.tryUseKnockPulse(id, 5000L), "knock pulse blocked during 12s cooldown");
        check(rules.tryUseKnockPulse(id, 13_000L), "knock pulse allowed after 12s");

        rules.clearPlayer(id);
        check(rules.tryUseRecall(id, 1000L), "clearPlayer resets cooldowns");

        // All 7 CLASSIC tactical tools defaults & shop cooldowns (no vote gate!)
        check(TacticalEmyRules.TacticalItem.values().length == 7, "exactly 7 tactical items");

        // 1. Tracker Compass: blocked while own bed is alive, allowed once destroyed, max 1/match
        check(rules.checkBuy(id, TacticalEmyRules.TacticalItem.TRACKER_COMPASS, 0, 10_000L, true) == TacticalEmyRules.BuyStatus.BED_ALIVE, "compass blocked with bed alive");
        check(rules.recordTacticalPurchase(id, TacticalEmyRules.TacticalItem.TRACKER_COMPASS, 0, 10_000L, false) == TacticalEmyRules.BuyStatus.OK, "compass bought once bed lost");
        check(rules.checkBuy(id, TacticalEmyRules.TacticalItem.TRACKER_COMPASS, 0, 20_000L, false) == TacticalEmyRules.BuyStatus.LIMIT_REACHED, "compass double-buy blocked");
        check(rules.remainingPurchases(id, TacticalEmyRules.TacticalItem.TRACKER_COMPASS) == 0, "compass remaining 0");

        // 2. Emergency Crystal: max 2/match, 45s shop cooldown
        check(rules.recordTacticalPurchase(id, TacticalEmyRules.TacticalItem.EMERGENCY_CRYSTAL, 0, 1000L, true) == TacticalEmyRules.BuyStatus.OK, "crystal 1/2");
        check(rules.checkBuy(id, TacticalEmyRules.TacticalItem.EMERGENCY_CRYSTAL, 1, 1000L, true) == TacticalEmyRules.BuyStatus.INV_FULL, "crystal inv limit 1");
        check(rules.checkBuy(id, TacticalEmyRules.TacticalItem.EMERGENCY_CRYSTAL, 0, 20_000L, true) == TacticalEmyRules.BuyStatus.COOLDOWN, "crystal 45s cooldown active");
        check(rules.remainingShopCooldownSec(id, TacticalEmyRules.TacticalItem.EMERGENCY_CRYSTAL, 20_000L) == 26L, "crystal cooldown rem 26s");
        check(rules.recordTacticalPurchase(id, TacticalEmyRules.TacticalItem.EMERGENCY_CRYSTAL, 0, 46_000L, true) == TacticalEmyRules.BuyStatus.OK, "crystal 2/2 after 45s");
        check(rules.checkBuy(id, TacticalEmyRules.TacticalItem.EMERGENCY_CRYSTAL, 0, 999_000L, true) == TacticalEmyRules.BuyStatus.LIMIT_REACHED, "crystal match limit 2");

        // 3. Base Return (Recall): max 2/match, 60s cooldown
        check(rules.maxPerMatch(TacticalEmyRules.TacticalItem.BASE_RETURN) == 2, "recall max 2");
        check(rules.shopCooldownMs(TacticalEmyRules.TacticalItem.BASE_RETURN) == 60_000L, "recall cd 60s");
        check(rules.recordTacticalPurchase(id, TacticalEmyRules.TacticalItem.BASE_RETURN, 0, 1000L, true) == TacticalEmyRules.BuyStatus.OK, "recall 1/2");
        check(rules.checkBuy(id, TacticalEmyRules.TacticalItem.BASE_RETURN, 0, 50_000L, true) == TacticalEmyRules.BuyStatus.COOLDOWN, "recall cd active at 49s");
        check(rules.recordTacticalPurchase(id, TacticalEmyRules.TacticalItem.BASE_RETURN, 0, 61_000L, true) == TacticalEmyRules.BuyStatus.OK, "recall 2/2 after 60s");

        // 4. Retention Net (Red de retención): max 5/match, 35s cooldown
        check(rules.maxPerMatch(TacticalEmyRules.TacticalItem.RETENTION_NET) == 5, "retention net max 5");
        check(rules.shopCooldownMs(TacticalEmyRules.TacticalItem.RETENTION_NET) == 35_000L, "retention net cd 35s");
        long t = 1000L;
        for (int i = 0; i < 5; i++) {
            check(rules.recordTacticalPurchase(id, TacticalEmyRules.TacticalItem.RETENTION_NET, 0, t, true) == TacticalEmyRules.BuyStatus.OK, "net buy " + (i + 1));
            if (i < 4) {
                check(rules.checkBuy(id, TacticalEmyRules.TacticalItem.RETENTION_NET, 0, t + 10_000L, true) == TacticalEmyRules.BuyStatus.COOLDOWN, "net cd active");
            }
            t += 35_000L;
        }
        check(rules.checkBuy(id, TacticalEmyRules.TacticalItem.RETENTION_NET, 0, t + 100_000L, true) == TacticalEmyRules.BuyStatus.LIMIT_REACHED, "net limit 5/5");

        // 5. Slime Pad: max 3/match, 30s cooldown
        check(rules.maxPerMatch(TacticalEmyRules.TacticalItem.SLIME_PAD) == 3, "slime pad max 3");
        check(rules.shopCooldownMs(TacticalEmyRules.TacticalItem.SLIME_PAD) == 30_000L, "slime pad cd 30s");

        // 6. Bridge Anchor: max 3/match, 35s cooldown
        check(rules.maxPerMatch(TacticalEmyRules.TacticalItem.BRIDGE_ANCHOR) == 3, "anchor max 3");
        check(rules.shopCooldownMs(TacticalEmyRules.TacticalItem.BRIDGE_ANCHOR) == 35_000L, "anchor cd 35s");

        // 7. Sound Decoy: max 3/match, 30s cooldown
        check(rules.maxPerMatch(TacticalEmyRules.TacticalItem.SOUND_DECOY) == 3, "decoy max 3");
        check(rules.shopCooldownMs(TacticalEmyRules.TacticalItem.SOUND_DECOY) == 30_000L, "decoy cd 30s");

        // YAML override support
        rules.setRuleOverride(TacticalEmyRules.TacticalItem.RETENTION_NET, 4, 20_000L);
        check(rules.maxPerMatch(TacticalEmyRules.TacticalItem.RETENTION_NET) == 4, "yaml override max 4");
        check(rules.shopCooldownMs(TacticalEmyRules.TacticalItem.RETENTION_NET) == 20_000L, "yaml override cd 20s");
        rules.clearRuleOverrides();

        // clearPlayer resets purchases & shop cooldowns
        rules.clearPlayer(id);
        check(rules.purchasedCount(id, TacticalEmyRules.TacticalItem.RETENTION_NET) == 0, "clearPlayer resets purchases");
        check(rules.remainingShopCooldownMs(id, TacticalEmyRules.TacticalItem.EMERGENCY_CRYSTAL, 2000L) == 0L, "clearPlayer resets shop cooldowns");

        // Storage guard: shop/plugin menus & own inventory allowed; external containers blocked
        check(!TacticalEmyRules.shouldBlockTacticalStorage(true, true, true, false, true, false), "buying in Shop chest GUI must be allowed");
        check(!TacticalEmyRules.shouldBlockTacticalStorage(true, true, false, true, true, false), "shift-clicking inside Shop must be allowed");
        check(!TacticalEmyRules.shouldBlockTacticalStorage(false, false, false, false, true, true), "moving in own inventory allowed");
        check(!TacticalEmyRules.shouldBlockTacticalStorage(false, true, false, false, true, false), "moving in bottom inv while chest open allowed");
        check(TacticalEmyRules.shouldBlockTacticalStorage(false, true, true, false, false, true), "placing cursor into external chest blocked");
        check(TacticalEmyRules.shouldBlockTacticalStorage(false, true, false, true, true, false), "shift-clicking into external chest blocked");

        // Shop ID mapping
        check(TacticalEmyRules.TacticalItem.byShopId("trap_web") == TacticalEmyRules.TacticalItem.RETENTION_NET, "byShopId trap_web");
        check(TacticalEmyRules.TacticalItem.byShopId("slime_pad") == TacticalEmyRules.TacticalItem.SLIME_PAD, "byShopId slime_pad");
        check(TacticalEmyRules.TacticalItem.byShopId("bridge_anchor") == TacticalEmyRules.TacticalItem.BRIDGE_ANCHOR, "byShopId bridge_anchor");

        System.out.println("PASS TacticalEmyTest " + assertions + " assertions");
    }
}
