package io.recodex.bedwars.platform;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Pure-Java builder for the exclusive Vault-Tec Control Chamber prelobby of rx_fallout_4t.
 * Floats at (0, 106, 0) — 18 blocks of clear sky above the Atomic Reactor peak (Y=88).
 * 17x17 chamfered industrial Vault-Tec bunker (dx, dz in [-8..+8]), dy in [-2..+7],
 * with massive dark corner pillars, blue/white/yellow fascia, yellow roof crests,
 * circular clear-glass observation floor with open AIR beneath, and roof radio antenna.
 * 100% solid full cubes: ZERO BARRIER, ZERO CARPET, ZERO slabs, ZERO fences, ZERO glass panes.
 * Dual-compatible (1.8.8 legacy data bytes + 1.13..1.21.11..26.x modern materials) and Bedrock safe.
 */
public final class VaultTecPrelobbyBuilder {
    public static final int DEFAULT_Y = 106;
    public static final int HALF = 8; // 17x17 (-8..+8)
    public static final int FALL_RESCUE_Y = 103;
    public static final long FALL_RESCUE_COOLDOWN_MS = 350L;

    public enum MaterialRole {
        IRON("IRON_BLOCK", "IRON_BLOCK", (byte) 0),
        STONE_BRICKS("STONE_BRICKS", "SMOOTH_BRICK", (byte) 0),
        VAULT_BLUE("BLUE_WOOL", "WOOL", (byte) 11),
        VAULT_YELLOW("YELLOW_WOOL", "WOOL", (byte) 4),
        VAULT_GOLD("GOLD_BLOCK", "GOLD_BLOCK", (byte) 0),
        DARK_STEEL("GRAY_TERRACOTTA", "STAINED_CLAY", (byte) 7),
        STEEL_BLACK("OBSIDIAN", "OBSIDIAN", (byte) 0),
        MIRADOR("GLASS", "GLASS", (byte) 0),
        LIME_GLASS("LIME_STAINED_GLASS", "STAINED_GLASS", (byte) 5),
        YELLOW_GLASS("YELLOW_STAINED_GLASS", "STAINED_GLASS", (byte) 4),
        QUARTZ("QUARTZ_BLOCK", "QUARTZ_BLOCK", (byte) 0),
        LIGHT("SEA_LANTERN", "SEA_LANTERN", (byte) 0);

        public final String modernMaterial;
        public final String legacyMaterial;
        public final byte legacyData;

        MaterialRole(String modernMaterial, String legacyMaterial, byte legacyData) {
            this.modernMaterial = modernMaterial;
            this.legacyMaterial = legacyMaterial;
            this.legacyData = legacyData;
        }
    }

    public static final class BlockSpec {
        public final int x;
        public final int y;
        public final int z;
        public final int dx;
        public final int dy;
        public final int dz;
        public final MaterialRole role;

