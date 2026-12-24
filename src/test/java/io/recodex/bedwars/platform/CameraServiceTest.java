package io.recodex.bedwars.platform;

public final class CameraServiceTest {
    private static int assertions = 0;

    private static void check(boolean cond, String msg) {
        if (!cond) throw new AssertionError("FAIL: " + msg);
        assertions++;
    }

    public static void main(String[] args) {
        for (CameraCurves.Curve c : CameraCurves.Curve.values()) {
            check(CameraCurves.apply(c, 0.0) == 0.0, c + " starts at 0.0");
            check(CameraCurves.apply(c, 1.0) == 1.0, c + " ends at 1.0");
            double prev = -1.0;
            for (int i = 0; i <= 20; i++) {
                double v = CameraCurves.apply(c, i / 20.0);
                check(Double.isFinite(v) && v >= prev - 1e-9, c + " monotonic & finite");
                prev = v;
            }
            check(Double.isFinite(CameraCurves.apply(c, Double.NaN)), c + " sanitizes NaN");
        }
        check(CameraCurves.parseCurve("cubic") == CameraCurves.Curve.CUBIC, "parse CUBIC");
        check(CameraCurves.parseCurve("LINEAR") == CameraCurves.Curve.LINEAR, "parse LINEAR");
        check(CameraCurves.parseCurve("unknown") == CameraCurves.Curve.SMOOTHSTEP, "unknown curve defaults SMOOTHSTEP");

        // Shortest-arc yaw (350 -> 10 passes through 0, delta +20, not -340)
        float mid = CameraCurves.lerpYaw(350.0f, 10.0f, 0.5);
        check(Math.abs(mid) < 0.01f || Math.abs(mid - 360.0f) < 0.01f, "350->10 mid is 0");
        float q1 = CameraCurves.lerpYaw(350.0f, 10.0f, 0.25);
        check(Math.abs(q1 - 355.0f) < 0.01f, "350->10 quarter is 355");
        check(Float.isFinite(CameraCurves.lerpYaw(Float.NaN, 10.0f, 0.5)), "lerpYaw sanitizes NaN");

        // Pitch clamp [-90, 90]
        check(CameraCurves.clampPitch(140.0f) == 90.0f, "pitch clamps high to 90");
        check(CameraCurves.clampPitch(-140.0f) == -90.0f, "pitch clamps low to -90");
        check(CameraCurves.clampPitch(Float.POSITIVE_INFINITY) == 0.0f, "pitch sanitizes Infinity");

        // Configurable 3 beats from cameras.yml
        check(CameraCurves.beatAt(1.0, 2.5, 5.5) == ModeHandler.IntroBeat.MID_OVERVIEW, "beat 1 MID_OVERVIEW");
        check(CameraCurves.beatAt(3.0, 2.5, 5.5) == ModeHandler.IntroBeat.ISLAND_OBJECTIVE, "beat 2 ISLAND_OBJECTIVE");
        check(CameraCurves.beatAt(6.0, 2.5, 5.5) == ModeHandler.IntroBeat.SPAWN_DESCENT, "beat 3 SPAWN_DESCENT");

        // Catmull-Rom continuity & zero NaN/Infinity
        check(CameraCurves.parseCurve("CATMULL_ROM") == CameraCurves.Curve.CATMULL_ROM, "parse CATMULL_ROM");
        java.util.List<double[]> wp = CameraCurves.autoGenerateIntroPath(
                new double[]{0, 64, 0}, new double[]{20, 64, 0}, new double[]{28, 65, 0});
        check(wp.size() == 4, "autoGenerateIntroPath returns 4 waypoints");
        double[] pStart = CameraCurves.catmullRom(wp, 0.0);
        double[] pEnd = CameraCurves.catmullRom(wp, 1.0);
        check(Math.abs(pStart[0] - wp.get(0)[0]) < 1e-6 && Math.abs(pStart[1] - wp.get(0)[1]) < 1e-6, "catmullRom starts at wp[0]");
        check(Math.abs(pEnd[0] - wp.get(3)[0]) < 1e-6 && Math.abs(pEnd[2] - wp.get(3)[2]) < 1e-6, "catmullRom ends at wp[3]");
        for (int i = 0; i <= 25; i++) {
            double[] pt = CameraCurves.catmullRom(wp, i / 25.0);
            check(Double.isFinite(pt[0]) && Double.isFinite(pt[1]) && Double.isFinite(pt[2]), "catmullRom finite at " + i);
        }
        double[] pNan = CameraCurves.catmullRom(wp, Double.NaN);
        check(Double.isFinite(pNan[0]) && Double.isFinite(pNan[1]) && Double.isFinite(pNan[2]), "catmullRom sanitizes NaN");

        // lookAt exact across all 4 quadrants (yaw in [-180, 180], pitch in [-90, 90])
        float[] qSouth = CameraCurves.lookAt(new double[]{0, 64, 0}, new double[]{0, 64, 10});
        float[] qNorth = CameraCurves.lookAt(new double[]{0, 64, 0}, new double[]{0, 64, -10});
        float[] qEast = CameraCurves.lookAt(new double[]{0, 64, 0}, new double[]{10, 64, 0});
        float[] qWest = CameraCurves.lookAt(new double[]{0, 64, 0}, new double[]{-10, 64, 0});
        check(Math.abs(qSouth[0]) < 0.01f, "lookAt +Z yaw is 0");
        check(Math.abs(Math.abs(qNorth[0]) - 180.0f) < 0.01f, "lookAt -Z yaw is +-180");
        check(Math.abs(qEast[0] + 90.0f) < 0.01f, "lookAt +X yaw is -90");
        check(Math.abs(qWest[0] - 90.0f) < 0.01f, "lookAt -X yaw is +90");
        float[] qDown = CameraCurves.lookAt(new double[]{0, 74, 0}, new double[]{0, 64, 0});
        check(qDown[1] > 80.0f && qDown[1] <= 90.0f, "lookAt down pitch near +90");

        // Mode durations & watchdog
        check(CameraCurves.introDurationForMode("CLASSIC") == 6.5, "CLASSIC intro 6.5s");
        check(CameraCurves.introDurationForMode("BLITZ") == 4.5, "BLITZ intro 4.5s");
        check(CameraCurves.introDurationForMode("FRACTURE") == 5.5, "FRACTURE intro 5.5s");
        check(!CameraCurves.isWatchdogExpired(1000L, 5000L, 6.5), "watchdog not expired at +4s");
        check(CameraCurves.isWatchdogExpired(1000L, 9000L, 6.5), "watchdog expired at +8s (>6.5+1.5)");

        System.out.println("PASS CameraServiceTest " + assertions + " assertions");
    }
}
