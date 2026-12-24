package io.recodex.bedwars.platform.shop;

/**
 * Dual-version PvP knockback policy (1.8.8 and 1.21.4+ parity, MIT Clean-Room).
 * Pure Java so it can be unit-tested independently without Bukkit linkage.
 */
public final class PvpKnockbackPolicy {
    public static final class Profile {
        public final String name;
        public final double horizontal;
        public final double vertical;
        public final double verticalLimit;
        public final double extraHorizontal;
        public final double extraVertical;
        public final double friction;
        public final int noDamageTicks;
        public final double attackSpeed;

        public Profile(String name, double horizontal, double vertical, double verticalLimit,
                       double extraHorizontal, double extraVertical, double friction,
                       int noDamageTicks, double attackSpeed) {
            this.name = name;
            this.horizontal = horizontal;
            this.vertical = vertical;
            this.verticalLimit = verticalLimit;
            this.extraHorizontal = extraHorizontal;
            this.extraVertical = extraVertical;
            this.friction = Math.max(0.5, friction);
            this.noDamageTicks = Math.max(0, noDamageTicks);
            this.attackSpeed = Math.max(1.0, attackSpeed);
        }
    }

    public static final Profile BEDWARS_CLASSIC = new Profile(
            "bedwars_classic", 0.31, 0.29, 0.36, 0.14, 0.04, 2.0, 10, 1024.0);
    public static final Profile HY_SMOOTH = new Profile(
            "hy_smooth", 0.29, 0.28, 0.35, 0.12, 0.03, 2.1, 10, 1024.0);
    public static final Profile VANILLA = new Profile(
            "vanilla", 0.40, 0.40, 0.40, 0.50, 0.10, 2.0, 20, 4.0);

    public static Profile preset(String raw) {
        if (raw == null) return BEDWARS_CLASSIC;
        String k = raw.trim().toLowerCase();
        if ("hy_smooth".equals(k)) return HY_SMOOTH;
        if ("vanilla".equals(k)) return VANILLA;
        return BEDWARS_CLASSIC;
    }

    public static boolean isValidPreset(String raw) {
        if (raw == null) return false;
        String k = raw.trim().toLowerCase();
        return "bedwars_classic".equals(k) || "hy_smooth".equals(k) || "vanilla".equals(k);
    }

    public static double[] computeVelocity(double dirX, double dirZ,
                                           double curX, double curY, double curZ,
                                           boolean sprinting, Profile p) {
        if (p == null) p = BEDWARS_CLASSIC;
        double mag = Math.sqrt(dirX * dirX + dirZ * dirZ);
        double nx = mag > 1e-6 ? dirX / mag : 0.0;
        double nz = mag > 1e-6 ? dirZ / mag : 0.0;
        double vx = (curX / p.friction) + nx * p.horizontal;
        double vz = (curZ / p.friction) + nz * p.horizontal;
        double vy = (curY / p.friction) + p.vertical;
        if (sprinting) {
            vx += nx * p.extraHorizontal;
            vz += nz * p.extraHorizontal;
            vy += p.extraVertical;
        }
        if (vy > p.verticalLimit) vy = p.verticalLimit;
        if (!Double.isFinite(vx)) vx = 0.0;
        if (!Double.isFinite(vy)) vy = 0.0;
        if (!Double.isFinite(vz)) vz = 0.0;
        return new double[]{vx, vy, vz};
    }

    private PvpKnockbackPolicy() {}
}
