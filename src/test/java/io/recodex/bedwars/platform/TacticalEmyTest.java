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

        System.out.println("PASS TacticalEmyTest " + assertions + " assertions");
    }
}