        public BlockSpec(int x, int y, int z, int dx, int dy, int dz, MaterialRole role) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.dx = dx;
            this.dy = dy;
            this.dz = dz;
            this.role = role;
        }
    }

    private VaultTecPrelobbyBuilder() {}

    public static boolean isFalloutArena(String arenaId) {
        return arenaId != null && (arenaId.equalsIgnoreCase("fallout_4t") || arenaId.equalsIgnoreCase("rx_fallout_4t"));
    }

    public static boolean needsFallRescue(double x, double y, double z, int cx, int cy, int cz) {
        if (y < cy - 2) return true;
        return Math.abs(x - (cx + 0.5)) > (HALF + 0.8) || Math.abs(z - (cz + 0.5)) > (HALF + 0.8);
    }

    public static List<BlockSpec> buildControlChamber(int cx, int cy, int cz) {
        List<BlockSpec> out = new ArrayList<>(1600);

        // dy = -2: recessed metallic underside collar around circular mirador
        for (int dx = -HALF + 1; dx <= HALF - 1; dx++) {
            for (int dz = -HALF + 1; dz <= HALF - 1; dz++) {
                double r = Math.hypot(dx, dz);
                if (r <= 4.3 || r > 6.8) continue;
                MaterialRole role = (r <= 5.2) ? MaterialRole.VAULT_BLUE : MaterialRole.DARK_STEEL;
                out.add(new BlockSpec(cx + dx, cy - 2, cz + dz, dx, -2, dz, role));
            }
        }

        // dy = -1: 17x17 steel & white Vault-Tec hull with open AIR beneath central circular/5x5 mirador
        for (int dx = -HALF; dx <= HALF; dx++) {
            for (int dz = -HALF; dz <= HALF; dz++) {
                int ax = Math.abs(dx), az = Math.abs(dz);
                if (Math.hypot(dx, dz) <= 3.6) continue; // open AIR under central mirador (includes 5x5)
                MaterialRole r;
                if (ax >= 7 && az >= 7) r = MaterialRole.STEEL_BLACK;
                else if (ax == HALF || az == HALF) r = MaterialRole.QUARTZ;
                else if (Math.hypot(dx, dz) <= 4.8) r = MaterialRole.VAULT_BLUE;
                else r = MaterialRole.IRON;
                out.add(new BlockSpec(cx + dx, cy - 1, cz + dz, dx, -1, dz, r));
            }
        }

        // dy = 0: walkable observation deck with circular/5x5 clear glass mirador + Vault-Tec trim
        for (int dx = -HALF; dx <= HALF; dx++) {
            for (int dz = -HALF; dz <= HALF; dz++) {
                int ax = Math.abs(dx), az = Math.abs(dz);
                double rad = Math.hypot(dx, dz);
                MaterialRole r;
                if (rad <= 3.6) {
                    r = MaterialRole.MIRADOR;
                } else if (rad <= 4.6) {
                    r = ((dx + dz) & 1) == 0 ? MaterialRole.VAULT_YELLOW : MaterialRole.VAULT_BLUE;
                } else if (ax >= 7 && az >= 7) {
                    r = MaterialRole.STEEL_BLACK;
                } else if (ax == HALF || az == HALF) {
                    r = MaterialRole.QUARTZ;
                } else if (((dx + dz) & 1) == 0) {
                    r = MaterialRole.IRON;
                } else {
                    r = MaterialRole.STONE_BRICKS;
                }
                out.add(new BlockSpec(cx + dx, cy, cz + dz, dx, 0, dz, r));
            }
        }

        // dy = +1..+5: massive dark corner pillars, Vault-Tec blue/white/yellow ribs & lime/yellow panoramic windows
        for (int dy = 1; dy <= 5; dy++) {
            for (int dx = -HALF; dx <= HALF; dx++) {
                for (int dz = -HALF; dz <= HALF; dz++) {
                    int ax = Math.abs(dx), az = Math.abs(dz);
                    boolean onWall = (ax == HALF || az == HALF);
                    if (!onWall) continue;
                    boolean cornerPillar = (ax >= 6 && az >= 6);
                    int along = Math.min(ax, az); // distance from face center (0..8)
                    MaterialRole r;
                    if (cornerPillar) {
                        if (ax == HALF && az == HALF) r = MaterialRole.STEEL_BLACK;
                        else if (dy == 3 && (ax == 7 && az == 7)) r = MaterialRole.LIGHT;
                        else r = (dy == 1 || dy == 5) ? MaterialRole.STEEL_BLACK : MaterialRole.DARK_STEEL;
                    } else if (along == 3) {
                        // Bold vertical yellow/gold Vault-Tec ribs framing the windows
                        r = (dy == 1 || dy == 5) ? MaterialRole.VAULT_GOLD : MaterialRole.VAULT_YELLOW;
                    } else if (dy == 1) {
                        r = (along % 2 == 0) ? MaterialRole.VAULT_BLUE : MaterialRole.QUARTZ;
                    } else if (dy == 5) {
                        r = (along <= 2) ? MaterialRole.QUARTZ : MaterialRole.VAULT_BLUE;
                    } else {
                        // Panoramic yellow/lime Vault-Tec glass windows (dy = 2..4)
                        r = (dy == 3 && along == 0) ? MaterialRole.LIME_GLASS
                            : ((along <= 2) ? MaterialRole.LIME_GLASS : MaterialRole.YELLOW_GLASS);
                    }
                    out.add(new BlockSpec(cx + dx, cy + dy, cz + dz, dx, dy, dz, r));
                }
            }
        }

        // dy = +6: closed industrial roof deck with central skylight + corner tower caps
        for (int dx = -HALF; dx <= HALF; dx++) {
            for (int dz = -HALF; dz <= HALF; dz++) {
                int ax = Math.abs(dx), az = Math.abs(dz);
                MaterialRole r;
                if (ax >= 6 && az >= 6) {
                    r = MaterialRole.STEEL_BLACK;
                } else if (ax == HALF || az == HALF) {
                    r = MaterialRole.DARK_STEEL;
                } else if (ax >= 5 || az >= 5) {
                    r = MaterialRole.IRON;
                } else if (ax == 4 || az == 4) {
                    r = MaterialRole.VAULT_YELLOW;
                } else {
                    r = MaterialRole.MIRADOR;
                }
                out.add(new BlockSpec(cx + dx, cy + 6, cz + dz, dx, 6, dz, r));
            }
        }

        // dy = +7: Vault-Tec yellow parapet crests at face centers + corner tower crowns
        for (int dx = -HALF; dx <= HALF; dx++) {
            for (int dz = -HALF; dz <= HALF; dz++) {
                int ax = Math.abs(dx), az = Math.abs(dz);
                if (ax >= 7 && az >= 7) {
                    out.add(new BlockSpec(cx + dx, cy + 7, cz + dz, dx, 7, dz,
                        (ax == HALF && az == HALF) ? MaterialRole.LIGHT : MaterialRole.STEEL_BLACK));
                } else if ((ax == HALF && az <= 2) || (az == HALF && ax <= 2)) {
                    out.add(new BlockSpec(cx + dx, cy + 7, cz + dz, dx, 7, dz, MaterialRole.VAULT_YELLOW));
                }
            }
        }
        // Center peak of yellow crests at dy = +8
        out.add(new BlockSpec(cx, cy + 8, cz - HALF, 0, 8, -HALF, MaterialRole.VAULT_GOLD));
        out.add(new BlockSpec(cx, cy + 8, cz + HALF, 0, 8, HALF, MaterialRole.VAULT_GOLD));
        out.add(new BlockSpec(cx - HALF, cy + 8, cz, -HALF, 8, 0, MaterialRole.VAULT_GOLD));
        out.add(new BlockSpec(cx + HALF, cy + 8, cz, HALF, 8, 0, MaterialRole.VAULT_GOLD));

        // Roof radio antenna tower on one corner (dy = +7..+13, solid full cubes only)
        for (int dy = 7; dy <= 12; dy++) {
            out.add(new BlockSpec(cx - 5, cy + dy, cz - 5, -5, dy, -5,
                (dy % 2 == 0) ? MaterialRole.IRON : MaterialRole.DARK_STEEL));
        }
        out.add(new BlockSpec(cx - 6, cy + 10, cz - 5, -6, 10, -5, MaterialRole.IRON));
        out.add(new BlockSpec(cx - 4, cy + 10, cz - 5, -4, 10, -5, MaterialRole.IRON));
        out.add(new BlockSpec(cx - 5, cy + 10, cz - 6, -5, 10, -6, MaterialRole.IRON));
        out.add(new BlockSpec(cx - 5, cy + 10, cz - 4, -5, 10, -4, MaterialRole.IRON));
        out.add(new BlockSpec(cx - 5, cy + 13, cz - 5, -5, 13, -5, MaterialRole.LIGHT));

        return Collections.unmodifiableList(out);
    }
}
