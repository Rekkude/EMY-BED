package io.recodex.bedwars.platform;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Pure-Java procedural builder for "El Penthouse de Cristal" BLITZ prelobby:
 * 13x13 base/interior, 15x15 overhanging cornice, dy = -1..+11.
 * 100% solid full cubes: ZERO BARRIER, ZERO CARPET, ZERO slabs, ZERO stairs, ZERO fences, ZERO glass panes.
 * Dual-version compatible (1.8.8 legacy data bytes + 1.13..1.21.11..26.x modern materials) and Bedrock/Geyser safe.
 */
public final class PenthousePrelobbyBuilder {
    public static final int DEFAULT_Y = 95;
    public static final int MIN_DY = -1;
    public static final int MAX_DY = 11;
    public static final int BASE_HALF = 6;    // 13x13 (-6..+6)
    public static final int CORNICE_HALF = 7; // 15x15 (-7..+7)
    public static final int FALL_RESCUE_DY = -2;
    public static final long FALL_RESCUE_COOLDOWN_MS = 350L;

    public enum BlockRole {
        MIRADOR("GLASS", "GLASS", (byte) 0),
        VENTANA_CLARA("GLASS", "GLASS", (byte) 0),
        VENTANA_ACENTO("YELLOW_STAINED_GLASS", "STAINED_GLASS", (byte) 4),
        ORO("GOLD_BLOCK", "GOLD_BLOCK", (byte) 0),
        CUARZO("QUARTZ_BLOCK", "QUARTZ_BLOCK", (byte) 0),
        OSCURO("BLACK_TERRACOTTA", "STAINED_CLAY", (byte) 15),
        TRONCO("DARK_OAK_LOG", "LOG_2", (byte) 1),
        CORNISA("DARK_OAK_PLANKS", "WOOD", (byte) 5),
        LUZ("SEA_LANTERN", "SEA_LANTERN", (byte) 0);

        public final String modernMaterial;
        public final String legacyMaterial;
        public final byte legacyData;

        BlockRole(String modernMaterial, String legacyMaterial, byte legacyData) {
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
        public final BlockRole role;

        public BlockSpec(int x, int y, int z, int dx, int dy, int dz, BlockRole role) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.dx = dx;
            this.dy = dy;
            this.dz = dz;
            this.role = role;
        }
    }

    private PenthousePrelobbyBuilder() {}

