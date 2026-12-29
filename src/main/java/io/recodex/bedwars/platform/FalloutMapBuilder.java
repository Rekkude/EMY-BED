package io.recodex.bedwars.platform;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Pure-Java procedural generator for rx_fallout_4t ("Refugio 77", 4 teams).
 * Exact rotational symmetry (0 / 90 / 180 / 270 deg).
 * CRITICAL BEDWARS RULE: NO bridges connect islands; only short broken highway stubs
 * leaving clean AIR voids >= 12 blocks so players bridge during matches.
 * 100% full solid cubes on PvP floors (ZERO BARRIER, CARPET, WATER, or LAVA).
 */
public final class FalloutMapBuilder {
    public static final String ARENA_ID = "fallout_4t";
    public static final int MID_Y = 64;
    public static final int MID_RADIUS = 15;
    public static final int DIAMOND_DIST = 40;
    public static final int DIAMOND_Y = 65;
    public static final int DIAMOND_RADIUS = 7;
    public static final int BASE_COORD = 48;
    public static final int BASE_Y = 66;
    public static final int VOID_Y = 38;

    public enum BlockRole {
        STONE("STONE", "STONE", (byte) 0),
        COBBLE("COBBLESTONE", "COBBLESTONE", (byte) 0),
        DIRT("DIRT", "DIRT", (byte) 0),
        RUST_ORANGE("ORANGE_TERRACOTTA", "STAINED_CLAY", (byte) 1),
        RUST_BROWN("BROWN_TERRACOTTA", "STAINED_CLAY", (byte) 12),
        STONE_BRICKS("STONE_BRICKS", "SMOOTH_BRICK", (byte) 0),
        IRON("IRON_BLOCK", "IRON_BLOCK", (byte) 0),
        OBSIDIAN("OBSIDIAN", "OBSIDIAN", (byte) 0),
        VAULT_BLUE("BLUE_TERRACOTTA", "STAINED_CLAY", (byte) 11),
        VAULT_YELLOW("YELLOW_TERRACOTTA", "STAINED_CLAY", (byte) 4),
        QUARTZ("QUARTZ_BLOCK", "QUARTZ_BLOCK", (byte) 0),
        ASPHALT_DARK("GRAY_TERRACOTTA", "STAINED_CLAY", (byte) 7),
        ASPHALT_BLACK("BLACK_TERRACOTTA", "STAINED_CLAY", (byte) 15),
        STRIPE_YELLOW("YELLOW_WOOL", "WOOL", (byte) 4),
        RED_ROCKET("RED_TERRACOTTA", "STAINED_CLAY", (byte) 14),
        LIME_RAD("LIME_STAINED_GLASS", "STAINED_GLASS", (byte) 5),
        LIGHT("SEA_LANTERN", "SEA_LANTERN", (byte) 0);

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
        public final BlockRole role;

