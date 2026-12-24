package io.recodex.bedwars.platform.blitz;

public final class BlitzMechanicsTest {
    private static int assertions = 0;

    private static void check(boolean cond, String msg) {
        if (!cond) throw new AssertionError("FAIL: " + msg);
        assertions++;
    }

    public static void main(String[] args) {
        // 1. ResourcePulsePolicy
        check(!BlitzMechanics.ResourcePulsePolicy.shouldTrigger(true, false, 35, 35), "no pulse outside LIVE");
        check(!BlitzMechanics.ResourcePulsePolicy.shouldTrigger(false, true, 35, 35), "no pulse when disabled");
        check(BlitzMechanics.ResourcePulsePolicy.shouldTrigger(true, true, 35, 35), "pulse fires at exact 35s interval");
        check(!BlitzMechanics.ResourcePulsePolicy.shouldTrigger(true, true, 34, 35), "no pulse at 34s");
        check(BlitzMechanics.ResourcePulsePolicy.nextPulseIn(10, 35) == 25, "nextPulseIn accurate");

        // 2. IncursionPolicy
        check(!BlitzMechanics.IncursionPolicy.isIncursionActive(true, 100, 120, true, false, 25.0, 144.0), "no incursion before 120s");
        check(!BlitzMechanics.IncursionPolicy.isIncursionActive(true, 130, 120, true, true, 25.0, 144.0), "incursion respects 4/4 invisibility");
        check(!BlitzMechanics.IncursionPolicy.isIncursionActive(true, 130, 120, false, false, 25.0, 144.0), "no incursion if rival bed destroyed");
        check(BlitzMechanics.IncursionPolicy.isIncursionActive(true, 130, 120, true, false, 100.0, 144.0), "incursion activates for visible attacker in rival base");

        // 3. InnerRegenPolicy
        check(BlitzMechanics.InnerRegenPolicy.canRegen(true, true, false, 50.0, 100.0, 5000L, 4000L), "inner regen active near living bed out of combat");
        check(!BlitzMechanics.InnerRegenPolicy.canRegen(true, true, false, 50.0, 100.0, 2000L, 4000L), "inner regen blocked during 4s combat lock");
        check(!BlitzMechanics.InnerRegenPolicy.canRegen(true, false, false, 50.0, 100.0, 5000L, 4000L), "inner regen disabled when bed destroyed");
        check(!BlitzMechanics.InnerRegenPolicy.canRegen(true, true, true, 50.0, 100.0, 5000L, 4000L), "inner regen disabled in endgame");

        // 4. LastBreathPolicy (once per team, non-stackable)
        BlitzMechanics.BlitzState state = new BlitzMechanics.BlitzState();
        check(state.lastBreath.triggerOnce("demo_blitz", 0, 10_000L, 6000L), "LastBreath triggers once on bed break");
        check(!state.lastBreath.triggerOnce("demo_blitz", 0, 11_000L, 6000L), "LastBreath cannot trigger twice / stack");
        check(state.lastBreath.isActive("demo_blitz", 0, 13_000L), "LastBreath active within 6s window");
        check(!state.lastBreath.isActive("demo_blitz", 0, 17_000L), "LastBreath expires after 6s window");

        // 5. Combat lock tracking & HUD status transitions (Pulso -> Incursion -> Endgame)
        java.util.UUID pId = java.util.UUID.randomUUID();
        state.recordDamage(pId, 10_000L);
        check(state.msSinceLastDamage(pId, 12_500L) == 2500L, "damage timestamp tracked accurately");
        check(!BlitzMechanics.InnerRegenPolicy.canRegen(true, true, false, 10.0, 100.0, state.msSinceLastDamage(pId, 12_500L), 4000L), "combat lock blocks regen");
        check(BlitzMechanics.InnerRegenPolicy.canRegen(true, true, false, 10.0, 100.0, state.msSinceLastDamage(pId, 15_000L), 4000L), "regen resumes after 4s");
        check(state.hudStatusLine("demo_blitz", 10, 35, false).contains("Pulso en 25s"), "HUD shows Pulso countdown");
        state.setIncursion("demo_blitz", true);
        check(state.hudStatusLine("demo_blitz", 130, 35, false).contains("INCURSI"), "HUD shows INCURSION when active");
        check(state.hudStatusLine("demo_blitz", 300, 35, true).contains("Muerte"), "HUD shows Muerte Subita in endgame");

        // 6. Deterministic cleanup
        state.clearArena("demo_blitz");
        check(!state.hasIncursion("demo_blitz") && !state.lastBreath.isActive("demo_blitz", 0, 11_000L), "clearArena removes all blitz state");
        state.clearAll();
        check(!state.hasIncursion("demo_blitz") && state.msSinceLastDamage(pId, 20_000L) == Long.MAX_VALUE, "clearAll leaves zero residual state");

        // 7. BlitzFlow deterministic 4 phases (00:00, 01:30, 03:00, 04:30, hard close 06:00)
        check(BlitzMechanics.BlitzFlow.phaseAt(0) == BlitzMechanics.BlitzPhase.CALMA, "00:00 is CALMA");
        check(BlitzMechanics.BlitzFlow.phaseAt(89) == BlitzMechanics.BlitzPhase.CALMA, "01:29 is CALMA");
        check(BlitzMechanics.BlitzFlow.phaseAt(90) == BlitzMechanics.BlitzPhase.RELEVO, "01:30 is RELEVO");
        check(BlitzMechanics.BlitzFlow.phaseAt(180) == BlitzMechanics.BlitzPhase.ASCENSO, "03:00 is ASCENSO");
        check(BlitzMechanics.BlitzFlow.phaseAt(270) == BlitzMechanics.BlitzPhase.RUPTURA, "04:30 is RUPTURA");
        check(!BlitzMechanics.BlitzFlow.isMidBonusActive(60) && BlitzMechanics.BlitzFlow.isMidBonusActive(120), "Mid bonus active ONLY in RELEVO");
        check(!BlitzMechanics.BlitzFlow.isRegenDisabled(120) && BlitzMechanics.BlitzFlow.isRegenDisabled(180) && BlitzMechanics.BlitzFlow.isRegenDisabled(300), "regen disabled in ASCENSO/RUPTURA");
        check(BlitzMechanics.BlitzFlow.isPreWarnDue(80) && !BlitzMechanics.BlitzFlow.isPreWarnDue(350), "10s pre-warn fires before transitions only");
        check(!BlitzMechanics.BlitzFlow.isHardClose(359) && BlitzMechanics.BlitzFlow.isHardClose(360), "hard close triggers at 06:00");
        for (BlitzMechanics.BlitzPhase ph : BlitzMechanics.BlitzPhase.values()) {
            check(ph.effect.length() <= 42, "phase effect <= 42 chars: " + ph.name());
        }

        // 8. ModeHandler isolation, parseMode default CLASSIC, 3-beat cinematic, <= 44 visible chars
        check(io.recodex.bedwars.platform.ModeHandler.parseMode(null) == io.recodex.bedwars.core.Match.Mode.CLASSIC, "null mode defaults to CLASSIC");
        check(io.recodex.bedwars.platform.ModeHandler.parseMode("blitz") == io.recodex.bedwars.core.Match.Mode.BLITZ, "parseMode BLITZ");
        check(io.recodex.bedwars.platform.ModeHandler.parseMode("FRACTURE") == io.recodex.bedwars.core.Match.Mode.FRACTURE, "parseMode FRACTURE");
        io.recodex.bedwars.platform.ModeHandler.Spec blitzSpec = io.recodex.bedwars.platform.ModeHandler.BLITZ;
        String blitzAll = (blitzSpec.defendPrompt + " " + blitzSpec.setupPrompt + " " + blitzSpec.introSubtitle1 + " " + blitzSpec.introSubtitle2).toLowerCase();
        check(!blitzAll.contains("classic") && !blitzAll.contains("cama"), "BLITZ ModeHandler never leaks CLASSIC or cama");
        check(io.recodex.bedwars.platform.ModeHandler.CLASSIC.setupPrompt.contains("Cama"), "CLASSIC setup asks for Cama");
        check(blitzSpec.setupPrompt.contains("Nexo"), "BLITZ setup asks for Nexo");
        check(io.recodex.bedwars.platform.ModeHandler.beatAt(0.5, 8.0) == io.recodex.bedwars.platform.ModeHandler.IntroBeat.MID_OVERVIEW, "beat 1 MID_OVERVIEW");
        check(io.recodex.bedwars.platform.ModeHandler.beatAt(3.5, 8.0) == io.recodex.bedwars.platform.ModeHandler.IntroBeat.ISLAND_OBJECTIVE, "beat 2 ISLAND_OBJECTIVE");
        check(io.recodex.bedwars.platform.ModeHandler.beatAt(6.5, 8.0) == io.recodex.bedwars.platform.ModeHandler.IntroBeat.SPAWN_DESCENT, "beat 3 SPAWN_DESCENT");
        for (io.recodex.bedwars.platform.ModeHandler.Spec sp : new io.recodex.bedwars.platform.ModeHandler.Spec[]{
                io.recodex.bedwars.platform.ModeHandler.CLASSIC, blitzSpec, io.recodex.bedwars.platform.ModeHandler.FRACTURE}) {
            check(sp.introSubtitle1.replaceAll("\u00a7[0-9a-fk-or]", "").length() <= 44, sp.displayName + " sub1 <= 44");
            check(sp.introSubtitle2.replaceAll("\u00a7[0-9a-fk-or]", "").length() <= 44, sp.displayName + " sub2 <= 44");
        }

        System.out.println("PASS BlitzMechanicsTest " + assertions + " assertions");
    }
}
