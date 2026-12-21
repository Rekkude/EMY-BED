package io.recodex.bedwars.platform.lens;

/**
 * Immutable camera waypoint for EMY Lens Engine (MIT-clean).
 * Zero Bukkit dependency; usable for Studio arena inspection and intros.
 */
public final class CameraPoint {
    public final double x;
    public final double y;
    public final double z;
    public final float yaw;
    public final float pitch;
    public final int durationTicks;

    public CameraPoint(double x, double y, double z, float yaw, float pitch, int durationTicks) {
        if (!Double.isFinite(x) || !Double.isFinite(y) || !Double.isFinite(z)) {
            throw new IllegalArgumentException("Coordenadas no finitas en CameraPoint");
        }
        if (!Float.isFinite(yaw) || !Float.isFinite(pitch)) {
            throw new IllegalArgumentException("Angulos no finitos en CameraPoint");
        }
        if (durationTicks < 0 || durationTicks > 600) {
            throw new IllegalArgumentException("durationTicks fuera de rango (0-600)");
        }
        this.x = x;
        this.y = y;
        this.z = z;
        this.yaw = yaw;
        this.pitch = Math.max(-90.0f, Math.min(90.0f, pitch));
        this.durationTicks = durationTicks;
    }

    /** Linear interpolation between this point and {@code next} with smoothstep easing. */
    public CameraPoint interpolate(CameraPoint next, double rawT) {
        double t = Math.max(0.0, Math.min(1.0, rawT));
        double smooth = t * t * (3.0 - 2.0 * t); // smoothstep
        double ix = x + (next.x - x) * smooth;
        double iy = y + (next.y - y) * smooth;
        double iz = z + (next.z - z) * smooth;
        float dyaw = wrapDegrees(next.yaw - yaw);
        float iyaw = yaw + (float) (dyaw * smooth);
        float ipitch = pitch + (float) ((next.pitch - pitch) * smooth);
        return new CameraPoint(ix, iy, iz, iyaw, ipitch, 0);
    }

    private static float wrapDegrees(float deg) {
        float d = deg % 360.0f;
        if (d >= 180.0f) d -= 360.0f;
        if (d < -180.0f) d += 360.0f;
        return d;
    }
}
