package io.recodex.bedwars.lens;

import io.recodex.bedwars.platform.hud.VisualProfile;
import io.recodex.bedwars.platform.lens.*;
import java.util.*;

/** Standalone unit tests for EMY Lens Engine (MIT-clean). */
public final class LensEngineTest {
    private static int assertions;

    private static void check(boolean cond, String msg) {
        assertions++;
        if (!cond) throw new AssertionError("FAIL: " + msg);
    }

    public static void main(String[] args) {
        // 1. Orbit path generation & smoothstep sampling
        CameraPath orbit = CameraPath.arenaOrbit("studio_orbit", 0, 130, 0, 20, 10);
        check(orbit.points().size() == 5, "orbit has 5 waypoints");
        check(orbit.totalTicks() == 40, "orbit totalTicks=40");
        CameraPoint start = orbit.sampleAt(0);
        CameraPoint end = orbit.sampleAt(40);
        check(Math.abs(start.x - 20.0) < 1e-6, "orbit starts at +X");
        check(Math.abs(end.x - 20.0) < 1e-6, "orbit closes loop");
        CameraPoint mid = orbit.sampleAt(5);
        check(Double.isFinite(mid.x) && Double.isFinite(mid.yaw), "midpoint finite");

        // 2. Competitive / opt-out immediately restores without playback
        UUID viewer = UUID.randomUUID();
        LensSession optOut = new LensSession(viewer, orbit, VisualProfile.COMPETITIVE);
        check(!optOut.start(), "COMPETITIVE skips cinematic");
        check(optOut.state() == LensSession.State.RESTORED, "COMPETITIVE transitions to RESTORED");

        // 3. Full playback runs and auto-restores deterministically
        LensSession full = new LensSession(viewer, orbit, VisualProfile.FULL);
        check(full.start(), "FULL starts playback");
        int steps = 0;
        while (full.state() == LensSession.State.PLAYING) {
            check(full.step() != null, "step emits camera point");
            steps++;
            check(steps <= 100, "playback terminates deterministically");
        }
        check(full.state() == LensSession.State.RESTORED, "auto-restored at end");
        full.restore(); // idempotent
        check(full.state() == LensSession.State.RESTORED, "restore is idempotent");

        // 4. Reduced profile runs in half duration
        LensSession reduced = new LensSession(viewer, orbit, VisualProfile.REDUCED);
        check(reduced.start(), "REDUCED starts playback");
        int reducedSteps = 0;
        while (reduced.state() == LensSession.State.PLAYING) {
            reduced.step();
            reducedSteps++;
        }
        check(reducedSteps < steps, "REDUCED finishes faster than FULL");

        System.out.println("PASS LensEngineTest " + assertions + " assertions");
    }
}
