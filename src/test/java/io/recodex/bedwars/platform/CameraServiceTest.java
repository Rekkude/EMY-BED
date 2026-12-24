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

        System.out.println("PASS CameraServiceTest " + assertions + " assertions");
    }
}
