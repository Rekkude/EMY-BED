package io.recodex.bedwars.platform;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Pure-Java 3-shot cinematic intro camera and unified FALLOUT presentation for rx_fallout_4t.
 * Total duration: 96 ticks (~4.8s). Smoothstep easing + shortest-angle yaw wrap (no 359->1 jumps or NaN).
 * Dual 1.8.8 / 1.21.4 / 26.x / Bedrock safe symbols only (★, ◆, •, |).
 * Zero Bukkit dependencies for deterministic unit testing.
 */
public final class FalloutIntroCamera {
    public static final int TOTAL_TICKS = 96;
    public static final int SHOT1_END = 32; // 0..32 (1.6s) — Crater & brutalist Reactor
    public static final int SHOT2_END = 64; // 32..64 (1.6s) — Adjacent Red Rocket & 14-block gap
    public static final int SHOT3_END = 96; // 64..96 (1.6s) — Own Vault-Tec base (15x15 door & stalls)
    public static final int BEDROCK_TICK_STEP = 2;

    public static final String HERO_TITLE = "\u00a7e\u00a7lFALLOUT";
    public static final String CHAT_HEADER = "\u00a7e\u00a7l\u2605 FALLOUT \u00a78\u2022 \u00a7aRefugio 77";
    public static final String BOSSBAR_PREFIX = "\u00a7e\u00a7lFALLOUT \u00a78\u2022 \u00a7aRefugio 77 \u00a77| ";

    public static final class CameraFrame {
        public final double x;
        public final double y;
        public final double z;
        public final float yaw;
        public final float pitch;
        public final int shot; // 1..3

