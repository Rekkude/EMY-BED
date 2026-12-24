package io.recodex.bedwars.platform;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Pure-Java easing curves, Catmull-Rom spline, lookAt & angle interpolation
 * for ArenaCameraService / cameras.yml. Zero Bukkit linkage (1.8.8-safe, unit-testable).
 */
public final class CameraCurves {
    public static final double WATCHDOG_GRACE_SECONDS = 1.5;

    public enum Curve {
        SMOOTHSTEP,
        CUBIC,
        LINEAR,
        CATMULL_ROM
    }

    private CameraCurves() {}

    public static Curve parseCurve(String raw) {
        if (raw == null) return Curve.SMOOTHSTEP;
        String k = raw.trim().toUpperCase(Locale.ROOT);
        if ("CUBIC".equals(k)) return Curve.CUBIC;
        if ("LINEAR".equals(k)) return Curve.LINEAR;
        if ("CATMULL_ROM".equals(k) || "CATMULL-ROM".equals(k)) return Curve.CATMULL_ROM;
        return Curve.SMOOTHSTEP;
    }

    public static double apply(Curve curve, double t) {
        if (!Double.isFinite(t)) return 0.0;
        double c = Math.max(0.0, Math.min(1.0, t));
        if (curve == Curve.LINEAR) return c;
        if (curve == Curve.CUBIC) return c < 0.5 ? 4.0 * c * c * c : 1.0 - Math.pow(-2.0 * c + 2.0, 3.0) / 2.0;
        return c * c * (3.0 - 2.0 * c); // SMOOTHSTEP / CATMULL_ROM scalar fallback
    }

    /** Catmull-Rom spline interpolation over 3+ 3D waypoints. Zero NaN/Infinity guaranteed. */
    public static double[] catmullRom(List<double[]> points, double t) {
        if (points == null || points.isEmpty()) return new double[]{0.0, 0.0, 0.0};
        if (points.size() == 1) return sanitizePoint(points.get(0));
        double u = Double.isFinite(t) ? Math.max(0.0, Math.min(1.0, t)) : 0.0;
        int n = points.size();
        double scaled = u * (n - 1);
        int i = Math.min((int) Math.floor(scaled), n - 2);
        double lt = scaled - i;
        double[] p0 = sanitizePoint(points.get(Math.max(0, i - 1)));
        double[] p1 = sanitizePoint(points.get(i));
        double[] p2 = sanitizePoint(points.get(i + 1));
        double[] p3 = sanitizePoint(points.get(Math.min(n - 1, i + 2)));
        double[] out = new double[3];
        double lt2 = lt * lt;
        double lt3 = lt2 * lt;
        for (int k = 0; k < 3; k++) {
            double v = 0.5 * ((2.0 * p1[k])
                    + (-p0[k] + p2[k]) * lt
                    + (2.0 * p0[k] - 5.0 * p1[k] + 4.0 * p2[k] - p3[k]) * lt2
                    + (-p0[k] + 3.0 * p1[k] - 3.0 * p2[k] + p3[k]) * lt3);
            out[k] = Double.isFinite(v) ? v : p1[k];
        }
        return out;
    }

    private static double[] sanitizePoint(double[] p) {
        if (p == null || p.length < 3) return new double[]{0.0, 0.0, 0.0};
        return new double[]{
                Double.isFinite(p[0]) ? p[0] : 0.0,
                Double.isFinite(p[1]) ? p[1] : 0.0,
                Double.isFinite(p[2]) ? p[2] : 0.0
        };
    }

    /** Exact Minecraft lookAt angles: yaw in [-180, 180], pitch in [-90, 90]. */
    public static float[] lookAt(double[] from, double[] target) {
        double[] a = sanitizePoint(from);
        double[] b = sanitizePoint(target);
        double dx = b[0] - a[0];
        double dy = b[1] - a[1];
        double dz = b[2] - a[2];
        double horiz = Math.sqrt(dx * dx + dz * dz);
        double yaw = Math.toDegrees(Math.atan2(-dx, dz));
        double pitch = Math.toDegrees(-Math.atan2(dy, Math.max(1e-9, horiz)));
        if (yaw > 180.0) yaw -= 360.0;
        if (yaw < -180.0) yaw += 360.0;
        return new float[]{
                Double.isFinite(yaw) ? (float) yaw : 0.0f,
                clampPitch(Double.isFinite(pitch) ? (float) pitch : 0.0f)
        };
    }

    /** Generates 4 smooth intro waypoints from Mid, team objective, and island spawn. */
    public static List<double[]> autoGenerateIntroPath(double[] mid, double[] objective, double[] spawn) {
        double[] m = sanitizePoint(mid);
        double[] o = sanitizePoint(objective);
        double[] s = sanitizePoint(spawn);
        List<double[]> path = new ArrayList<>(4);
        path.add(new double[]{m[0] + 12.0, m[1] + 14.0, m[2] + 12.0});
        path.add(new double[]{m[0], m[1] + 9.0, m[2]});
        path.add(new double[]{o[0], o[1] + 6.5, o[2]});
        path.add(new double[]{s[0], s[1] + 1.8, s[2]});
        return path;
    }

    /** Recommended intro duration per mode (seconds). */
    public static double introDurationForMode(String mode) {
        if (mode == null) return 6.5;
        String m = mode.trim().toUpperCase(Locale.ROOT);
        if ("BLITZ".equals(m)) return 4.5;
        if ("FRACTURE".equals(m)) return 5.5;
        return 6.5;
    }

    /** Hard watchdog guard: releases session if elapsed exceeds duration + 1.5s. */
    public static boolean isWatchdogExpired(long startedMs, long nowMs, double durationSec) {
        double safeDur = Double.isFinite(durationSec) && durationSec > 0.0 ? durationSec : 0.0;
        long maxMs = (long) Math.ceil((safeDur + WATCHDOG_GRACE_SECONDS) * 1000.0);
        return (nowMs - startedMs) >= maxMs;
    }

    public static float lerpYaw(float fromYaw, float toYaw, double t) {
        if (!Float.isFinite(fromYaw) || !Float.isFinite(toYaw)) return 0.0f;
        double c = Math.max(0.0, Math.min(1.0, Double.isFinite(t) ? t : 0.0));
        double delta = ((toYaw - fromYaw + 540.0) % 360.0) - 180.0;
        double res = (fromYaw + delta * c) % 360.0;
        if (res < 0.0) res += 360.0;
        return (float) res;
    }

    public static float clampPitch(float pitch) {
        if (!Float.isFinite(pitch)) return 0.0f;
        return Math.max(-90.0f, Math.min(90.0f, pitch));
    }

    public static ModeHandler.IntroBeat beatAt(double elapsedSec, double midEnd, double islandEnd) {
        if (elapsedSec < midEnd) return ModeHandler.IntroBeat.MID_OVERVIEW;
        if (elapsedSec < islandEnd) return ModeHandler.IntroBeat.ISLAND_OBJECTIVE;
        return ModeHandler.IntroBeat.SPAWN_DESCENT;
    }
}
