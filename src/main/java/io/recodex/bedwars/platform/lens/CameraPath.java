package io.recodex.bedwars.platform.lens;

import java.util.*;

/**
 * Validated, bounded camera path for EMY Lens Engine arena inspection tours.
 */
public final class CameraPath {
    public static final int MAX_WAYPOINTS = 32;

    private final String id;
    private final List<CameraPoint> points;
    private final int totalTicks;

    public CameraPath(String id, List<CameraPoint> points) {
        if (id == null || !id.matches("[a-z0-9][a-z0-9_-]{0,31}")) {
            throw new IllegalArgumentException("Path ID invalido: " + id);
        }
        if (points == null || points.size() < 2 || points.size() > MAX_WAYPOINTS) {
            throw new IllegalArgumentException("CameraPath requiere entre 2 y " + MAX_WAYPOINTS + " puntos");
        }
        this.id = id;
        this.points = Collections.unmodifiableList(new ArrayList<>(points));
        int sum = 0;
        for (int i = 0; i < points.size() - 1; i++) {
            sum += Math.max(1, points.get(i).durationTicks);
        }
        this.totalTicks = sum;
    }

    public String id() { return id; }
    public List<CameraPoint> points() { return points; }
    public int totalTicks() { return totalTicks; }

    public CameraPoint sampleAt(int tick) {
        if (tick <= 0) return points.get(0);
        if (tick >= totalTicks) return points.get(points.size() - 1);
        int elapsed = 0;
        for (int i = 0; i < points.size() - 1; i++) {
            CameraPoint a = points.get(i);
            CameraPoint b = points.get(i + 1);
            int seg = Math.max(1, a.durationTicks);
            if (tick < elapsed + seg) {
                double t = (double) (tick - elapsed) / seg;
                return a.interpolate(b, t);
            }
            elapsed += seg;
        }
        return points.get(points.size() - 1);
    }

    /** Build a default circular inspection orbit around a central relay point. */
    public static CameraPath arenaOrbit(String id, double cx, double cy, double cz, double radius, int segmentTicks) {
        List<CameraPoint> pts = new ArrayList<>(5);
        for (int i = 0; i <= 4; i++) {
            double angle = (Math.PI / 2.0) * i;
            double x = cx + Math.cos(angle) * radius;
            double z = cz + Math.sin(angle) * radius;
            float yaw = (float) Math.toDegrees(Math.atan2(cz - z, cx - x)) - 90.0f;
            pts.add(new CameraPoint(x, cy, z, yaw, 25.0f, segmentTicks));
        }
        return new CameraPath(id, pts);
    }
}
