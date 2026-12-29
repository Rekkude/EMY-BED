package io.recodex.bedwars.platform;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Pure-Java builder for the exclusive Vault-Tec Control Chamber prelobby of rx_fallout_4t.
 * Floats at (0, 114, 0) — 21 blocks of clear sky above the Atomic Reactor crown (Y=93).
 * Exterior 19x19 (dx, dz in [-9..+9]), walkable interior 15x15 ([-7..+7]), height dy in [-1..+17].
 * Features 4 massive 3x3 dark corner towers with white vertical center stripes, blue Vault-Tec fascia,
 * panoramic lime/yellow windows divided by white/yellow pilasters, circular clear glass observation floor
 * with open AIR beneath (dx^2 + dz^2 <= 16), stepped yellow/gold roof crests, and tall comms antenna.
 * 100% solid full cubes: ZERO BARRIER, ZERO CARPET, ZERO slabs, ZERO fences, ZERO glass panes.
 */
public final class VaultTecPrelobbyBuilder {
    public static final int DEFAULT_Y = 114;
    public static final int HALF = 9; // 19x19 (-9..+9)
    public static final int FALL_RESCUE_Y = 110;
    public static final long FALL_RESCUE_COOLDOWN_MS = 350L;

    public enum MaterialRole {
        IRON("IRON_BLOCK", "IRON_BLOCK", (byte) 0),
        POLISHED_ANDESITE("POLISHED_ANDESITE", "STONE", (byte) 6),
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
        if (y < cy - 4) return true;
        return Math.abs(x - (cx + 0.5)) > (HALF - 0.5) || Math.abs(z - (cz + 0.5)) > (HALF - 0.5);
    }