        public CameraFrame(double x, double y, double z, float yaw, float pitch, int shot) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.yaw = yaw;
            this.pitch = pitch;
            this.shot = shot;
        }
    }

    private final Set<UUID> activeViewers = new HashSet<>();

    public static boolean isFalloutArena(String arenaId) {
        return VaultTecPrelobbyBuilder.isFalloutArena(arenaId);
    }

    public static boolean isFalloutArena(String arenaId, String worldName) {
        return VaultTecPrelobbyBuilder.isFalloutArena(arenaId) || VaultTecPrelobbyBuilder.isFalloutArena(worldName);
    }

    /**
     * Guard for the 96-tick intro task. Allows /bed start & TEST (initialState=WAITING/COUNTDOWN)
     * to play the full cinematic before finish.run() calls startTest(a), while still aborting
     * cleanly on FINISHED, unloaded world, or tick >= TOTAL_TICKS.
     */
    public static boolean shouldAbortIntro(int tick, boolean worldLoaded,
                                           io.recodex.bedwars.core.Match.State currentState,
                                           io.recodex.bedwars.core.Match.State initialState) {
        if (tick >= TOTAL_TICKS || !worldLoaded || currentState == null) return true;
        if (currentState == io.recodex.bedwars.core.Match.State.FINISHED) return true;
        return currentState != initialState && currentState != io.recodex.bedwars.core.Match.State.LIVE;
    }

    public static String modeLabel(String modeName) {
        if (modeName == null) return "Equipos";
        String m = modeName.toUpperCase();
        if (m.contains("BLITZ")) return "Blitz";
        if (m.contains("FRACTURE")) return "Fracture";
        return "Equipos";
    }

    public static String shot1Subtitle(String modeName) {
        String m = modeName == null ? "CLASSIC" : modeName.toUpperCase();
        if (m.contains("FRACTURE")) return "\u00a7a\u25c6 Refugio 77 \u00a77\u2022 \u00a7dFracture";
        if (m.contains("BLITZ")) return "\u00a7a\u25c6 Refugio 77 \u00a77\u2022 \u00a76Blitz";
        return "\u00a7a\u25c6 Refugio 77 \u00a77\u2022 \u00a7bEquipos";
    }

    public static String shot2Subtitle(String modeName) {
        String m = modeName == null ? "CLASSIC" : modeName.toUpperCase();
        if (m.contains("BLITZ")) {
            return "\u00a76Cama de 3 cargas \u00a77\u2022 \u00a7eOro y La Banca \u00a77\u2022 \u00a7aEl Millonario";
        }
        if (m.contains("FRACTURE")) {
            return "\u00a7dIslas inestables \u00a77\u2022 \u00a7aRadiaci\u00f3n activa \u00a77\u2022 \u00a7fSobrevive";
        }
        return "\u00a7fProtege tu cama \u00a77\u2022 \u00a7eMejora tu equipo \u00a77\u2022 \u00a7c\u00daltimo en pie";
    }

    public static String shot3ActionBar(String teamColorLabel) {
        String t = (teamColorLabel == null || teamColorLabel.isEmpty()) ? "Equipo" : teamColorLabel;
        return "\u00a7e\u25c6 Entrando al Refugio... \u00a77(Equipo " + t + ")";
    }

    public static String chatHeader(String modeName) {
        return CHAT_HEADER + " \u00a77(" + modeLabel(modeName) + ")";
    }

    /**
     * Replaces any leading CLÁSICO / FRACTURE / BLITZ / EMY BossBar prefix with the unified
     * FALLOUT • Refugio 77 | prefix while keeping the dynamic tail intact.
     */
    public static String formatBossBar(String raw) {
        if (raw == null || raw.isEmpty()) {
            return BOSSBAR_PREFIX + "\u00a7fRefugio activo";
        }
        if (raw.contains("FALLOUT")) return raw;
        String stripped = raw.replaceAll("(?i)^(\u00a7[0-9a-fk-or])*\\s*(CL[\u00c1A]SICO|CLASSIC|FRACTURE|BLITZ|EMY)\\s*(\u00a7[0-9a-fk-or])*\\s*[\u2022\u00b7|\\-]\\s*(\u00a7[0-9a-fk-or])*\\s*", "");
        if (stripped.equals(raw)) {
            return BOSSBAR_PREFIX + raw;
        }
        return BOSSBAR_PREFIX + "\u00a7f" + stripped;
    }

    public static double smoothstep(double t) {
        double c = Math.max(0.0, Math.min(1.0, t));
        return c * c * (3.0 - 2.0 * c);
    }

    private static double lerp(double a, double b, double t) {
        return a + (b - a) * Math.max(0.0, Math.min(1.0, t));
    }

    /** Shortest signed angle delta in [-180, 180) so yaw wraps cleanly (359 -> 1 = +2). */
    public static float shortestAngleDelta(float current, float target) {
        double diff = ((double) target - (double) current + 540.0) % 360.0;
        if (diff < 0.0) diff += 360.0;
        diff -= 180.0;
        if (!Double.isFinite(diff)) return 0.0f;
        return (float) diff;
    }

    public static float lerpAngle(float current, float target, double t) {
        return current + (float) (shortestAngleDelta(current, target) * Math.max(0.0, Math.min(1.0, t)));
    }

    /** Rotates a local (x, z) point around origin (0, 0) for Cardinal Team 0..3 (matching FalloutMapBuilder). */
    public static double[] rotateForTeam(double x, double z, int teamIndex) {
        switch (Math.floorMod(teamIndex, 4)) {
            case 0:  return new double[]{x, z};     // Red / North (0, -68, faces +Z)
            case 1:  return new double[]{-x, -z};   // Blue / South (0, +68, faces -Z)
            case 2:  return new double[]{z, -x};    // Green / West (-68, 0, faces +X)
            default: return new double[]{-z, x};    // Yellow / East (+68, 0, faces -X)
        }
    }

    public static int teamIndexFromBase(double baseX, double baseZ) {
        if (Math.abs(baseZ) >= Math.abs(baseX)) {
            return baseZ < 0 ? 0 : 1; // North=Red(0), South=Blue(1)
        }
        return baseX < 0 ? 2 : 3; // West=Green(2), East=Yellow(3)
    }

    public static CameraFrame lookAt(double x, double y, double z,
                                     double tx, double ty, double tz, int shot) {
        double dx = tx - x;
        double dy = ty - y;
        double dz = tz - z;
        double horiz = Math.sqrt(dx * dx + dz * dz);
        float yaw = horiz < 1e-6 ? 0.0f : (float) Math.toDegrees(Math.atan2(-dx, dz));
        float pitch = (horiz < 1e-6 && Math.abs(dy) < 1e-6) ? 0.0f : (float) Math.toDegrees(-Math.atan2(dy, horiz));
        if (!Float.isFinite(yaw)) yaw = 0.0f;
        if (!Float.isFinite(pitch)) pitch = 0.0f;
        return new CameraFrame(x, y, z, yaw, pitch, shot);
    }

    /** Computes exact 96-tick camera frame using smoothstep & shortest-angle yaw wrap for a team (0..3). */
    public static CameraFrame frameAtTeam(int tick, int teamIndex) {
        int t = Math.max(0, Math.min(TOTAL_TICKS, tick));
        if (t < SHOT1_END) {
            double u = smoothstep((double) t / (double) SHOT1_END);
            double x = lerp(-36.5, -16.5, u);
            double y = lerp(96.0, 91.0, u);
            double z = lerp(-34.5, -36.5, u);
            double ty = lerp(75.0, 77.0, u);
            return lookAt(x, y, z, 0.5, ty, 0.5, 1);
        }
        if (t < SHOT2_END) {
            double u = smoothstep((double) (t - SHOT1_END) / (double) (SHOT2_END - SHOT1_END));
            double lx = lerp(-24.5, -29.5, u);
            double ly = lerp(88.0, 82.0, u);
            double lz = lerp(-66.5, -60.5, u);
            double[] cam = rotateForTeam(lx, lz, teamIndex);
            double[] tgt = rotateForTeam(-48.0, -48.0, teamIndex);
            return lookAt(cam[0], ly, cam[1], tgt[0], 75.0, tgt[1], 2);
        }
        double u = smoothstep((double) (t - SHOT2_END) / (double) (SHOT3_END - SHOT2_END));
        double lx = lerp(-11.5, 0.5, u);
        double ly = lerp(85.0, 76.5, u);
        double lz = lerp(-39.5, -49.5, u);
        double[] cam = rotateForTeam(lx, lz, teamIndex);
        double[] tgt = rotateForTeam(0.5, -70.0, teamIndex);
        return lookAt(cam[0], ly, cam[1], tgt[0], 78.0, tgt[1], 3);
    }

    /** Convenience overload deriving Cardinal team index from spawn (baseX, baseZ). */
    public static CameraFrame frameAt(int tick, double baseX, double baseY, double baseZ) {
        return frameAtTeam(tick, teamIndexFromBase(baseX, baseZ));
    }

    public void startViewer(UUID id) {
        if (id != null) activeViewers.add(id);
    }

    public boolean isViewing(UUID id) {
        return id != null && activeViewers.contains(id);
    }

    public void clearViewer(UUID id) {
        if (id != null) activeViewers.remove(id);
    }

    public void clearAll() {
        activeViewers.clear();
    }
}
