package io.recodex.bedwars.platform;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Pure-Java builder for the exclusive Vault-Tec Control Chamber prelobby of rx_fallout_4t.
 * 15x15 footprint (dx, dz in [-7..+7]), dy in [-1..+6], plus compact roof antenna up to dy=+9.
 * 100% solid full cubes: ZERO BARRIER, ZERO CARPET, ZERO slabs, ZERO fences, ZERO glass panes.
 * Dual-compatible (1.8.8 legacy data bytes + 1.13..1.21.11..26.x modern materials) and Bedrock safe.
 */
public final class VaultTecPrelobbyBuilder {
    public static final int DEFAULT_Y = 102;
    public static final int HALF = 7; // 15x15 (-7..+7)
    public static final int FALL_RESCUE_Y = 100;
    public static final long FALL_RESCUE_COOLDOWN_MS = 350L;

    public enum MaterialRole {
        IRON("IRON_BLOCK", "IRON_BLOCK", (byte) 0),
        STONE_BRICKS("STONE_BRICKS", "SMOOTH_BRICK", (byte) 0),
        VAULT_BLUE("BLUE_TERRACOTTA", "STAINED_CLAY", (byte) 11),
        VAULT_YELLOW("YELLOW_TERRACOTTA", "STAINED_CLAY", (byte) 4),
        DARK_STEEL("GRAY_TERRACOTTA", "STAINED_CLAY", (byte) 7),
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
        List<BlockSpec> out = new ArrayList<>(1200);

        // dy = -1: 15x15 steel hull with 5x5 open AIR beneath central glass mirador
        for (int dx = -HALF; dx <= HALF; dx++) {
            for (int dz = -HALF; dz <= HALF; dz++) {
                int ax = Math.abs(dx), az = Math.abs(dz);
                if (ax <= 2 && az <= 2) continue; // open AIR under 5x5 mirador
                MaterialRole r = (ax == HALF || az == HALF) ? MaterialRole.DARK_STEEL : MaterialRole.IRON;
                out.add(new BlockSpec(cx + dx, cy - 1, cz + dz, dx, -1, dz, r));
            }
        }

        // dy = 0: flat metallic floor with Vault-Tec blue/yellow framing & 5x5 clear glass mirador
        for (int dx = -HALF; dx <= HALF; dx++) {
            for (int dz = -HALF; dz <= HALF; dz++) {
                int ax = Math.abs(dx), az = Math.abs(dz);
                MaterialRole r;
                if (ax <= 2 && az <= 2) {
                    r = MaterialRole.MIRADOR;
                } else if (ax == 3 || az == 3) {
                    r = (ax <= 3 && az <= 3) ? MaterialRole.VAULT_YELLOW : MaterialRole.VAULT_BLUE;
                } else if (ax >= 6 && az >= 6) {
                    r = MaterialRole.DARK_STEEL;
                } else if (ax == HALF || az == HALF) {
                    r = MaterialRole.IRON;
                } else if (((dx + dz) & 1) == 0) {
                    r = MaterialRole.IRON;
                } else {
                    r = MaterialRole.STONE_BRICKS;
                }
                out.add(new BlockSpec(cx + dx, cy, cz + dz, dx, 0, dz, r));
            }
        }

        // dy = +1..+4: Vault-Tec plinth + lime/yellow panoramic windows + 4 dark iron corner towers
        for (int dy = 1; dy <= 4; dy++) {
            for (int dx = -HALF; dx <= HALF; dx++) {
                for (int dz = -HALF; dz <= HALF; dz++) {
                    int ax = Math.abs(dx), az = Math.abs(dz);
                    boolean onWall = (ax == HALF || az == HALF);
                    if (!onWall) continue;
                    boolean corner = (ax >= 6 && az >= 6);
                    MaterialRole r;
                    if (corner) {
                        r = (dy == 2 && ax == HALF && az == HALF) ? MaterialRole.LIGHT : MaterialRole.DARK_STEEL;
                    } else if (dy == 1) {
                        r = ((Math.min(ax, az) % 2) == 0) ? MaterialRole.VAULT_BLUE : MaterialRole.VAULT_YELLOW;
                    } else if (dy == 4) {
                        r = MaterialRole.VAULT_BLUE;
                    } else {
                        r = (Math.min(ax, az) >= 4) ? MaterialRole.YELLOW_GLASS : MaterialRole.LIME_GLASS;
                    }
                    out.add(new BlockSpec(cx + dx, cy + dy, cz + dz, dx, dy, dz, r));
                }
            }
        }

        // dy = +5: closed steel cornice + central skylight
        for (int dx = -HALF; dx <= HALF; dx++) {
            for (int dz = -HALF; dz <= HALF; dz++) {
                int ax = Math.abs(dx), az = Math.abs(dz);
                MaterialRole r;
                if (ax == HALF || az == HALF) {
                    r = MaterialRole.DARK_STEEL;
                } else if (ax >= 5 || az >= 5) {
                    r = MaterialRole.IRON;
                } else if (ax == 4 || az == 4) {
                    r = MaterialRole.VAULT_YELLOW;
                } else {
                    r = MaterialRole.MIRADOR;
                }
                out.add(new BlockSpec(cx + dx, cy + 5, cz + dz, dx, 5, dz, r));
            }
        }

        // dy = +6: Vault-Tec roof trim + corner beacons
        for (int dx = -HALF; dx <= HALF; dx++) {
            for (int dz = -HALF; dz <= HALF; dz++) {
                int ax = Math.abs(dx), az = Math.abs(dz);
                if (ax == HALF && az == HALF) {
                    out.add(new BlockSpec(cx + dx, cy + 6, cz + dz, dx, 6, dz, MaterialRole.LIGHT));
                } else if ((ax == HALF || az == HALF) && ((ax + az) % 2 == 0)) {
                    out.add(new BlockSpec(cx + dx, cy + 6, cz + dz, dx, 6, dz, MaterialRole.QUARTZ));
                }
            }
        }

        // Decorative roof antenna on one corner tower (solid full cubes only)
        out.add(new BlockSpec(cx - 5, cy + 6, cz - 5, -5, 6, -5, MaterialRole.IRON));
        out.add(new BlockSpec(cx - 5, cy + 7, cz - 5, -5, 7, -5, MaterialRole.DARK_STEEL));
        out.add(new BlockSpec(cx - 5, cy + 8, cz - 5, -5, 8, -5, MaterialRole.IRON));
        out.add(new BlockSpec(cx - 5, cy + 9, cz - 5, -5, 9, -5, MaterialRole.LIGHT));

        return Collections.unmodifiableList(out);
    }
}
