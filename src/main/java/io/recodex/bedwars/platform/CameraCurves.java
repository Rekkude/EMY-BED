package io.recodex.bedwars.platform;

import java.util.Locale;

/**
 * Pure-Java easing curves & angle interpolation for ArenaCameraService / cameras.yml.
 * Zero Bukkit linkage (1.8.8-safe, unit-testable).
 */
public final class CameraCurves {
    public enum Curve {
        SMOOTHSTEP,
        CUBIC,
        LINEAR
    }

    private CameraCurves() {}

    public static Curve parseCurve(String raw) {
        if (raw == null) return Curve.SMOOTHSTEP;
        String k = raw.trim().toUpperCase(Locale.ROOT);
        if ("CUBIC".equals(k)) return Curve.CUBIC;
        if ("LINEAR".equals(k)) return Curve.LINEAR;
        return Curve.SMOOTHSTEP;
    }

    public static double apply(Curve curve, double t) {
        if (!Double.isFinite(t)) return 0.0;
        double c = Math.max(0.0, Math.min(1.0, t));
        if (curve == Curve.LINEAR) return c;
        if (curve == Curve.CUBIC) return c < 0.5 ? 4.0 * c * c * c : 1.0 - Math.pow(-2.0 * c + 2.0, 3.0) / 2.0;
        return c * c * (3.0 - 2.0 * c); // SMOOTHSTEP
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
