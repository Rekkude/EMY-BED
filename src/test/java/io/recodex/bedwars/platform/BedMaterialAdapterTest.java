package io.recodex.bedwars.platform;

public final class BedMaterialAdapterTest {
    private static int assertions = 0;

    private static void check(boolean cond, String msg) {
        if (!cond) throw new AssertionError("FAIL: " + msg);
        assertions++;
    }

    public static void main(String[] args) {
        check("RED".equals(BedMaterialAdapter.normalizeColor("red")), "lowercase red");
        check("LIGHT_BLUE".equals(BedMaterialAdapter.normalizeColor("AQUA")), "AQUA maps to LIGHT_BLUE");
        check("BLUE".equals(BedMaterialAdapter.normalizeColor("BLUE_BED")), "strips _BED suffix");
        check("RED".equals(BedMaterialAdapter.normalizeColor(null)), "null defaults to RED");
        check("RED".equals(BedMaterialAdapter.normalizeColor("INVALID_COLOR")), "unknown defaults to RED");

        check("LIME_BED".equals(BedMaterialAdapter.bedMaterialForRuntime("LIME", true)), "1.21.4 uses LIME_BED");
        check("BED_BLOCK".equals(BedMaterialAdapter.bedMaterialForRuntime("LIME", false)), "1.8.8 uses BED_BLOCK");
        check("CYAN_BED".equals(BedMaterialAdapter.modernBedMaterial("cyan")), "cyan -> CYAN_BED");

        check(BedMaterialAdapter.legacyWoolData("RED") == (byte) 14, "red wool data 14");
        check(BedMaterialAdapter.legacyWoolData("BLUE") == (byte) 11, "blue wool data 11");
        check(BedMaterialAdapter.legacyWoolData("WHITE") == (byte) 0, "white wool data 0");
        check("RED".equals(BedMaterialAdapter.defaultColorForTeam(0)), "team 0 defaults RED");
        check("BLUE".equals(BedMaterialAdapter.defaultColorForTeam(1)), "team 1 defaults BLUE");

        System.out.println("PASS BedMaterialAdapterTest " + assertions + " assertions");
    }
}
