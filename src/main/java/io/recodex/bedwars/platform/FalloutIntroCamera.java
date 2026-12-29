package io.recodex.bedwars.platform;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;

/**
 * Pure-Java 3-shot cinematic intro camera and hero presentation for rx_fallout_4t ("Refugio 77").
 * Total duration: 90 ticks (4.5s). Dual 1.8.8 / 1.21.4 / 26.x / Bedrock safe.
 * Zero Bukkit dependencies for deterministic unit testing.
 */
public final class FalloutIntroCamera {
    public static final int TOTAL_TICKS = 90;
    public static final int SHOT1_END = 32; // 0..32 (1.6s) — The Crater
    public static final int SHOT2_END = 60; // 32..60 (1.4s) — Red Rocket & broken bridges
    public static final int SHOT3_END = 90; // 60..90 (1.5s) — Own Vault-Tec base

    public static final String HERO_TITLE = "\u00a7e\u00a7lFALLOUT";
    public static final String CHAT_HEADER = "\u00a7e\u00a7l\u2605 FALLOUT \u00a78\u2022 \u00a7aRefugio 77";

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

    public static String modeLabel(String modeName) {
        if (modeName == null) return "Cl\u00e1sico";
        String m = modeName.toUpperCase();
        if (m.contains("BLITZ")) return "Blitz";
        if (m.contains("FRACTURE")) return "Fracture";
        return "Cl\u00e1sico";
    }

    public static String shot1Subtitle(String modeName) {
        return "\u00a7a\u25c6 Refugio 77 \u00a77\u2022 \u00a7b" + modeLabel(modeName);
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

    private static double lerp(double a, double b, double t) {
        return a + (b - a) * Math.max(0.0, Math.min(1.0, t));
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

    /** Computes exact camera frame at tick [0..90] for a given team base spawn (baseX, baseY, baseZ). */
    public static CameraFrame frameAt(int tick, double baseX, double baseY, double baseZ) {
        int t = Math.max(0, Math.min(TOTAL_TICKS, tick));
        if (t < SHOT1_END) {
            double u = (double) t / Math.max(1, SHOT1_END);
            double x = lerp(-32.0, -20.0, u);
            double y = lerp(92.0, 86.0, u);
            double z = lerp(-32.0, -30.0, u);
            return lookAt(x, y, z, 0.5, 74.0, 0.5, 1);
        }
        if (t < SHOT2_END) {
            double u = (double) (t - SHOT1_END) / Math.max(1, SHOT2_END - SHOT1_END);
            double x = lerp(24.0, 32.0, u);
            double y = lerp(80.0, 77.0, u);
            double z = lerp(-24.0, -30.0, u);
            return lookAt(x, y, z, 40.5, 73.0, -39.5, 2);
        }
        // Shot 3: dynamic per-team approach toward own 15x15 Vault-Tec gear door & bed
        double u = (double) (t - SHOT2_END) / Math.max(1, SHOT3_END - SHOT2_END);
        double vx = 0.5 - baseX;
        double vz = 0.5 - baseZ;
        double len = Math.sqrt(vx * vx + vz * vz);
        double nx = len < 1e-6 ? 1.0 : vx / len;
        double nz = len < 1e-6 ? 0.0 : vz / len;
        double dist = lerp(20.0, 11.0, u);
        double camX = baseX + nx * dist;
        double camZ = baseZ + nz * dist;
        double camY = lerp(82.0, 76.0, u);
        return lookAt(camX, camY, camZ, baseX, baseY + 4.0, baseZ, 3);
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
