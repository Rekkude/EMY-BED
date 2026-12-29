package io.recodex.bedwars.platform;

import java.util.UUID;

/**
 * Deterministic unit tests for FalloutIntroCamera:
 * 96 ticks (~4.8s), smoothstep easing, shortest-angle yaw wrap (no 359->1 jumps or NaN),
 * 4-team rotated Shot 2 & Shot 3, collision safety against Reactor/Prelobby,
 * unified FALLOUT HUD/BossBar formatting (zero CLASICO leak), and cleanup.
 */
public final class FalloutIntroCameraTest {
    private static int checks = 0;

    private static void ok(boolean cond, String msg) {
        checks++;
        if (!cond) throw new AssertionError("FAIL: " + msg);
    }

    public static void main(String[] args) {
        ok(FalloutIntroCamera.TOTAL_TICKS == 96, "total duration is 96 ticks");
        ok(FalloutIntroCamera.SHOT1_END == 32 && FalloutIntroCamera.SHOT2_END == 64 && FalloutIntroCamera.SHOT3_END == 96,
            "shot boundaries 32/64/96");
        ok(FalloutIntroCamera.BEDROCK_TICK_STEP == 2, "Bedrock tick step = 2");

        // Smoothstep properties
        ok(Math.abs(FalloutIntroCamera.smoothstep(0.0) - 0.0) < 1e-9, "smoothstep(0)=0");
        ok(Math.abs(FalloutIntroCamera.smoothstep(0.5) - 0.5) < 1e-9, "smoothstep(0.5)=0.5");
        ok(Math.abs(FalloutIntroCamera.smoothstep(1.0) - 1.0) < 1e-9, "smoothstep(1)=1");
        ok(FalloutIntroCamera.smoothstep(0.2) < 0.2 && FalloutIntroCamera.smoothstep(0.8) > 0.8, "smoothstep S-curve");

        // Shortest-angle yaw wrap (359 -> 1 = +2, 1 -> 359 = -2, never 358!)
        ok(Math.abs(FalloutIntroCamera.shortestAngleDelta(359f, 1f) - 2f) < 1e-4, "wrap 359->1 is +2");
        ok(Math.abs(FalloutIntroCamera.shortestAngleDelta(1f, 359f) + 2f) < 1e-4, "wrap 1->359 is -2");
        ok(Math.abs(FalloutIntroCamera.lerpAngle(359f, 1f, 0.5) - 360f) < 1e-4, "lerpAngle midpoint smooth");

        int[] sampleTicks = {0, 16, 32, 48, 64, 80, 95};
        for (int team = 0; team < 4; team++) {
            for (int tick : sampleTicks) {
                FalloutIntroCamera.CameraFrame f = FalloutIntroCamera.frameAtTeam(tick, team);
                ok(Double.isFinite(f.x) && Double.isFinite(f.y) && Double.isFinite(f.z), "finite coords at t=" + tick);
                ok(Float.isFinite(f.yaw) && Float.isFinite(f.pitch), "finite yaw/pitch at t=" + tick);
                ok(f.y < 112.0, "camera always stays below prelobby Y=112 (" + f.y + ")");
                // Never inside Reactor core ([-3..3] x [68..95])
                ok(!(Math.abs(f.x) <= 3.5 && Math.abs(f.z) <= 3.5 && f.y <= 96.0), "camera clears Reactor core");
                if (tick < 32) ok(f.shot == 1, "shot 1 at t=" + tick);
                else if (tick < 64) ok(f.shot == 2, "shot 2 at t=" + tick);
                else ok(f.shot == 3, "shot 3 at t=" + tick);
            }
        }

        // Shot 2 & Shot 3 properly rotated for all 4 teams (Red/Blue/Green/Yellow)
        FalloutIntroCamera.CameraFrame s2r = FalloutIntroCamera.frameAtTeam(40, 0);
        FalloutIntroCamera.CameraFrame s2b = FalloutIntroCamera.frameAtTeam(40, 1);
        FalloutIntroCamera.CameraFrame s2g = FalloutIntroCamera.frameAtTeam(40, 2);
        FalloutIntroCamera.CameraFrame s2y = FalloutIntroCamera.frameAtTeam(40, 3);
        ok(Math.abs(s2r.x + s2b.x) < 1e-4 && Math.abs(s2r.z + s2b.z) < 1e-4, "Shot 2 Red/Blue opposite");
        ok(Math.abs(s2g.x + s2y.x) < 1e-4 && Math.abs(s2g.z + s2y.z) < 1e-4, "Shot 2 Green/Yellow opposite");
        ok(Math.hypot(s2r.x - s2g.x, s2r.z - s2g.z) > 40.0, "Shot 2 distinct per team");

        FalloutIntroCamera.CameraFrame s3r = FalloutIntroCamera.frameAtTeam(80, 0);
        FalloutIntroCamera.CameraFrame s3b = FalloutIntroCamera.frameAtTeam(80, 1);
        FalloutIntroCamera.CameraFrame s3g = FalloutIntroCamera.frameAtTeam(80, 2);
        ok(Math.abs(s3r.z + s3b.z) < 1e-4 && Math.hypot(s3r.x - s3g.x, s3r.z - s3g.z) > 30.0, "Shot 3 rotated per team");

        // Unified FALLOUT presentation + zero CLASICO leak in BossBar
        ok(FalloutIntroCamera.HERO_TITLE.contains("FALLOUT"), "hero title is FALLOUT");
        ok(!FalloutIntroCamera.HERO_TITLE.contains("CL\u00c1SICO"), "hero title never CLASICO");
        ok(FalloutIntroCamera.shot1Subtitle("CLASSIC").contains("Equipos"), "shot1 classic");
        ok(FalloutIntroCamera.shot1Subtitle("FRACTURE").contains("Fracture"), "shot1 fracture");
        ok(FalloutIntroCamera.shot2Subtitle("CLASSIC").contains("Protege tu cama"), "shot2 classic rules");
        ok(FalloutIntroCamera.shot2Subtitle("FRACTURE").contains("Radiaci\u00f3n activa"), "shot2 fracture rules");
        ok(FalloutIntroCamera.shot3ActionBar("Rojo").contains("Rojo"), "shot3 team actionbar");
        ok(FalloutIntroCamera.chatHeader("CLASSIC").contains("Refugio 77"), "chat header present");

        String bbClassic = FalloutIntroCamera.formatBossBar("\u00a76\u00a7lCL\u00c1SICO \u00a78\u2022 \u00a7f7 herramientas t\u00e1cticas activas");
        ok(bbClassic.contains("FALLOUT") && bbClassic.contains("Refugio 77") && !bbClassic.contains("CL\u00c1SICO")
            && bbClassic.contains("7 herramientas t\u00e1cticas activas"), "BossBar replaces CLASICO preserving tail: " + bbClassic);
        String bbFracture = FalloutIntroCamera.formatBossBar("\u00a7d\u00a7lFRACTURE \u00a78\u2022 \u00a7fGrieta activa");
        ok(bbFracture.contains("FALLOUT") && !bbFracture.contains("FRACTURE") && bbFracture.contains("Grieta activa"),
            "BossBar replaces FRACTURE preserving tail: " + bbFracture);

        // Scoreboard shortMapLabel
        ok("Refugio 77".equals(ExperienceService.shortMapLabel("fallout_4t")), "Scoreboard shortMapLabel is Refugio 77");

        // Cleanup on early leave/quit/onDisable
        FalloutIntroCamera cam = new FalloutIntroCamera();
        UUID u = UUID.fromString("00000000-0000-0000-0000-0000000000f7");
        cam.startViewer(u);
        ok(cam.isViewing(u), "viewer tracked");
        cam.clearViewer(u);
        ok(!cam.isViewing(u), "viewer cleared on leave/quit");
        cam.startViewer(u);
        cam.clearAll();
        ok(!cam.isViewing(u), "clearAll wipes viewers on onDisable");

        // isFalloutArena matches id & world name, rejects others
        ok(FalloutIntroCamera.isFalloutArena("fallout_4t", "rx_fallout_4t"), "accepts fallout_4t/rx_fallout_4t");
        ok(FalloutIntroCamera.isFalloutArena("custom_id", "rx_fallout_4t"), "accepts via world name rx_fallout_4t");
        ok(FalloutIntroCamera.isFalloutArena("FALLOUT_4T", "other"), "accepts case-insensitive id");
        ok(!FalloutIntroCamera.isFalloutArena("backrooms_4t", "rx_backrooms_4t"), "rejects backrooms_4t");
        ok(!FalloutIntroCamera.isFalloutArena("blitz_casino_4t", "rx_blitz_casino_4t"), "rejects blitz_casino_4t");

        // shouldAbortIntro: /bed start & TEST (WAITING->WAITING) MUST NOT abort on tick 0!
        ok(!FalloutIntroCamera.shouldAbortIntro(0, true, io.recodex.bedwars.core.Match.State.WAITING, io.recodex.bedwars.core.Match.State.WAITING),
            "/bed start WAITING at tick 0 continues intro");
        ok(!FalloutIntroCamera.shouldAbortIntro(64, true, io.recodex.bedwars.core.Match.State.WAITING, io.recodex.bedwars.core.Match.State.WAITING),
            "/bed start WAITING at tick 64 continues intro");
        ok(!FalloutIntroCamera.shouldAbortIntro(0, true, io.recodex.bedwars.core.Match.State.LIVE, io.recodex.bedwars.core.Match.State.LIVE),
            "normal countdown LIVE at tick 0 continues intro");
        ok(FalloutIntroCamera.shouldAbortIntro(96, true, io.recodex.bedwars.core.Match.State.WAITING, io.recodex.bedwars.core.Match.State.WAITING),
            "completes and teleports to spawn at tick 96");
        ok(FalloutIntroCamera.shouldAbortIntro(10, true, io.recodex.bedwars.core.Match.State.FINISHED, io.recodex.bedwars.core.Match.State.LIVE),
            "aborts cleanly if match finishes early");
        ok(FalloutIntroCamera.shouldAbortIntro(10, false, io.recodex.bedwars.core.Match.State.WAITING, io.recodex.bedwars.core.Match.State.WAITING),
            "aborts cleanly if world unloads");

        System.out.println("PASS FalloutIntroCameraTest " + checks + " assertions");
    }
}