        public BlockSpec(int x, int y, int z, BlockRole role) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.role = role;
        }
    }

    private FalloutMapBuilder() {}

    private static long pack(int x, int y, int z) {
        return (((long) (x + 2048)) << 26) | (((long) (y + 256)) << 14) | ((long) (z + 2048));
    }

    private static void put(Map<Long, BlockSpec> map, int x, int y, int z, BlockRole role) {
        map.put(pack(x, y, z), new BlockSpec(x, y, z, role));
    }

    public static List<BlockSpec> buildArena() {
        Map<Long, BlockSpec> map = new HashMap<>(20000);

        // 1. Central Crater at (0, 64, 0), outer radius 15
        for (int dx = -MID_RADIUS; dx <= MID_RADIUS; dx++) {
            for (int dz = -MID_RADIUS; dz <= MID_RADIUS; dz++) {
                double r = Math.hypot(dx, dz);
                if (r > MID_RADIUS + 0.35) continue;

                // Underneath industrial hull (solid down to 3-7 blocks)
                int depth = (int) Math.max(2, Math.round((MID_RADIUS - r) * 0.45 + 2));
                for (int y = MID_Y - depth; y < MID_Y; y++) {
                    if (y == MID_Y - 1 && Math.abs(dx) >= 4 && Math.abs(dx) <= 9 && Math.abs(dz) >= 4 && Math.abs(dz) <= 9) {
                        put(map, dx, y, dz, BlockRole.LIGHT); // glow under flush lime pools
                    } else {
                        put(map, dx, y, dz, (r > MID_RADIUS - 1.5) ? BlockRole.RUST_BROWN : BlockRole.STONE);
                    }
                }

                // Surface Y = 64 (flush walkable)
                BlockRole top;
                if (Math.abs(dx) <= 2 && Math.abs(dz) <= 2) {
                    top = BlockRole.IRON;
                } else if (Math.abs(dx) >= 4 && Math.abs(dx) <= 9 && Math.abs(dz) >= 4 && Math.abs(dz) <= 9) {
                    top = BlockRole.LIME_RAD; // 4 flush walkable radioactive glass pools
                } else if (r >= MID_RADIUS - 1.2) {
                    top = BlockRole.IRON;
                } else if ((Math.abs(dx) == 3 || Math.abs(dz) == 3) && r <= 10.5) {
                    top = ((dx + dz) & 1) == 0 ? BlockRole.STRIPE_YELLOW : BlockRole.ASPHALT_BLACK;
                } else if (((Math.abs(dx) + Math.abs(dz)) % 3) == 0) {
                    top = BlockRole.RUST_ORANGE;
                } else {
                    top = BlockRole.STONE_BRICKS;
                }
                put(map, dx, MID_Y, dz, top);
            }
        }

        // Atomic reactor tower in center (0, 65..74, 0)
        for (int y = MID_Y + 1; y <= MID_Y + 10; y++) {
            for (int dx = -1; dx <= 1; dx++) {
                for (int dz = -1; dz <= 1; dz++) {
                    if (Math.abs(dx) == 1 && Math.abs(dz) == 1) {
                        put(map, dx, y, dz, (y % 3 == 0) ? BlockRole.STRIPE_YELLOW : BlockRole.OBSIDIAN);
                    } else if (y == MID_Y + 10) {
                        put(map, dx, y, dz, (dx == 0 && dz == 0) ? BlockRole.LIGHT : BlockRole.IRON);
                    } else if (dx == 0 && dz == 0) {
                        put(map, dx, y, dz, (y % 2 == 0) ? BlockRole.LIME_RAD : BlockRole.LIGHT);
                    } else if (y == MID_Y + 4 || y == MID_Y + 7) {
                        put(map, dx, y, dz, BlockRole.ASPHALT_BLACK);
                    }
                }
            }
        }

        // 4 short broken highway stubs on Crater (length 4 blocks: r=16..19, leaving wide void to Red Rocket at 40!)
        int[][] dirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        for (int[] d : dirs) {
            for (int s = 16; s <= 19; s++) {
                for (int w = -1; w <= 1; w++) {
                    if (s == 19 && w == 1) continue; // irregular broken tip
                    int bx = d[0] * s + d[1] * w;
                    int bz = d[1] * s + d[0] * w;
                    BlockRole br = (w == 0 && s % 2 == 0) ? BlockRole.STRIPE_YELLOW : BlockRole.ASPHALT_DARK;
                    put(map, bx, MID_Y, bz, br);
                }
            }
        }

        // 2. 4 Red Rocket Diamond Islands at (+-40, 65, 0) and (0, 65, +-40), radius 7
        for (int[] d : dirs) {
            int ix = d[0] * DIAMOND_DIST;
            int iz = d[1] * DIAMOND_DIST;
            for (int dx = -DIAMOND_RADIUS; dx <= DIAMOND_RADIUS; dx++) {
                for (int dz = -DIAMOND_RADIUS; dz <= DIAMOND_RADIUS; dz++) {
                    double r = Math.hypot(dx, dz);
                    if (r > DIAMOND_RADIUS + 0.3) continue;
                    int depth = (int) Math.max(2, Math.round((DIAMOND_RADIUS - r) * 0.6 + 2));
                    for (int y = DIAMOND_Y - depth; y < DIAMOND_Y; y++) {
                        put(map, ix + dx, y, iz + dz, (y < DIAMOND_Y - 2) ? BlockRole.STONE : BlockRole.DIRT);
                    }
                    BlockRole top;
                    if (dx == 0 && dz == 0) top = BlockRole.IRON;
                    else if (Math.abs(dx) == 0 || Math.abs(dz) == 0) top = ((dx + dz) % 2 == 0) ? BlockRole.STRIPE_YELLOW : BlockRole.ASPHALT_DARK;
                    else if (r > DIAMOND_RADIUS - 1.2) top = BlockRole.RUST_BROWN;
                    else top = BlockRole.ASPHALT_DARK;
                    put(map, ix + dx, DIAMOND_Y, iz + dz, top);
                }
            }
            // Small outer Red Rocket canopy & antenna (outside PvP center)
            int rx = ix + d[0] * 4;
            int rz = iz + d[1] * 4;
            for (int y = DIAMOND_Y + 1; y <= DIAMOND_Y + 3; y++) {
                put(map, rx, y, rz, BlockRole.IRON);
            }
            for (int cx = -1; cx <= 1; cx++) {
                for (int cz = -1; cz <= 1; cz++) {
                    put(map, rx + cx, DIAMOND_Y + 4, rz + cz, (cx == 0 || cz == 0) ? BlockRole.RED_ROCKET : BlockRole.QUARTZ);
                }
            }
            // Short broken road stub toward Crater (length 2 blocks: dist 32..33 -> gap 20..31 = 12 full AIR blocks!)
            for (int s = 8; s <= 9; s++) {
                int bx = ix - d[0] * s;
                int bz = iz - d[1] * s;
                put(map, bx, DIAMOND_Y, bz, BlockRole.ASPHALT_DARK);
                put(map, bx + d[1], DIAMOND_Y, bz + d[0], BlockRole.ASPHALT_DARK);
            }
        }

        // 3. 4 Vault-Tec Team Bases at (+-48, 66, +-48) with exact rotational symmetry
        int[][] corners = {{1, 1}, {-1, 1}, {-1, -1}, {1, -1}};
        for (int[] c : corners) {
            int bx = c[0] * BASE_COORD;
            int bz = c[1] * BASE_COORD;
            // Flat 13x13 front PvP deck (full solid cubes, flush lime lights)
            for (int dx = -6; dx <= 6; dx++) {
                for (int dz = -6; dz <= 6; dz++) {
                    for (int y = BASE_Y - 4; y < BASE_Y; y++) {
                        put(map, bx + dx, y, bz + dz, (y < BASE_Y - 2) ? BlockRole.STONE : BlockRole.COBBLE);
                    }
                    boolean edge = (Math.abs(dx) == 6 || Math.abs(dz) == 6);
                    boolean lightDot = (Math.abs(dx) == 3 && Math.abs(dz) == 3);
                    BlockRole top = lightDot ? BlockRole.LIME_RAD : (edge ? BlockRole.IRON : BlockRole.STONE_BRICKS);
                    put(map, bx + dx, BASE_Y, bz + dz, top);
                    if (lightDot) put(map, bx + dx, BASE_Y - 1, bz + dz, BlockRole.LIGHT);
                }
            }
            // Rear Wasteland cliff & circular Vault-Tec gear door on outer face
            int wallX = bx + c[0] * 6;
            int wallZ = bz + c[1] * 6;
            for (int h = 1; h <= 8; h++) {
                for (int o = -5; o <= 5; o++) {
                    boolean isGear = (Math.abs(o) <= 2 && h >= 2 && h <= 6);
                    BlockRole r = isGear
                        ? ((Math.abs(o) == 2 || h == 2 || h == 6) ? BlockRole.VAULT_BLUE : (Math.abs(o) == 1 && h == 4 ? BlockRole.VAULT_YELLOW : BlockRole.IRON))
                        : (h >= 7 ? BlockRole.RUST_ORANGE : BlockRole.STONE);
                    put(map, wallX, BASE_Y + h, bz + o * c[1], r);
                    put(map, bx + o * c[0], BASE_Y + h, wallZ, r);
                }
            }
            // 2 clean side shop/upgrade niches (blue/yellow Vault-Tec accents)
            put(map, bx - c[0] * 2, BASE_Y + 1, bz + c[1] * 4, BlockRole.VAULT_BLUE);
            put(map, bx + c[0] * 4, BASE_Y + 1, bz - c[1] * 2, BlockRole.VAULT_YELLOW);
        }

        return Collections.unmodifiableList(new ArrayList<>(map.values()));
    }

    /** Exact team spawn locations for the 4 Vault-Tec bases (Red, Blue, Green, Yellow). */
    public static int[][] teamSpawns() {
        return new int[][]{
            {48, BASE_Y + 1, 48},
            {-48, BASE_Y + 1, 48},
            {-48, BASE_Y + 1, -48},
            {48, BASE_Y + 1, -48}
        };
    }

    /** Exact Red Rocket diamond generator coordinates. */
    public static int[][] diamondGenerators() {
        return new int[][]{
            {DIAMOND_DIST, DIAMOND_Y + 1, 0},
            {-DIAMOND_DIST, DIAMOND_Y + 1, 0},
            {0, DIAMOND_Y + 1, DIAMOND_DIST},
            {0, DIAMOND_Y + 1, -DIAMOND_DIST}
        };
    }
}
