package io.recodex.bedwars.platform;

import java.util.UUID;

/** Deterministic unit tests for FalloutIntroCamera (3 shots, finite yaw/pitch, mode subtitles, cleanup). */
public final class FalloutIntroCameraTest {
    private static int checks = 0;

    private static void ok(boolean cond, String msg) {
        checks++;
        if (!cond) throw new AssertionError("FAIL: " + msg);
    }

    public static void main(String[] args) {
        int[][] spawns = FalloutMapBuilder.teamSpawns();
        int[] sampleTicks = {0, 16, 32, 46, 60, 75, 89, 90};

        for (int team = 0; team < spawns.length; team++) {
            double bx = spawns[team][0] + 0.5;
            double by = spawns[team][1];
            double bz = spawns[team][2] + 0.5;
            for (int tick : sampleTicks) {
                FalloutIntroCamera.CameraFrame f = FalloutIntroCamera.frameAt(tick, bx, by, bz);
                ok(Double.isFinite(f.x) && Double.isFinite(f.y) && Double.isFinite(f.z), "finite coords at tick " + tick);
                ok(Float.isFinite(f.yaw) && Float.isFinite(f.pitch), "finite yaw/pitch at tick " + tick);
                if (tick < 32) ok(f.shot == 1, "shot 1 at tick " + tick);
                else if (tick < 60) ok(f.shot == 2, "shot 2 at tick " + tick);
                else ok(f.shot == 3, "shot 3 at tick " + tick);
            }
        }

        // Shot 3 differs per team (orients specifically to each Cardinal base)
        FalloutIntroCamera.CameraFrame t0 = FalloutIntroCamera.frameAt(70, spawns[0][0] + 0.5, spawns[0][1], spawns[0][2] + 0.5);
        FalloutIntroCamera.CameraFrame t1 = FalloutIntroCamera.frameAt(70, spawns[1][0] + 0.5, spawns[1][1], spawns[1][2] + 0.5);
        FalloutIntroCamera.CameraFrame t2 = FalloutIntroCamera.frameAt(70, spawns[2][0] + 0.5, spawns[2][1], spawns[2][2] + 0.5);
        ok(Math.abs(t0.z - t1.z) > 60.0 && Math.hypot(t0.x - t2.x, t0.z - t2.z) > 40.0, "shot 3 targets each Cardinal team base");

        // Presentation strings: always FALLOUT hero title, mode-specific subtitles
        ok(FalloutIntroCamera.HERO_TITLE.contains("FALLOUT"), "hero title is FALLOUT");
        ok(!FalloutIntroCamera.HERO_TITLE.contains("CL\u00c1SICO"), "hero title never CLASICO");
        ok(FalloutIntroCamera.shot1Subtitle("CLASSIC").contains("Cl\u00e1sico"), "shot1 classic");
        ok(FalloutIntroCamera.shot1Subtitle("BLITZ").contains("Blitz"), "shot1 blitz");
        ok(FalloutIntroCamera.shot1Subtitle("FRACTURE").contains("Fracture"), "shot1 fracture");
        ok(FalloutIntroCamera.shot2Subtitle("CLASSIC").contains("Protege tu cama"), "shot2 classic rules");
        ok(FalloutIntroCamera.shot2Subtitle("BLITZ").contains("El Millonario"), "shot2 blitz rules");
        ok(FalloutIntroCamera.shot2Subtitle("FRACTURE").contains("Radiaci\u00f3n activa"), "shot2 fracture rules");
        ok(FalloutIntroCamera.shot3ActionBar("Rojo").contains("Rojo"), "shot3 team actionbar");
        ok(FalloutIntroCamera.CHAT_HEADER.contains("Refugio 77"), "chat header present");

        // Viewer cleanup on mid-intro disconnect
        FalloutIntroCamera cam = new FalloutIntroCamera();
        UUID u = UUID.fromString("00000000-0000-0000-0000-0000000000f7");
        cam.startViewer(u);
        ok(cam.isViewing(u), "viewer tracked");
        cam.clearViewer(u);
        ok(!cam.isViewing(u), "viewer cleared on leave/quit");

        System.out.println("PASS FalloutIntroCameraTest " + checks + " assertions");
    }
}