    public static List<BlockSpec> buildControlChamber(int cx, int cy, int cz) {
        List<BlockSpec> out = new ArrayList<>(2048);

        // dy = -2: armored underside collar framing circular mirador (fidelidad visual Imagen B)
        for (int dx = -HALF + 1; dx <= HALF - 1; dx++) {
            for (int dz = -HALF + 1; dz <= HALF - 1; dz++) {
                int r2 = dx * dx + dz * dz;
                if (r2 <= 16 || r2 > 50) continue;
                MaterialRole role = (r2 <= 25) ? MaterialRole.VAULT_BLUE : MaterialRole.DARK_STEEL;
                out.add(new BlockSpec(cx + dx, cy - 2, cz + dz, dx, -2, dz, role));
            }
        }

        // dy = -1: armored quartz + dark steel underside with circular AIR hole (dx^2 + dz^2 <= 16)
        for (int dx = -HALF; dx <= HALF; dx++) {
            for (int dz = -HALF; dz <= HALF; dz++) {
                int ax = Math.abs(dx), az = Math.abs(dz);
                if (dx * dx + dz * dz <= 16) continue; // open AIR beneath circular mirador
                MaterialRole r;
                if (ax >= 7 && az >= 7) r = MaterialRole.STEEL_BLACK;
                else if (ax == HALF || az == HALF) r = MaterialRole.DARK_STEEL;
                else if (dx * dx + dz * dz <= 25) r = MaterialRole.VAULT_BLUE;
                else r = MaterialRole.QUARTZ;
                out.add(new BlockSpec(cx + dx, cy - 1, cz + dz, dx, -1, dz, r));
            }
        }

        // dy = 0: sober metallic Vault-Tec floor, circular GLASS mirador + blue ring, clean white cross + yellow tips
        for (int dx = -HALF; dx <= HALF; dx++) {
            for (int dz = -HALF; dz <= HALF; dz++) {
                int ax = Math.abs(dx), az = Math.abs(dz);
                int r2 = dx * dx + dz * dz;
                MaterialRole r;
                if (r2 <= 16) {
                    r = MaterialRole.MIRADOR;
                } else if (r2 <= 25) {
                    r = MaterialRole.VAULT_BLUE;
                } else if (ax >= 7 && az >= 7) {
                    r = MaterialRole.STEEL_BLACK;
                } else if (ax == HALF || az == HALF) {
                    r = MaterialRole.DARK_STEEL;
                } else if ((ax == 0 && az == 7) || (az == 0 && ax == 7)) {
                    r = MaterialRole.VAULT_YELLOW;
                } else if (ax == 0 || az == 0 || (ax <= 1 && az >= 5) || (az <= 1 && ax >= 5)) {
                    r = MaterialRole.QUARTZ;
                } else if ((ax == 6 || az == 6) && (ax <= 6 && az <= 6)) {
                    r = MaterialRole.STONE_BRICKS;
                } else {
                    r = ((ax + az) % 3 == 0) ? MaterialRole.STONE_BRICKS : MaterialRole.POLISHED_ANDESITE;
                }
                out.add(new BlockSpec(cx + dx, cy, cz + dz, dx, 0, dz, r));
            }
        }

        // dy = +1..+4: 4 massive 3x3 dark corner towers (white center stripe), blue fascia, lime/yellow windows
        for (int dy = 1; dy <= 4; dy++) {
            for (int dx = -HALF; dx <= HALF; dx++) {
                for (int dz = -HALF; dz <= HALF; dz++) {
                    int ax = Math.abs(dx), az = Math.abs(dz);
                    boolean onOuter = (ax == HALF || az == HALF);
                    boolean inTower = (ax >= 7 && az >= 7);
                    if (!onOuter && !inTower) continue;

                    MaterialRole r;
                    if (inTower) {
                        boolean whiteStripe = (ax == HALF && az == 8) || (az == HALF && ax == 8);
                        boolean innerCornerLight = (ax == 7 && az == 7 && dy == 3);
                        if (whiteStripe) r = MaterialRole.QUARTZ;
                        else if (innerCornerLight) r = MaterialRole.LIGHT;
                        else r = (dy == 1 || dy == 4) ? MaterialRole.STEEL_BLACK : MaterialRole.DARK_STEEL;
                    } else {
                        int along = Math.min(ax, az); // 0..6
                        if (along == 3 || along == 6) {
                            // Vertical Quartz pilasters with yellow fins
                            r = (dy == 2 || dy == 3) && along == 3 ? MaterialRole.VAULT_YELLOW : MaterialRole.QUARTZ;
                        } else if (dy == 1) {
                            r = MaterialRole.VAULT_BLUE;
                        } else if (dy == 4) {
                            r = (along <= 1) ? MaterialRole.QUARTZ : MaterialRole.VAULT_BLUE;
                        } else {
                            // Panoramic lime/yellow windows (dy = 2..3)
                            r = (along <= 2) ? MaterialRole.LIME_GLASS : MaterialRole.YELLOW_GLASS;
                        }
                    }
                    out.add(new BlockSpec(cx + dx, cy + dy, cz + dz, dx, dy, dz, r));
                }
            }
        }

        // 4 compact 1-block-deep Vault-Tec corner control consoles tucked against inner corner towers (dy = +1)
        int[][] corners = {{-1, -1}, {1, -1}, {-1, 1}, {1, 1}};
        for (int[] c : corners) {
            out.add(new BlockSpec(cx + c[0] * 6, cy + 1, cz + c[1] * 6, c[0] * 6, 1, c[1] * 6, MaterialRole.DARK_STEEL));
            out.add(new BlockSpec(cx + c[0] * 6, cy + 1, cz + c[1] * 7, c[0] * 6, 1, c[1] * 7, MaterialRole.VAULT_YELLOW));
            out.add(new BlockSpec(cx + c[0] * 7, cy + 1, cz + c[1] * 6, c[0] * 7, 1, c[1] * 6, MaterialRole.VAULT_BLUE));
        }

        // dy = +5: closed steel/quartz roof deck with central circular glass skylight
        for (int dx = -HALF; dx <= HALF; dx++) {
            for (int dz = -HALF; dz <= HALF; dz++) {
                int ax = Math.abs(dx), az = Math.abs(dz);
                MaterialRole r;
                if (ax >= 7 && az >= 7) {
                    r = MaterialRole.STEEL_BLACK;
                } else if (ax == HALF || az == HALF) {
                    r = MaterialRole.DARK_STEEL;
                } else if (dx * dx + dz * dz <= 16) {
                    r = MaterialRole.MIRADOR;
                } else if (ax >= 6 || az >= 6) {
                    r = MaterialRole.QUARTZ;
                } else {
                    r = MaterialRole.IRON;
                }
                out.add(new BlockSpec(cx + dx, cy + 5, cz + dz, dx, 5, dz, r));
            }
        }

        // dy = +6..+7: stepped yellow/gold parapet crests centered on all 4 facades + dark tower caps
        for (int dx = -HALF; dx <= HALF; dx++) {
            for (int dz = -HALF; dz <= HALF; dz++) {
                int ax = Math.abs(dx), az = Math.abs(dz);
                if (ax >= 7 && az >= 7) {
                    out.add(new BlockSpec(cx + dx, cy + 6, cz + dz, dx, 6, dz,
                        (ax == 8 && az == 8) ? MaterialRole.LIGHT : MaterialRole.STEEL_BLACK));
                } else if ((ax == HALF && az <= 3) || (az == HALF && ax <= 3)) {
                    int along = Math.min(ax, az);
                    out.add(new BlockSpec(cx + dx, cy + 6, cz + dz, dx, 6, dz,
                        along <= 1 ? MaterialRole.VAULT_GOLD : MaterialRole.VAULT_YELLOW));
                    if (along <= 1) {
                        out.add(new BlockSpec(cx + dx, cy + 7, cz + dz, dx, 7, dz,
                            along == 0 ? MaterialRole.VAULT_GOLD : MaterialRole.VAULT_YELLOW));
                    }
                }
            }
        }

        // dy = +7..+17: tall metal communications antenna with crossbars on corner tower (-7, -7)
        for (int dy = 7; dy <= 16; dy++) {
            out.add(new BlockSpec(cx - 7, cy + dy, cz - 7, -7, dy, -7,
                (dy % 2 == 0) ? MaterialRole.IRON : MaterialRole.DARK_STEEL));
        }
        // Lower crossbar dy = 12
        for (int o = -2; o <= 2; o++) {
            if (o == 0) continue;
            out.add(new BlockSpec(cx - 7 + o, cy + 12, cz - 7, -7 + o, 12, -7, MaterialRole.IRON));
            out.add(new BlockSpec(cx - 7, cy + 12, cz - 7 + o, -7, 12, -7 + o, MaterialRole.IRON));
        }
        // Upper crossbar dy = 15
        out.add(new BlockSpec(cx - 8, cy + 15, cz - 7, -8, 15, -7, MaterialRole.IRON));
        out.add(new BlockSpec(cx - 6, cy + 15, cz - 7, -6, 15, -7, MaterialRole.IRON));
        out.add(new BlockSpec(cx - 7, cy + 15, cz - 8, -7, 15, -8, MaterialRole.IRON));
        out.add(new BlockSpec(cx - 7, cy + 15, cz - 6, -7, 15, -6, MaterialRole.IRON));
        // Top beacon light dy = 17
        out.add(new BlockSpec(cx - 7, cy + 17, cz - 7, -7, 17, -7, MaterialRole.LIGHT));

        return Collections.unmodifiableList(out);
    }
}
