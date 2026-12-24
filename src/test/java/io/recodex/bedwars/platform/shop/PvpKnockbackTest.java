package io.recodex.bedwars.platform.shop;

public final class PvpKnockbackTest {
    private static int assertions = 0;

    private static void check(boolean cond, String msg) {
        if (!cond) throw new AssertionError("FAIL: " + msg);
        assertions++;
    }

    public static void main(String[] args) {
        PvpKnockbackPolicy.Profile classic = PvpKnockbackPolicy.preset("bedwars_classic");
        PvpKnockbackPolicy.Profile hy = PvpKnockbackPolicy.preset("hy_smooth");
        PvpKnockbackPolicy.Profile van = PvpKnockbackPolicy.preset("vanilla");
        check("bedwars_classic".equals(classic.name) && classic.attackSpeed >= 16.0, "bedwars_classic preset loaded with high attack speed");
        check(classic.horizontal >= 0.30 && classic.horizontal <= 0.33, "bedwars_classic horizontal tuned smooth (0.30-0.33)");
        check(classic.vertical >= 0.28 && classic.vertical <= 0.31 && classic.verticalLimit <= 0.36, "bedwars_classic vertical tuned smooth");
        check(classic.extraHorizontal >= 0.12 && classic.extraHorizontal <= 0.16, "bedwars_classic sprint extra tuned smooth");
        check("hy_smooth".equals(hy.name) && hy.friction == 2.1, "hy_smooth preset loaded");
        check("vanilla".equals(van.name) && van.noDamageTicks == 20, "vanilla preset loaded");
        check(PvpKnockbackPolicy.isValidPreset("bedwars_classic") && !PvpKnockbackPolicy.isValidPreset("unknown"), "preset validation works");

        double[] base = PvpKnockbackPolicy.computeVelocity(1.0, 0.0, 0.0, 0.0, 0.0, false, classic);
        double[] sprint = PvpKnockbackPolicy.computeVelocity(1.0, 0.0, 0.0, 0.0, 0.0, true, classic);
        check(sprint[0] > base[0], "sprint adds extra horizontal knockback");
        check(sprint[1] <= classic.verticalLimit, "vertical velocity capped at vertical-limit");

        double[] zeroDir = PvpKnockbackPolicy.computeVelocity(0.0, 0.0, Double.NaN, 10.0, Double.POSITIVE_INFINITY, true, classic);
        check(Double.isFinite(zeroDir[0]) && Double.isFinite(zeroDir[1]) && Double.isFinite(zeroDir[2]), "NaN/Infinity inputs sanitized");
        check(zeroDir[1] <= classic.verticalLimit, "extreme vertical velocity capped");

        System.out.println("PASS PvpKnockbackTest " + assertions + " assertions");
    }
}