    /** Builds the complete Casino Glass Penthouse centered at (cx, cy, cz), where cy is the walkable floor Y. */
    public static List<BlockSpec> buildCasino(int cx, int cy, int cz) {
        List<BlockSpec> out = new ArrayList<>(1200);

        // 1. dy = -1: 13x13 lower hull with 3x3 AIR opening under the central mirador
        for (int dx = -BASE_HALF; dx <= BASE_HALF; dx++) {
            for (int dz = -BASE_HALF; dz <= BASE_HALF; dz++) {
                int ax = Math.abs(dx), az = Math.abs(dz);
                if (ax <= 1 && az <= 1) continue; // open AIR beneath mirador
                BlockRole role = (ax == 6 || az == 6) ? BlockRole.OSCURO : BlockRole.CUARZO;
                out.add(new BlockSpec(cx + dx, cy - 1, cz + dz, dx, -1, dz, role));
            }
        }

        // 2. dy = 0: 13x13 flat walkable floor
        for (int dx = -BASE_HALF; dx <= BASE_HALF; dx++) {
            for (int dz = -BASE_HALF; dz <= BASE_HALF; dz++) {
                int ax = Math.abs(dx), az = Math.abs(dz);
                int max = Math.max(ax, az);
                BlockRole role;
                if (ax <= 1 && az <= 1) {
                    role = BlockRole.MIRADOR;
                } else if ((dx == 0 || dz == 0) && max >= 2 && max <= 5) {
                    role = BlockRole.ORO;
                } else if (ax == 6 && az == 6) {
                    role = BlockRole.ORO;
                } else if ((ax == 6 && az == 5) || (ax == 5 && az == 6)) {
                    role = BlockRole.TRONCO;
                } else if (ax == 5 && az == 5) {
                    role = BlockRole.CUARZO;
                } else if (ax == 6 || az == 6) {
                    role = BlockRole.CUARZO;
                } else {
                    role = (((dx + dz) & 1) == 0) ? BlockRole.CUARZO : BlockRole.OSCURO;
                }
                out.add(new BlockSpec(cx + dx, cy, cz + dz, dx, 0, dz, role));
            }
        }

        // 3. dy = +1: solid plinth + corner towers + internal quartz pillars
        for (int dx = -BASE_HALF; dx <= BASE_HALF; dx++) {
            for (int dz = -BASE_HALF; dz <= BASE_HALF; dz++) {
                int ax = Math.abs(dx), az = Math.abs(dz);
                BlockRole role = null;
                if (ax == 6 && az == 6) {
                    role = BlockRole.LUZ;
                } else if ((ax == 6 && az == 5) || (ax == 5 && az == 6)) {
                    role = BlockRole.TRONCO;
                } else if ((ax == 6 && az <= 4) || (az == 6 && ax <= 4)) {
                    role = BlockRole.ORO;
                } else if (ax == 5 && az == 5) {
                    role = BlockRole.CUARZO;
                }
                if (role != null) {
                    out.add(new BlockSpec(cx + dx, cy + 1, cz + dz, dx, 1, dz, role));
                }
            }
        }

        // 4. dy = +2, +3, +4: full-cube panoramic windows + corner towers + internal quartz pillars
        for (int dy = 2; dy <= 4; dy++) {
            for (int dx = -BASE_HALF; dx <= BASE_HALF; dx++) {
                for (int dz = -BASE_HALF; dz <= BASE_HALF; dz++) {
                    int ax = Math.abs(dx), az = Math.abs(dz);
                    BlockRole role = null;
                    if (ax == 6 && az == 6) {
                        role = (dy == 3) ? BlockRole.LUZ : BlockRole.ORO;
                    } else if ((ax == 6 && az == 5) || (ax == 5 && az == 6)) {
                        role = BlockRole.TRONCO;
                    } else if ((ax == 6 && az <= 4) || (az == 6 && ax <= 4)) {
                        int m = Math.min(ax, az);
                        if (dy == 2 || dy == 3) {
                            role = (m == 4) ? BlockRole.VENTANA_ACENTO : BlockRole.VENTANA_CLARA;
                        } else {
                            role = (m >= 3) ? BlockRole.VENTANA_ACENTO : BlockRole.VENTANA_CLARA;
                        }
                    } else if (ax == 5 && az == 5) {
                        role = BlockRole.CUARZO;
                    }
                    if (role != null) {
                        out.add(new BlockSpec(cx + dx, cy + dy, cz + dz, dx, dy, dz, role));
                    }
                }
            }
        }

        // 5. dy = +5: 15x15 overhanging cornice + closed quartz frame + glass skylight
        for (int dx = -CORNICE_HALF; dx <= CORNICE_HALF; dx++) {
            for (int dz = -CORNICE_HALF; dz <= CORNICE_HALF; dz++) {
                int ax = Math.abs(dx), az = Math.abs(dz);
                BlockRole role;
                if (ax >= 6 || az >= 6) {
                    role = BlockRole.CORNISA;
                } else if (ax == 5 || az == 5) {
                    role = BlockRole.CUARZO;
                } else {
                    role = BlockRole.VENTANA_CLARA;
                }
                out.add(new BlockSpec(cx + dx, cy + 5, cz + dz, dx, 5, dz, role));
            }
        }

        // 6. dy = +6: upper parapet + start of the 4 diagonal arches
        for (int dx = -BASE_HALF; dx <= BASE_HALF; dx++) {
            for (int dz = -BASE_HALF; dz <= BASE_HALF; dz++) {
                int ax = Math.abs(dx), az = Math.abs(dz);
                BlockRole role = null;
                if ((ax == 6 && az <= 4) || (az == 6 && ax <= 4)) {
                    role = BlockRole.CUARZO;
                } else if (ax == 6 && az == 6) {
                    role = BlockRole.CUARZO;
                } else if ((ax == 6 && az == 5) || (ax == 5 && az == 6)) {
                    role = BlockRole.CUARZO;
                } else if (ax == 5 && az == 5) {
                    role = BlockRole.ORO;
                }
                if (role != null) {
                    out.add(new BlockSpec(cx + dx, cy + 6, cz + dz, dx, 6, dz, role));
                }
            }
        }

        // 7. dy = +7..+10: 4 diagonal luminous arches converging inward
        int[][] signs = {{1, 1}, {1, -1}, {-1, 1}, {-1, -1}};
        for (int step = 1; step <= 4; step++) {
            int dy = 6 + step;
            int k = 5 - step;
            BlockRole innerRole = (dy == 7 || dy == 9) ? BlockRole.LUZ : BlockRole.ORO;
            for (int[] s : signs) {
                int idx = s[0] * k, idz = s[1] * k;
                out.add(new BlockSpec(cx + idx, cy + dy, cz + idz, idx, dy, idz, innerRole));
                int odx = s[0] * (k + 1), odz = s[1] * (k + 1);
                out.add(new BlockSpec(cx + odx, cy + dy, cz + odz, odx, dy, odz, BlockRole.CUARZO));
            }
        }

        // 8. dy = +11: 3x3 luminous crown
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                BlockRole role = (dx == 0 && dz == 0) ? BlockRole.LUZ : BlockRole.ORO;
                out.add(new BlockSpec(cx + dx, cy + 11, cz + dz, dx, 11, dz, role));
            }
        }

        return Collections.unmodifiableList(out);
    }

    /** True only when a BLITZ arena should use the new Glass Penthouse (keeps blitz_citadel_8t Sky Vault intact). */
    public static boolean usesPenthouse(boolean isBlitzMode, String arenaId) {
        if (!isBlitzMode) return false;
        return arenaId == null || !"blitz_citadel_8t".equalsIgnoreCase(arenaId);
    }

    /** Extreme safety rescue predicate: only triggers if player falls below hull or exits 15x15 cornice box. */
    public static boolean needsFallRescue(double x, double y, double z, int cx, int cy, int cz) {
        if (y < cy + FALL_RESCUE_DY) return true;
        return Math.abs(x - (cx + 0.5)) > (CORNICE_HALF + 0.8) || Math.abs(z - (cz + 0.5)) > (CORNICE_HALF + 0.8);
    }
}
