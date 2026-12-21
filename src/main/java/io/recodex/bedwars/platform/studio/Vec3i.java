package io.recodex.bedwars.platform.studio;

/**
 * Immutable 3D integer coordinate used by Arena Studio 2.0 templates,
 * transforms, validation, and dry-run previews. Zero Bukkit dependency.
 */
public final class Vec3i {
    public static final Vec3i ZERO = new Vec3i(0, 0, 0);

    public final int x;
    public final int y;
    public final int z;

    public Vec3i(int x, int y, int z) {
        this.x = x;
        this.y = y;
        this.z = z;
    }

    public Vec3i add(Vec3i other) {
        return new Vec3i(x + other.x, y + other.y, z + other.z);
    }

    public Vec3i subtract(Vec3i other) {
        return new Vec3i(x - other.x, y - other.y, z - other.z);
    }

    /** Rotate around the Y axis in 90-degree clockwise steps. */
    public Vec3i rotateY(int quarterTurns) {
        int q = ((quarterTurns % 4) + 4) % 4;
        switch (q) {
            case 1: return new Vec3i(-z, y, x);
            case 2: return new Vec3i(-x, y, -z);
            case 3: return new Vec3i(z, y, -x);
            default: return this;
        }
    }

    public Vec3i mirrorX() {
        return new Vec3i(-x, y, z);
    }

    public Vec3i mirrorZ() {
        return new Vec3i(x, y, -z);
    }

    public long distanceSquared(Vec3i other) {
        long dx = (long) x - other.x;
        long dy = (long) y - other.y;
        long dz = (long) z - other.z;
        return dx * dx + dy * dy + dz * dz;
    }

    public double horizontalDistance(Vec3i other) {
        long dx = (long) x - other.x;
        long dz = (long) z - other.z;
        return Math.sqrt(dx * dx + dz * dz);
    }

    @Override
    public boolean equals(Object o) {
        if (this == o) return true;
        if (!(o instanceof Vec3i)) return false;
        Vec3i v = (Vec3i) o;
        return x == v.x && y == v.y && z == v.z;
    }

    @Override
    public int hashCode() {
        return ((x * 31) + y) * 31 + z;
    }

    @Override
    public String toString() {
        return x + "," + y + "," + z;
    }
}
