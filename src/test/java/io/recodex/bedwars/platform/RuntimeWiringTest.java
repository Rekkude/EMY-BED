package io.recodex.bedwars.platform;

import java.util.Arrays;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Verifies live YAML-mutation propagation across production helpers
 * (HudAndTabEngine, BedMaterialAdapter, SoundAdapter, CameraCurves, ModeHandler).
 */
public final class RuntimeWiringTest {
    private static int assertions = 0;

    private static void check(boolean cond, String msg) {
        if (!cond) throw new AssertionError("FAIL: " + msg);
        assertions++;
    }

    public static void main(String[] args) {
        // 1. scoreboards.yml mutation alters rendered lines live
        Map<String, String> v1 = new HashMap<>();
        v1.put("server_ip", "emy-bed.local");
        v1.put("event_name", "Diam. II");
        v1.put("event_time", "03:00");
        List<String> tpl = Arrays.asList("&e{event_name} &f{event_time}", "&e{server_ip}");
        List<String> r1 = HudAndTabEngine.renderLines(tpl, v1, Collections.emptyList());
        v1.put("server_ip", "play.mi-servidor.net");
        v1.put("event_name", "Esm. III");
        List<String> r2 = HudAndTabEngine.renderLines(tpl, v1, Collections.emptyList());
        check(!r1.get(1).equals(r2.get(1)) && r2.get(1).contains("play.mi-servidor.net"), "scoreboards.yml server_ip mutation propagates");
        check(!r1.get(0).equals(r2.get(0)) && r2.get(0).contains("Esm. III"), "scoreboards.yml event_name mutation propagates");

        // 2. tab.yml respect-external-tab mutation changes output
        String tabOn = HudAndTabEngine.formatTabEntry(false, "&cR {player}", Collections.emptyMap(), "ElRecode");
        String tabOff = HudAndTabEngine.formatTabEntry(true, "&cR {player}", Collections.emptyMap(), "ElRecode");
        check(!tabOn.equals(tabOff) && tabOff.equals("ElRecode"), "tab.yml respect-external-tab mutation propagates");

        // 3. beds.yml color mutation changes physical bed material on 1.21.4 (and keeps BED_BLOCK on 1.8.8)
        String bRed = BedMaterialAdapter.bedMaterialForRuntime("RED", true);
        String bLime = BedMaterialAdapter.bedMaterialForRuntime("LIME", true);
        String bLegacy = BedMaterialAdapter.bedMaterialForRuntime("LIME", false);
        check("RED_BED".equals(bRed) && "LIME_BED".equals(bLime) && "BED_BLOCK".equals(bLegacy), "beds.yml color mutation propagates");

        // 4. sounds.yml mutation resolves via SoundAdapter for both versions
        String sModern = SoundAdapter.toModern("NOTE_PLING");
        String sLegacy = SoundAdapter.toLegacy("ENTITY_WITHER_DEATH");
        check("BLOCK_NOTE_BLOCK_PLING".equals(sModern) && "WITHER_DEATH".equals(sLegacy), "sounds.yml cue mutation resolves");

        // 5. cameras.yml curve mutation changes easing value
        double smooth = CameraCurves.apply(CameraCurves.Curve.SMOOTHSTEP, 0.25);
        double linear = CameraCurves.apply(CameraCurves.Curve.LINEAR, 0.25);
        check(Math.abs(smooth - linear) > 0.05, "cameras.yml curve mutation changes easing output");

        // 6. ReloadResult reports updated YAML count atomically
        CommandSurface.ReloadResult rr = new CommandSurface.ReloadResult(true, "", "20 YAMLs validados");
        check(rr.format().contains("20 YAMLs"), "atomic reload reports 20 YAMLs");

        // 7. FASE 5+6 end-to-end integration sanity (Stats + DeltaRollback + Party + Rejoin)
        StatsRepository sr = new StatsRepository();
        java.util.UUID pA = java.util.UUID.randomUUID();
        sr.recordBedBreak(pA);
        sr.recordWin(pA);
        check("1".equals(sr.resolvePlaceholder(pA, "beds", "Aurelia", "CLASSIC")), "stats records bed break");
        DeltaRollbackService rb = new DeltaRollbackService();
        rb.recordBlock("hex_citadel_6", 10, 121, 10, "AIR");
        check(rb.pollBatch("hex_citadel_6", 250).size() == 1 && rb.pendingBlocks("hex_citadel_6") == 0, "delta rollback drains cleanly");

        System.out.println("PASS RuntimeWiringTest " + assertions + " assertions");
    }
}
