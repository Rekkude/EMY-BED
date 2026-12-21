package io.recodex.bedwars.platform.studio;

import java.util.Objects;

/**
 * Bounded cuboid region selection (pos1/pos2) for capturing islands
 * and running dry-run previews inside Arena Studio Interactive.
 */
public final class RegionSelection {
    public static final long MAX_VOLUME = 65_536L;

    private final Vec3i pos1;
    private final Vec3i pos2;

    public RegionSelection(Vec3i pos1, Vec3i pos2) {
        this.pos1 = pos1;
        this.pos2 = pos2;
    }

    public Vec3i pos1() { return pos1; }
    public Vec3i pos2() { return pos2; }

    public RegionSelection withPos1(Vec3i p) {
        return new RegionSelection(Objects.requireNonNull(p, "pos1"), pos2);
    }

    public RegionSelection withPos2(Vec3i p) {
        return new RegionSelection(pos1, Objects.requireNonNull(p, "pos2"));
    }

    public boolean complete() {
        return pos1 != null && pos2 != null;
    }

    public Vec3i min() {
        if (!complete()) throw new IllegalStateException("Seleccion incompleta");
        return new Vec3i(
                Math.min(pos1.x, pos2.x),
                Math.min(pos1.y, pos2.y),
                Math.min(pos1.z, pos2.z));
    }

    public Vec3i max() {
        if (!complete()) throw new IllegalStateException("Seleccion incompleta");
        return new Vec3i(
                Math.max(pos1.x, pos2.x),
                Math.max(pos1.y, pos2.y),
                Math.max(pos1.z, pos2.z));
    }

    public long volume() {
        if (!complete()) return 0L;
        long dx = (long) max().x - (long) min().x + 1L;
        long dy = (long) max().y - (long) min().y + 1L;
        long dz = (long) max().z - (long) min().z + 1L;
        if (dx <= 0 || dy <= 0 || dz <= 0) return Long.MAX_VALUE;
        if (dx > Long.MAX_VALUE / dy) return Long.MAX_VALUE;
        long xy = dx * dy;
        if (xy > Long.MAX_VALUE / dz) return Long.MAX_VALUE;
        return xy * dz;
    }

    public boolean withinLimit() {
        return complete() && volume() <= MAX_VOLUME;
    }

    public boolean contains(Vec3i p) {
        if (!complete() || p == null) return false;
        Vec3i lo = min(), hi = max();
        return p.x >= lo.x && p.x <= hi.x
                && p.y >= lo.y && p.y <= hi.y
                && p.z >= lo.z && p.z <= hi.z;
    }

    public String describe() {
        if (!complete()) {
            return "pos1=" + (pos1 == null ? "-" : pos1) + " pos2=" + (pos2 == null ? "-" : pos2);
        }
        return min() + " -> " + max() + " (" + volume() + " bloques)";
    }
}
