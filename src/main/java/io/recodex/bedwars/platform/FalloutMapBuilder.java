package io.recodex.bedwars.platform;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Pure-Java monumental procedural generator for rx_fallout_4t ("FALLOUT - Refugio 77", 4 teams).
 * Fuses Reference Image A (aerial layout, fluted crater, domed Vault-Tec bases with team-colored
 * shop awnings, Red Rocket stations & lattice towers) and Reference Image B (front crater view,
 * wide dirt ring, dark segmented rim, recessed staircases, massive 2-band hazard Reactor Tower,
 * broken highway viaducts with rusty steel beams, and floating Vault-Tec Control Chamber).
 *
 * CRITICAL BEDWARS RULE: NO bridges connect islands; broken highway stubs always leave
 * >= 12 continuous blocks of AIR between any pair of islands.
 * 100% full solid cubes (ZERO BARRIER, CARPET, WATER, LAVA, SLABS, FENCES, or PANES).
 */
public final class FalloutMapBuilder {
    public static final String ARENA_ID = "fallout_4t";
    public static final int MID_Y = 72;        // Main PvP deck level (Crater ring, Bases, Red Rocket)
    public static final int PIT_Y = 66;        // Sunken radioactive lagoon surface (6 blocks deep)
    public static final int CRATER_RADIUS = 26;
    public static final int DIAMOND_COORD = 48;
    public static final int DIAMOND_Y = 72;
    public static final int DIAMOND_RADIUS = 12;
    public static final int BASE_DIST = 68;
    public static final int BASE_Y = 72;
    public static final int VOID_Y = 38;
    public static final int REACTOR_TOP_Y = 93;
    public static final double RADIAL_BASE_RADIUS = 90.0;

    public enum BlockRole {
        ROCK_STONE("STONE", "STONE", (byte) 0),
        ROCK_COBBLE("COBBLESTONE", "COBBLESTONE", (byte) 0),
        ROCK_ANDESITE("ANDESITE", "STONE", (byte) 5),
        DECK_POLISHED("POLISHED_ANDESITE", "STONE", (byte) 6),
        DECK_BRICK("STONE_BRICKS", "SMOOTH_BRICK", (byte) 0),
        DECK_CHISELED("CHISELED_STONE_BRICKS", "SMOOTH_BRICK", (byte) 3),
        DIRT_WASTELAND("COARSE_DIRT", "DIRT", (byte) 1),
        RUST_ORANGE("ORANGE_TERRACOTTA", "STAINED_CLAY", (byte) 1),
        RUST_BROWN("BROWN_TERRACOTTA", "STAINED_CLAY", (byte) 12),
        RUST_RED("RED_TERRACOTTA", "STAINED_CLAY", (byte) 14),
        STEEL_DARK("GRAY_TERRACOTTA", "STAINED_CLAY", (byte) 7),
        STEEL_CYAN("CYAN_TERRACOTTA", "STAINED_CLAY", (byte) 9),
        STEEL_BLACK("OBSIDIAN", "OBSIDIAN", (byte) 0),
        STEEL_COAL("COAL_BLOCK", "COAL_BLOCK", (byte) 0),
        STEEL_IRON("IRON_BLOCK", "IRON_BLOCK", (byte) 0),
        VAULT_WHITE("QUARTZ_BLOCK", "QUARTZ_BLOCK", (byte) 0),
        VAULT_BLUE("BLUE_TERRACOTTA", "STAINED_CLAY", (byte) 11),
        VAULT_BLUE_BRIGHT("BLUE_WOOL", "WOOL", (byte) 11),
        VAULT_YELLOW("YELLOW_TERRACOTTA", "STAINED_CLAY", (byte) 4),
        VAULT_GOLD("GOLD_BLOCK", "GOLD_BLOCK", (byte) 0),
        HAZARD_BLACK("BLACK_WOOL", "WOOL", (byte) 15),
        HAZARD_YELLOW("YELLOW_WOOL", "WOOL", (byte) 4),
        ASPHALT_DARK("GRAY_CONCRETE", "STAINED_CLAY", (byte) 7),
        ASPHALT_LINE("YELLOW_WOOL", "WOOL", (byte) 4),
        RED_ROCKET_RED("RED_WOOL", "WOOL", (byte) 14),
        TEAM_RED("RED_WOOL", "WOOL", (byte) 14),
        TEAM_RED_TRIM("RED_TERRACOTTA", "STAINED_CLAY", (byte) 14),
        TEAM_BLUE("BLUE_WOOL", "WOOL", (byte) 11),
        TEAM_BLUE_TRIM("BLUE_TERRACOTTA", "STAINED_CLAY", (byte) 11),
        TEAM_GREEN("LIME_WOOL", "WOOL", (byte) 5),
        TEAM_GREEN_TRIM("GREEN_WOOL", "WOOL", (byte) 13),
        TEAM_YELLOW("YELLOW_WOOL", "WOOL", (byte) 4),
        TEAM_YELLOW_TRIM("YELLOW_TERRACOTTA", "STAINED_CLAY", (byte) 4),
        ACID_GLASS_TOP("LIME_STAINED_GLASS", "STAINED_GLASS", (byte) 5),
        ACID_GLASS_DEEP("GREEN_STAINED_GLASS", "STAINED_GLASS", (byte) 13),
        ACID_GLOW("SEA_LANTERN", "SEA_LANTERN", (byte) 0),
        EMERALD("EMERALD_BLOCK", "EMERALD_BLOCK", (byte) 0),
        GLASS_CLEAR("GLASS", "GLASS", (byte) 0),
        GLASS_YELLOW("YELLOW_STAINED_GLASS", "STAINED_GLASS", (byte) 4),
        GLASS_BLUE_PAD("LIGHT_BLUE_STAINED_GLASS", "STAINED_GLASS", (byte) 3),
        CRATE_WOOD("OAK_PLANKS", "WOOD", (byte) 0),
        CRATE_DARK("DARK_OAK_PLANKS", "WOOD", (byte) 5);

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

    /** Exact 15x15 3D Vault-Tec circular gear door matrix (ly=15 top down to ly=1 bottom, lx=-7..+7). */
    private static final String[] VAULT_DOOR_MATRIX = {
        ".....WWWWW.....", // ly=15
        "...WWBYYYBWW...", // ly=14
        "..WBYYMDMYYBW..", // ly=13
        ".WBYDMDMDMDYBW.", // ly=12
        ".WYMDDMMMDDMYW.", // ly=11
        "WBYDMDMHMDMDYBW", // ly=10
        "WYDDDMHHHMDDDYW", // ly=9
        "WYMMMHHHHHMMMYW", // ly=8
        "WYDDDMHHHMDDDYW", // ly=7
        "WBYDMDMHMDMDYBW", // ly=6
        ".WYMDDMMMDDMYW.", // ly=5
        ".WBYDMDMDMDYBW.", // ly=4
        "..WBYYMDMYYBW..", // ly=3
        "...WWBYYYBWW...", // ly=2
        ".....WWWWW....."  // ly=1
    };

    private FalloutMapBuilder() {}

    /** Deterministic coordinate noise in [0, 99] for organic cliff & wasteland texturing. */
    public static int hash(int x, int y, int z) {
        int h = x * 374761393 + y * 668265263 + z * 1274126177;
        h = (h ^ (h >>> 13)) * 1274126177;
        h = h ^ (h >>> 16);
        return Math.floorMod(h, 100);
    }

    private static BlockRole rockMix(int x, int y, int z) {
        int n = hash(x, y, z);
        if (n < 55) return BlockRole.ROCK_STONE;
        if (n < 80) return BlockRole.ROCK_ANDESITE;
        return BlockRole.ROCK_COBBLE;
    }

    private static BlockRole dirtCapMix(int x, int y, int z) {
        int n = hash(x, y, z);
        if (n < 48) return BlockRole.DIRT_WASTELAND;
        if (n < 78) return BlockRole.RUST_ORANGE;
        return BlockRole.RUST_BROWN;
    }

    private static BlockRole rustRingMix(int x, int y, int z) {
        int n = hash(x, y, z);
        if (n < 46) return BlockRole.DIRT_WASTELAND;
        if (n < 78) return BlockRole.RUST_ORANGE;
        if (n < 93) return BlockRole.RUST_BROWN;
        return BlockRole.RUST_RED;
    }

    private static BlockRole deckMix(int x, int y, int z) {
        if ((Math.abs(x) % 4 == 2) && (Math.abs(z) % 4 == 2)) return BlockRole.DECK_CHISELED;
        int n = hash(x, y, z);
        if (n < 48) return BlockRole.DECK_POLISHED;
        if (n < 80) return BlockRole.DECK_BRICK;
        return BlockRole.ROCK_ANDESITE;
    }

    private static long pack(int x, int y, int z) {
        return (((long) (x + 2048)) << 26) | (((long) (y + 256)) << 14) | ((long) (z + 2048));
    }

    private static void put(Map<Long, BlockSpec> map, int x, int y, int z, BlockRole role) {
        map.put(pack(x, y, z), new BlockSpec(x, y, z, role));
    }

    private static void remove(Map<Long, BlockSpec> map, int x, int y, int z) {
        map.remove(pack(x, y, z));
    }

    public static List<BlockSpec> buildArena() {
        Map<Long, BlockSpec> map = new HashMap<>(131072);
        buildCrater(map);
        buildFourRedRockets(map);
        buildFourVaultBases(map);
        return Collections.unmodifiableList(new ArrayList<>(map.values()));
    }

    // =========================================================================
    // 1. MONUMENTAL CENTRAL CRATER (0, 48..95, 0), R = 26
    // =========================================================================
    private static void buildCrater(Map<Long, BlockSpec> map) {
        // A. Conical rocky lower hull (Y = 48..58) + fluted industrial cylinder (Y = 59..71)
        for (int dx = -CRATER_RADIUS - 1; dx <= CRATER_RADIUS + 1; dx++) {
            for (int dz = -CRATER_RADIUS - 1; dz <= CRATER_RADIUS + 1; dz++) {
                double r = Math.hypot(dx, dz);
                if (r > CRATER_RADIUS + 0.5) continue;

                double angleDeg = Math.toDegrees(Math.atan2(dz, dx));
                if (angleDeg < 0) angleDeg += 360.0;

                // 24 vertical flutes (every 15 deg) + 16 dark buttresses (every 22.5 deg)
                double flutePhase = angleDeg % 15.0;
                boolean fluteOut = (flutePhase < 7.5);
                double buttressPhase = angleDeg % 22.5;
                boolean isButtress = (buttressPhase < 3.0 || buttressPhase > 19.5);

                // Organic rocky conical base Y = 48..58 (tapers from r=25 down to r=7)
                for (int y = 48; y <= 58; y++) {
                    double t = (double) (y - 48) / 10.0; // 0 at Y=48 -> 1 at Y=58
                    double jitter = (hash(dx, y, dz) - 50) * 0.032; // +-1.6 blocks
                    double maxR = 7.0 + t * 18.0 + jitter;
                    if (r <= maxR && (r >= maxR - 2.6 || y <= 50)) {
                        int n = hash(dx, y, dz);
                        BlockRole br = n < 44 ? BlockRole.ROCK_STONE : (n < 74 ? BlockRole.ROCK_COBBLE : BlockRole.RUST_BROWN);
                        put(map, dx, y, dz, br);
                    }
                }

                // Fluted terracotta cylinder wall Y = 59..71 (r = 24.4..26.0)
                double outerMax = fluteOut ? CRATER_RADIUS + 0.35 : CRATER_RADIUS - 0.55;
                if (r >= 24.0 && r <= outerMax) {
                    for (int y = 59; y <= 71; y++) {
                        BlockRole br;
                        if (isButtress && r >= 24.8) {
                            br = (y == 59 || y == 65 || y == 71) ? BlockRole.STEEL_BLACK : BlockRole.STEEL_DARK;
                        } else if (y == 59 || y == 71) {
                            br = BlockRole.RUST_BROWN;
                        } else {
                            int n = hash(dx, y, dz);
                            br = n < 48 ? BlockRole.RUST_ORANGE : (n < 78 ? BlockRole.RUST_RED : BlockRole.RUST_BROWN);
                        }
                        put(map, dx, y, dz, br);
                    }
                }

                // Solid structural sub-deck beneath upper combat ring (r = 18..25, Y = 70..71)
                if (r >= 17.6 && r <= 24.8) {
                    put(map, dx, 70, dz, BlockRole.RUST_BROWN);
                    put(map, dx, 71, dz, BlockRole.STEEL_DARK);
                }

                // Upper combat ring Y = 72 (r = 18..26, width 8 blocks)
                if (r >= 17.8 && r <= CRATER_RADIUS + 0.35) {
                    BlockRole top;
                    if (r >= 24.8) {
                        top = (isButtress || fluteOut) ? BlockRole.STEEL_BLACK : BlockRole.STEEL_DARK;
                    } else if (r <= 18.8) {
                        top = ((dx + dz) & 1) == 0 ? BlockRole.DECK_BRICK : BlockRole.STEEL_DARK;
                    } else {
                        top = rustRingMix(dx, MID_Y, dz);
                    }
                    put(map, dx, MID_Y, dz, top);
                }

                // Inner crater bowl wall (Y = 66..71, r = 17..18, 6 blocks deep)
                if (r >= 16.8 && r <= 18.2) {
                    for (int y = PIT_Y; y <= 71; y++) {
                        BlockRole wall;
                        if (y == PIT_Y) wall = BlockRole.STEEL_BLACK;
                        else if (y == 71) wall = BlockRole.STEEL_DARK;
                        else wall = (y % 2 == 0) ? BlockRole.RUST_ORANGE : (hash(dx, y, dz) < 55 ? BlockRole.RUST_RED : BlockRole.RUST_BROWN);
                        put(map, dx, y, dz, wall);
                    }
                }

                // Deep radioactive lagoons (r <= 17.2, 4 layers: Y = 63..66)
                if (r <= 17.2) {
                    put(map, dx, 63, dz, BlockRole.STEEL_COAL);
                    boolean glowNode = (Math.abs(dx) % 3 == 0 && Math.abs(dz) % 3 == 0);
                    boolean quadBeacon = (Math.abs(dx) == 11 && Math.abs(dz) == 11);
                    if (quadBeacon) {
                        put(map, dx, 64, dz, BlockRole.ACID_GLOW);
                        put(map, dx, 65, dz, BlockRole.ACID_GLOW);
                    } else if (glowNode) {
                        put(map, dx, 64, dz, BlockRole.ACID_GLOW);
                        put(map, dx, 65, dz, BlockRole.ACID_GLASS_DEEP);
                    } else if (hash(dx, 64, dz) < 30) {
                        put(map, dx, 64, dz, BlockRole.EMERALD);
                        put(map, dx, 65, dz, BlockRole.ACID_GLASS_DEEP);
                    } else {
                        put(map, dx, 64, dz, BlockRole.ACID_GLASS_DEEP);
                        put(map, dx, 65, dz, BlockRole.ACID_GLASS_DEEP);
                    }
                    // Walkable flush glowing lime radioactive surface Y = 66
                    put(map, dx, PIT_Y, dz, BlockRole.ACID_GLASS_TOP);
                }
            }
        }

        // Small decorative rubble/crate clusters on outer diagonal corners (Y=73..74, clear of PvP flow)
        int[][] diagCrates = {{17, 17}, {-17, 17}, {-17, -17}, {17, -17}};
        for (int[] dc : diagCrates) {
            int cx = dc[0];
            int cz = dc[1];
            put(map, cx, MID_Y + 1, cz, BlockRole.RUST_RED);
            put(map, cx, MID_Y + 2, cz, BlockRole.RUST_ORANGE);
            put(map, cx - Integer.signum(cx), MID_Y + 1, cz, BlockRole.STEEL_DARK);
            put(map, cx, MID_Y + 1, cz - Integer.signum(cz), BlockRole.CRATE_DARK);
        }

        // B. 4 Recessed Staircases (r=13..18, width 5) + 4 Industrial Walkways (r=8..12, width 3, Y=67)
        int[][] cardDirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        for (int[] d : cardDirs) {
            int dx = d[0], dz = d[1];
            int px = -dz, pz = dx;

            // Staircase descending smoothly from Y=72 (r=18) down to Y=67 (r=13)
            for (int step = 0; step <= 5; step++) {
                int r = 18 - step;
                int stepY = MID_Y - step; // 72, 71, 70, 69, 68, 67
                for (int w = -3; w <= 3; w++) {
                    int bx = dx * r + px * w;
                    int bz = dz * r + pz * w;
                    for (int cy = stepY + 1; cy <= MID_Y + 3; cy++) {
                        remove(map, bx, cy, bz);
                    }
                    if (Math.abs(w) == 3) {
                        for (int sy = PIT_Y; sy <= stepY + 1; sy++) {
                            put(map, bx, sy, bz, sy == stepY + 1 ? BlockRole.STEEL_BLACK : BlockRole.STEEL_DARK);
                        }
                    } else {
                        for (int sy = PIT_Y; sy <= stepY; sy++) {
                            put(map, bx, sy, bz, sy == stepY ? BlockRole.DECK_POLISHED : BlockRole.DECK_BRICK);
                        }
                    }
                }
            }

            // Flat industrial walkway over acid (r=8..12, width 3, Y=67, flush trim — zero fences)
            for (int r = 8; r <= 12; r++) {
                for (int w = -1; w <= 1; w++) {
                    int bx = dx * r + px * w;
                    int bz = dz * r + pz * w;
                    put(map, bx, PIT_Y, bz, BlockRole.STEEL_BLACK);
                    put(map, bx, PIT_Y + 1, bz, Math.abs(w) == 1 ? BlockRole.RUST_BROWN : BlockRole.DECK_POLISHED);
                }
            }
        }

        // C. Chamfered Reactor Pedestal ([-7..+7], Y=66..67) with alternating yellow/black hazard rim
        for (int x = -7; x <= 7; x++) {
            for (int z = -7; z <= 7; z++) {
                int ax = Math.abs(x), az = Math.abs(z);
                if (ax == 7 && az == 7) continue; // chamfered corners
                put(map, x, PIT_Y, z, BlockRole.DECK_BRICK);
                boolean rim = (ax == 7 || az == 7) || (ax == 6 && az == 6);
                if (rim) {
                    put(map, x, PIT_Y + 1, z, ((x + z) & 1) == 0 ? BlockRole.HAZARD_YELLOW : BlockRole.HAZARD_BLACK);
                } else if (ax == 5 && az == 5) {
                    put(map, x, PIT_Y + 1, z, BlockRole.STEEL_IRON); // 4 Emerald generator pads
                } else {
                    put(map, x, PIT_Y + 1, z, deckMix(x, PIT_Y + 1, z));
                }
            }
        }

        // D. Massive Atomic Reactor Tower ([-3..+3], Y=68..93, height 25 blocks above pedestal + rod Y=94..95)
        // Industrial base Y=68..73 with cross buttresses & 8 industrial grey vertical pipes rising to Y=74
        for (int y = 68; y <= 73; y++) {
            for (int x = -3; x <= 3; x++) {
                for (int z = -3; z <= 3; z++) {
                    int ax = Math.abs(x), az = Math.abs(z);
                    if (ax == 3 && az == 3) continue;
                    if (ax <= 2 && az <= 2) {
                        if (x == 0 && z == 0) {
                            put(map, x, y, z, (y % 2 == 0) ? BlockRole.ACID_GLOW : BlockRole.EMERALD);
                        } else if ((ax == 2 && z == 0) || (az == 2 && x == 0)) {
                            put(map, x, y, z, BlockRole.ACID_GLASS_TOP);
                        } else if (ax == 2 && az == 2) {
                            put(map, x, y, z, BlockRole.STEEL_BLACK);
                        } else {
                            put(map, x, y, z, hash(x, y, z) < 55 ? BlockRole.STEEL_DARK : BlockRole.RUST_BROWN);
                        }
                    } else if ((ax == 3 && az <= 1) || (az == 3 && ax <= 1)) {
                        if (y <= 70 || (ax == 0 || az == 0)) {
                            put(map, x, y, z, y == 68 ? BlockRole.STEEL_DARK : (hash(x, y, z) < 55 ? BlockRole.RUST_BROWN : BlockRole.RUST_ORANGE));
                        }
                    } else if ((ax == 2 && az == 3) || (az == 2 && ax == 3)) {
                        put(map, x, y, z, (y % 2 == 0) ? BlockRole.DECK_BRICK : BlockRole.ROCK_ANDESITE);
                    }
                }
            }
        }
        int[][] pipeTops = {{2, 3}, {-2, 3}, {2, -3}, {-2, -3}, {3, 2}, {-3, 2}, {3, -2}, {-3, -2}};
        for (int[] pt : pipeTops) {
            put(map, pt[0], 74, pt[1], BlockRole.STEEL_IRON);
        }

        // Main steel lattice shaft Y=74..89 (5x5) with 2 thick diagonal hazard bands at Y=77..78 & Y=84..85
        for (int y = 74; y <= 89; y++) {
            boolean hazardBand = (y == 77 || y == 78 || y == 84 || y == 85);
            for (int x = -2; x <= 2; x++) {
                for (int z = -2; z <= 2; z++) {
                    int ax = Math.abs(x), az = Math.abs(z);
                    if (x == 0 && z == 0) {
                        put(map, x, y, z, (y % 2 == 0) ? BlockRole.ACID_GLOW : BlockRole.ACID_GLASS_TOP);
                    } else if (hazardBand && (ax == 2 || az == 2)) {
                        put(map, x, y, z, ((x + y + z) & 1) == 0 ? BlockRole.HAZARD_YELLOW : BlockRole.HAZARD_BLACK);
                    } else if (ax == 2 && az == 2) {
                        put(map, x, y, z, (y % 4 == 0) ? BlockRole.STEEL_COAL : BlockRole.STEEL_BLACK);
                    } else if (ax == 2 || az == 2) {
                        boolean darkWindow = (y % 3 == 0) && (x == 0 || z == 0);
                        put(map, x, y, z, darkWindow ? BlockRole.STEEL_COAL : (hash(x, y, z) < 62 ? BlockRole.STEEL_DARK : BlockRole.RUST_BROWN));
                    } else if (y == 76 || y == 81 || y == 87) {
                        put(map, x, y, z, BlockRole.STEEL_DARK);
                    }
                }
            }
        }

        // Brutalist dark industrial crown / chimney Y=90..93 (no white collar!) + lightning rod Y=94..95
        for (int y = 90; y <= REACTOR_TOP_Y; y++) {
            for (int x = -3; x <= 3; x++) {
                for (int z = -3; z <= 3; z++) {
                    int ax = Math.abs(x), az = Math.abs(z);
                    if (y == 90 && (ax == 3 || az == 3) && (ax <= 2 || az <= 2)) {
                        put(map, x, y, z, (ax + az) % 2 == 0 ? BlockRole.STEEL_BLACK : BlockRole.STEEL_DARK);
                    } else if (ax <= 2 && az <= 2) {
                        if (x == 0 && z == 0 && y == 90) {
                            put(map, x, y, z, BlockRole.ACID_GLOW);
                        } else if (x == 0 && z == 0 && y == 91) {
                            put(map, x, y, z, BlockRole.ACID_GLASS_TOP);
                        } else if (ax == 2 || az == 2) {
                            if (y == REACTOR_TOP_Y && ax == 2 && az == 2) {
                                put(map, x, y, z, BlockRole.STEEL_BLACK);
                            } else if (y == REACTOR_TOP_Y && ((x + z) & 1) == 0) {
                                put(map, x, y, z, BlockRole.RUST_BROWN);
                            } else {
                                put(map, x, y, z, y == 92 ? BlockRole.STEEL_DARK : BlockRole.STEEL_BLACK);
                            }
                        } else if (y == 90) {
                            put(map, x, y, z, BlockRole.STEEL_DARK);
                        }
                    }
                }
            }
        }
        put(map, 2, REACTOR_TOP_Y + 1, 2, BlockRole.STEEL_DARK);
        put(map, 2, REACTOR_TOP_Y + 2, 2, BlockRole.RUST_BROWN);

        // E. 4 Broken Highway Viaduct Stubs from Crater (r=27..31 asphalt, beams r=32..33 -> 16 AIR gap to Base!)
        for (int[] d : cardDirs) {
            int dx = d[0], dz = d[1];
            int px = -dz, pz = dx;
            for (int r = 27; r <= 31; r++) {
                for (int w = -3; w <= 3; w++) {
                    if (r == 31 && (w >= 2 || w == -3)) continue; // irregular fractured edge
                    int bx = dx * r + px * w;
                    int bz = dz * r + pz * w;
                    if (Math.abs(w) == 3) {
                        put(map, bx, MID_Y, bz, BlockRole.DECK_BRICK);
                        put(map, bx, MID_Y + 1, bz, BlockRole.ROCK_ANDESITE);
                    } else {
                        boolean dash = (w == 0) && ((r % 3) != 0);
                        put(map, bx, MID_Y, bz, dash ? BlockRole.ASPHALT_LINE : BlockRole.ASPHALT_DARK);
                    }
                    if (Math.abs(w) <= 2 && r <= 30) {
                        put(map, bx, MID_Y - 1, bz, BlockRole.DECK_BRICK);
                        if (r <= 29) put(map, bx, MID_Y - 2, bz, BlockRole.ROCK_STONE);
                    }
                }
            }
            // 2 rusty protruding broken truss beams at r=32..33
            for (int br = 32; br <= 33; br++) {
                put(map, dx * br + px * (-2), MID_Y - 1, dz * br + pz * (-2), BlockRole.RUST_BROWN);
                put(map, dx * br + px * 2, MID_Y - 1, dz * br + pz * 2, br == 32 ? BlockRole.RUST_ORANGE : BlockRole.RUST_BROWN);
            }
        }
    }

    // =========================================================================
    // 2. 4 RED ROCKET DIAMOND OUTPOSTS AT (+-48, 72, +-48), R = 12
    // =========================================================================
    private static void buildFourRedRockets(Map<Long, BlockSpec> map) {
        int[][] diags = {{1, -1}, {-1, 1}, {-1, -1}, {1, 1}};
        for (int[] dg : diags) {
            int sx = dg[0], sz = dg[1];
            int cx = sx * DIAMOND_COORD;
            int cz = sz * DIAMOND_COORD;

            // Floating island base Y=56..71 + wide asphalt/dirt deck Y=72 (R=12)
            for (int dx = -DIAMOND_RADIUS; dx <= DIAMOND_RADIUS; dx++) {
                for (int dz = -DIAMOND_RADIUS; dz <= DIAMOND_RADIUS; dz++) {
                    double r = Math.hypot(dx, dz);
                    if (r > DIAMOND_RADIUS + 0.35) continue;

                    int depth = (int) Math.max(3, Math.round((DIAMOND_RADIUS - r) * 1.25 + 3.0 + (hash(cx + dx, 60, cz + dz) % 3) - 1));
                    for (int y = DIAMOND_Y - depth; y < DIAMOND_Y; y++) {
                        BlockRole under = (y == DIAMOND_Y - 1 && r > DIAMOND_RADIUS - 2.2)
                            ? BlockRole.DIRT_WASTELAND
                            : rockMix(cx + dx, y, cz + dz);
                        put(map, cx + dx, y, cz + dz, under);
                    }

                    // Flat combat surface Y=72 with inner glowing cyan Diamond Pad (3x3)
                    int padX = -sx * 4;
                    int padZ = -sz * 4;
                    BlockRole top;
                    if (dx == padX && dz == padZ) {
                        top = BlockRole.GLASS_BLUE_PAD;
                        put(map, cx + dx, DIAMOND_Y - 1, cz + dz, BlockRole.ACID_GLOW);
                    } else if (Math.abs(dx - padX) <= 1 && Math.abs(dz - padZ) <= 1) {
                        top = (Math.abs(dx - padX) == 1 && Math.abs(dz - padZ) == 1)
                            ? BlockRole.STEEL_IRON : BlockRole.GLASS_BLUE_PAD;
                        if (top == BlockRole.GLASS_BLUE_PAD) put(map, cx + dx, DIAMOND_Y - 1, cz + dz, BlockRole.ACID_GLOW);
                    } else if (r > DIAMOND_RADIUS - 1.6) {
                        top = dirtCapMix(cx + dx, DIAMOND_Y, cz + dz);
                    } else if (dx == 0 || dz == 0) {
                        int along = (dx == 0) ? Math.abs(dz) : Math.abs(dx);
                        top = (Math.floorMod(along, 4) < 2) ? BlockRole.ASPHALT_LINE : BlockRole.ASPHALT_DARK;
                    } else {
                        top = (Math.abs(dx) <= 2 || Math.abs(dz) <= 2) ? BlockRole.ASPHALT_DARK
                            : (hash(cx + dx, DIAMOND_Y, cz + dz) < 62 ? BlockRole.ASPHALT_DARK : BlockRole.DECK_BRICK);
                    }
                    put(map, cx + dx, DIAMOND_Y, cz + dz, top);
                }
            }

            // Stylized Red Rocket Gas Station + elongated 9x6 cantilevered canopy
            for (int ox = 0; ox <= 8; ox++) {
                for (int oz = 1; oz <= 6; oz++) {
                    int bx = cx + sx * ox;
                    int bz = cz + sz * oz;
                    if (Math.hypot(ox, oz) > DIAMOND_RADIUS - 0.5) continue;
                    // Compact rear kiosk cabin (ox in 4..8, oz in 3..6)
                    if (ox >= 4 && oz >= 3 && (ox == 4 || ox == 8 || oz == 3 || oz == 6)) {
                        for (int y = DIAMOND_Y + 1; y <= DIAMOND_Y + 4; y++) {
                            if (ox == 4 && oz == 4 && y <= DIAMOND_Y + 2) continue; // doorway
                            if ((ox == 6 || ox == 7) && oz == 3 && y == DIAMOND_Y + 2) {
                                put(map, bx, y, bz, BlockRole.GLASS_CLEAR);
                            } else if (y == DIAMOND_Y + 4) {
                                put(map, bx, y, bz, BlockRole.RED_ROCKET_RED);
                            } else if (y == DIAMOND_Y + 3) {
                                put(map, bx, y, bz, BlockRole.VAULT_WHITE);
                            } else {
                                put(map, bx, y, bz, (hash(bx, y, bz) < 55) ? BlockRole.RUST_BROWN : BlockRole.STEEL_DARK);
                            }
                        }
                    }
                    // Elongated 9x6 cantilevered canopy roof Y=77 (red edge + crisp quartz interior)
                    boolean edge = (ox == 0 || oz == 1 || ox == 8 || oz == 6);
                    BlockRole roof = edge ? BlockRole.RED_ROCKET_RED : BlockRole.VAULT_WHITE;
                    put(map, bx, DIAMOND_Y + 5, bz, roof);
                }
            }
            // 2 slim front steel canopy pillars (leaving wide open overhang) + light under canopy
            for (int y = DIAMOND_Y + 1; y <= DIAMOND_Y + 4; y++) {
                put(map, cx + sx * 1, y, cz + sz * 2, y == DIAMOND_Y + 1 ? BlockRole.RED_ROCKET_RED : BlockRole.STEEL_IRON);
                put(map, cx + sx * 1, y, cz + sz * 5, y == DIAMOND_Y + 1 ? BlockRole.RED_ROCKET_RED : BlockRole.STEEL_IRON);
            }
            put(map, cx + sx * 2, DIAMOND_Y + 4, cz + sz * 3, BlockRole.ACID_GLOW);

            // Refined Open-Frame Lattice Radio / Rocket Tower (Y = 73..90, slim stepped base!)
            int tx = cx + sx * 6;
            int tz = cz - sz * 4;
            for (int y = DIAMOND_Y + 1; y <= DIAMOND_Y + 18; y++) {
                if (y <= DIAMOND_Y + 5) {
                    // Open-frame 3x3 lattice legs (no chunky solid blocks)
                    for (int lx = -1; lx <= 1; lx++) {
                        for (int lz = -1; lz <= 1; lz++) {
                            if (Math.abs(lx) == 1 && Math.abs(lz) == 1) {
                                put(map, tx + lx, y, tz + lz, (y % 2 == 0) ? BlockRole.STEEL_DARK : BlockRole.RUST_BROWN);
                            } else if (y == DIAMOND_Y + 3 && (lx == 0 || lz == 0) && !(lx == 0 && lz == 0)) {
                                put(map, tx + lx, y, tz + lz, BlockRole.STEEL_DARK);
                            } else if (y == DIAMOND_Y + 5 && (lx == 0 || lz == 0)) {
                                put(map, tx + lx, y, tz + lz, BlockRole.RUST_ORANGE);
                            }
                        }
                    }
                } else if (y <= DIAMOND_Y + 13) {
                    // Slim tapered industrial mast with clean crossbars
                    put(map, tx, y, tz, (y % 2 == 0) ? BlockRole.STEEL_DARK : BlockRole.RUST_BROWN);
                    if (y == DIAMOND_Y + 8 || y == DIAMOND_Y + 11) {
                        put(map, tx - sx, y, tz, BlockRole.STEEL_DARK);
                        put(map, tx + sx, y, tz, BlockRole.STEEL_DARK);
                    }
                } else if (y <= DIAMOND_Y + 16) {
                    // Iconic Red Rocket red & white cone/fins tip
                    put(map, tx, y, tz, (y == DIAMOND_Y + 15) ? BlockRole.VAULT_WHITE : BlockRole.RED_ROCKET_RED);
                    if (y == DIAMOND_Y + 14) {
                        put(map, tx - 1, y, tz, BlockRole.RED_ROCKET_RED);
                        put(map, tx + 1, y, tz, BlockRole.RED_ROCKET_RED);
                        put(map, tx, y, tz - 1, BlockRole.RED_ROCKET_RED);
                        put(map, tx, y, tz + 1, BlockRole.RED_ROCKET_RED);
                    }
                } else {
                    put(map, tx, y, tz, y == DIAMOND_Y + 18 ? BlockRole.ACID_GLOW : BlockRole.RED_ROCKET_RED);
                }
            }

            // Supply crates stack on outer flank
            put(map, cx - sx * 6, DIAMOND_Y + 1, cz + sz * 5, BlockRole.CRATE_WOOD);
            put(map, cx - sx * 6, DIAMOND_Y + 2, cz + sz * 5, BlockRole.CRATE_DARK);
            put(map, cx - sx * 5, DIAMOND_Y + 1, cz + sz * 6, BlockRole.CRATE_WOOD);
            put(map, cx - sx * 7, DIAMOND_Y + 1, cz + sz * 5, BlockRole.RUST_BROWN);

            // Broken road stubs pointing toward neighboring Bases (s=13..15 asphalt, s=16 rusty beam -> >=14 AIR gap!)
            for (int s = 13; s <= 15; s++) {
                for (int w = -2; w <= 2; w++) {
                    if (s == 15 && Math.abs(w) == 2) continue;
                    BlockRole top = (Math.abs(w) == 2) ? BlockRole.DECK_BRICK : (w == 0 ? BlockRole.ASPHALT_LINE : BlockRole.ASPHALT_DARK);
                    // Toward X-axis base
                    put(map, cx - sx * s, DIAMOND_Y, cz + w, top);
                    put(map, cx - sx * s, DIAMOND_Y - 1, cz + w, BlockRole.DECK_BRICK);
                    // Toward Z-axis base
                    put(map, cx + w, DIAMOND_Y, cz - sz * s, top);
                    put(map, cx + w, DIAMOND_Y - 1, cz - sz * s, BlockRole.DECK_BRICK);
                }
            }
            put(map, cx - sx * 16, DIAMOND_Y - 1, cz - 1, BlockRole.RUST_BROWN);
            put(map, cx - sx * 16, DIAMOND_Y - 1, cz + 1, BlockRole.RUST_ORANGE);
            put(map, cx - 1, DIAMOND_Y - 1, cz - sz * 16, BlockRole.RUST_BROWN);
            put(map, cx + 1, DIAMOND_Y - 1, cz - sz * 16, BlockRole.RUST_ORANGE);
        }
    }

    // =========================================================================
    // 3. 4 VAULT-TEC CARDINAL BASES (0/90/180/270 deg EXACT, +-68)
    // =========================================================================
    private static void buildFourVaultBases(Map<Long, BlockSpec> map) {
        // rot 0: Red North (0,-68, +Z), rot 1: Blue South (0,+68, -Z),
        // rot 2: Green West (-68,0, +X), rot 3: Yellow East (+68,0, -X)
        for (int rot = 0; rot < 4; rot++) {
            buildSingleVaultBase(map, rot);
        }
    }

    private static BlockRole teamMain(int rot) {
        switch (rot) {
            case 0: return BlockRole.TEAM_RED;
            case 1: return BlockRole.TEAM_BLUE;
            case 2: return BlockRole.TEAM_GREEN;
            default: return BlockRole.TEAM_YELLOW;
        }
    }

    private static BlockRole teamTrim(int rot) {
        switch (rot) {
            case 0: return BlockRole.TEAM_RED_TRIM;
            case 1: return BlockRole.TEAM_BLUE_TRIM;
            case 2: return BlockRole.TEAM_GREEN_TRIM;
            default: return BlockRole.TEAM_YELLOW_TRIM;
        }
    }

    private static void putLocal(Map<Long, BlockSpec> map, int rot, int lx, int ly, int lz, BlockRole role) {
        int wx, wz;
        switch (rot) {
            case 0:  wx = lx;              wz = -BASE_DIST - lz; break; // North, faces +Z
            case 1:  wx = -lx;             wz = BASE_DIST + lz;  break; // South, faces -Z
            case 2:  wx = -BASE_DIST - lz; wz = -lx;             break; // West, faces +X
            default: wx = BASE_DIST + lz;  wz = lx;              break; // East, faces -X
        }
        put(map, wx, BASE_Y + ly, wz, role);
    }

    private static void removeLocal(Map<Long, BlockSpec> map, int rot, int lx, int ly, int lz) {
        int wx, wz;
        switch (rot) {
            case 0:  wx = lx;              wz = -BASE_DIST - lz; break;
            case 1:  wx = -lx;             wz = BASE_DIST + lz;  break;
            case 2:  wx = -BASE_DIST - lz; wz = -lx;             break;
            default: wx = BASE_DIST + lz;  wz = lx;              break;
        }
        remove(map, wx, BASE_Y + ly, wz);
    }

    private static void buildSingleVaultBase(Map<Long, BlockSpec> map, int rot) {
        // A. Wide sculpted PvP deck (lx in [-13..+13], lz in [-14..+2]) + deep rocky underside (ly=-1..-18 -> Y=54)
        for (int lx = -16; lx <= 16; lx++) {
            for (int lz = -14; lz <= 14; lz++) {
                int ax = Math.abs(lx);
                // Front sculpted chamfer: |lx| + (-lz) <= 23 for lz < -7
                if (lz < -7 && ax + (-lz) > 23) continue;
                // Rear mountain rounded envelope
                if (lz > 4 && Math.hypot(lx * 0.90, (lz - 4.0) * 1.15) > 13.5) continue;
                if (lz <= 2 && ax > 13) continue;

                // Deep rocky under-hull down to ly = -18 (Y = 54)
                double edgeFactor = Math.max(ax / 15.0, Math.abs(lz - 1.0) / 14.0);
                int maxDepth = (int) Math.max(3, Math.round((1.22 - edgeFactor) * 16.0 + (hash(lx, rot, lz) % 3) - 1));
                for (int ly = -Math.min(18, maxDepth); ly < 0; ly++) {
                    BlockRole u = (ly >= -2 && ax >= 11) ? BlockRole.DIRT_WASTELAND : rockMix(lx + rot * 19, ly, lz);
                    putLocal(map, rot, lx, ly, lz, u);
                }

                // Wide 100% flat PvP combat deck (lx in [-13..+13], lz in [-14..+2])
                if (lz <= 2 && ax <= 13) {
                    boolean radTile = (ax == 6 && lz == -9) || (ax == 9 && lz == -4) || (ax == 4 && lz == -1);
                    if (lx == 0 && lz == 0) {
                        putLocal(map, rot, lx, 0, lz, BlockRole.STEEL_IRON); // Team Forge pad
                    } else if (radTile) {
                        putLocal(map, rot, lx, -1, lz, BlockRole.ACID_GLOW);
                        putLocal(map, rot, lx, 0, lz, BlockRole.ACID_GLASS_TOP);
                    } else {
                        putLocal(map, rot, lx, 0, lz, deckMix(lx, BASE_Y, lz));
                    }
                }
            }
        }

        // B. Massive Rocky Wasteland Dome / Cliff (lz=+2..+14, lx=-16..+16, ly=1..21 -> Y=73..93)
        for (int lx = -16; lx <= 16; lx++) {
            for (int lz = 2; lz <= 14; lz++) {
                double dist = Math.hypot(lx * 0.86, (lz - 3.5) * 1.10);
                if (dist > 14.2) continue;
                int baseH = (int) Math.round(22.0 - dist * 1.05);
                int ridgeNoise = (hash(lx, 11, lz) % 3) - 1;
                int topY = Math.max(5, Math.min(21, baseH + ridgeNoise));
                if (Math.abs(lx) <= 9 && lz >= 2 && lz <= 6) {
                    topY = Math.max(topY, 19 - Math.abs(lx) / 4);
                }
                for (int ly = 1; ly <= topY; ly++) {
                    BlockRole br;
                    if (ly >= topY - 1 && topY >= 8) {
                        br = dirtCapMix(lx, ly, lz);
                    } else if (ly == topY - 2 && topY >= 12 && hash(lx, ly, lz) < 45) {
                        br = BlockRole.RUST_ORANGE;
                    } else {
                        br = rockMix(lx + rot * 29, ly, lz);
                    }
                    putLocal(map, rot, lx, ly, lz, br);
                }
            }
        }

        // Horseshoe cliff shoulders wrapping deeply around the Vault-Tec base flanks (|lx|=13..17, lz=-4..+4)
        for (int side : new int[]{-1, 1}) {
            for (int ox = 13; ox <= 17; ox++) {
                for (int lz = -4; lz <= 6; lz++) {
                    double slope = (4 - Math.min(4, lz + 4)) * 1.4;
                    int h = Math.max(3, (int) Math.round(16 - (ox - 13) * 2.1 - (lz < 0 ? (-lz) * 1.8 : 0) - slope * 0.3 + (hash(ox * side, 5, lz) % 2)));
                    for (int ly = -2; ly <= h; ly++) {
                        if (ly < 0 && ox > 15) continue;
                        BlockRole br = (ly >= h - 1 && h >= 5) ? dirtCapMix(ox * side, ly, lz) : rockMix(ox * side, ly, lz);
                        putLocal(map, rot, side * ox, ly, lz, br);
                    }
                }
            }
        }

        // C. EXACT 15x15 3D VAULT-TEC CIRCULAR GEAR DOOR (lx in [-7..+7], ly in [1..15], lz = +2, +3, +4 + backing +5)
        for (int row = 0; row < 15; row++) {
            int ly = 15 - row;
            String line = VAULT_DOOR_MATRIX[row];
            for (int col = 0; col < 15; col++) {
                int lx = col - 7;
                char ch = line.charAt(col);
                if (ch == '.') continue;

                removeLocal(map, rot, lx, ly, 2);
                removeLocal(map, rot, lx, ly, 3);
                // Solid rock/dark backing at lz=+5
                putLocal(map, rot, lx, ly, 5, BlockRole.STEEL_DARK);

                switch (ch) {
                    case 'W':
                        putLocal(map, rot, lx, ly, 2, BlockRole.VAULT_WHITE);
                        putLocal(map, rot, lx, ly, 3, BlockRole.VAULT_WHITE);
                        putLocal(map, rot, lx, ly, 4, BlockRole.STEEL_DARK);
                        break;
                    case 'B':
                        putLocal(map, rot, lx, ly, 3, BlockRole.VAULT_BLUE_BRIGHT);
                        putLocal(map, rot, lx, ly, 4, BlockRole.VAULT_BLUE);
                        break;
                    case 'Y':
                        putLocal(map, rot, lx, ly, 3, BlockRole.VAULT_YELLOW);
                        putLocal(map, rot, lx, ly, 4, BlockRole.VAULT_GOLD);
                        break;
                    case 'M':
                        putLocal(map, rot, lx, ly, 3, ((lx + ly) & 1) == 0 ? BlockRole.DECK_BRICK : BlockRole.STEEL_IRON);
                        putLocal(map, rot, lx, ly, 4, BlockRole.STEEL_DARK);
                        break;
                    case 'H':
                        putLocal(map, rot, lx, ly, 2, BlockRole.VAULT_WHITE);
                        putLocal(map, rot, lx, ly, 3, BlockRole.STEEL_IRON);
                        putLocal(map, rot, lx, ly, 4, BlockRole.STEEL_DARK);
                        break;
                    case 'D':
                        putLocal(map, rot, lx, ly, 4, ((lx + ly) & 1) == 0 ? BlockRole.STEEL_DARK : BlockRole.ROCK_COBBLE);
                        break;
                    default:
                        break;
                }
            }
        }

        // D. 2 Team-Colored Shop & Upgrade Stalls shifted outward & forward (lx in [-13..-9] & [+9..+13], lz in [-8..-4])
        // Leaves the entire 15x15 Vault-Tec circular gear door 100% unobstructed!
        BlockRole tMain = teamMain(rot);
        BlockRole tTrim = teamTrim(rot);
        for (int side : new int[]{-1, 1}) {
            int xMin = (side < 0) ? -13 : 9;
            int xMax = (side < 0) ? -9 : 13;
            int xMid = (xMin + xMax) / 2;
            for (int lx = xMin; lx <= xMax; lx++) {
                for (int lz = -8; lz <= -4; lz++) {
                    // Clear interior first
                    for (int ly = 1; ly <= 5; ly++) {
                        removeLocal(map, rot, lx, ly, lz);
                    }
                    boolean isCorner = (lx == xMin || lx == xMax) && (lz == -8 || lz == -4);
                    if (isCorner) {
                        for (int ly = 1; ly <= 3; ly++) {
                            putLocal(map, rot, lx, ly, lz, BlockRole.CRATE_DARK);
                        }
                    } else if (lz == -4 && lx >= xMin + 1 && lx <= xMax - 1) {
                        // Vault-Tec blue/yellow accent back panel
                        putLocal(map, rot, lx, 1, lz, BlockRole.VAULT_BLUE_BRIGHT);
                        putLocal(map, rot, lx, 2, lz, lx == xMid ? BlockRole.VAULT_YELLOW : BlockRole.VAULT_BLUE);
                    } else if (lz == -7 && lx == xMid) {
                        // Low wooden counter for NPC
                        putLocal(map, rot, lx, 1, lz, BlockRole.CRATE_WOOD);
                    }
                    // Overhead light inside stall
                    if (lx == xMid && lz == -6) {
                        putLocal(map, rot, lx, 3, lz, BlockRole.ACID_GLOW);
                    }
                    // Sleek flat 1-layer canopy awning with crisp team-color trim (no boxy cap block!)
                    boolean outerEdge = (lx == xMin || lx == xMax || lz == -8 || lz == -4);
                    putLocal(map, rot, lx, 4, lz, outerEdge ? tTrim : tMain);
                }
            }
        }

        // E. Front broken highway viaduct stub (lz=-15..-17 -> dist=53..51, beams lz=-18 -> dist=50 -> 16 AIR gap!)
        for (int lz = -15; lz >= -17; lz--) {
            for (int lx = -3; lx <= 3; lx++) {
                if (lz == -17 && (lx >= 2 || lx == -3)) continue;
                if (Math.abs(lx) == 3) {
                    putLocal(map, rot, lx, 0, lz, BlockRole.DECK_BRICK);
                    putLocal(map, rot, lx, 1, lz, BlockRole.ROCK_ANDESITE);
                } else {
                    boolean dash = (lx == 0) && (lz != -16);
                    putLocal(map, rot, lx, 0, lz, dash ? BlockRole.ASPHALT_LINE : BlockRole.ASPHALT_DARK);
                }
                if (Math.abs(lx) <= 2 && lz >= -16) {
                    putLocal(map, rot, lx, -1, lz, BlockRole.DECK_BRICK);
                    if (lz == -15) putLocal(map, rot, lx, -2, lz, BlockRole.ROCK_STONE);
                }
            }
        }
        putLocal(map, rot, -2, -1, -18, BlockRole.RUST_BROWN);
        putLocal(map, rot, 2, -1, -18, BlockRole.RUST_ORANGE);

        // F. 2 Side broken road stubs toward diagonal Red Rocket outposts (|lx|=14..16, lz=-7..-5 -> >=14 AIR gap!)
        for (int side : new int[]{-1, 1}) {
            for (int ox = 14; ox <= 16; ox++) {
                for (int lz = -7; lz <= -5; lz++) {
                    if (ox == 16 && lz == -7) continue;
                    putLocal(map, rot, side * ox, 0, lz, lz == -6 ? BlockRole.ASPHALT_LINE : BlockRole.ASPHALT_DARK);
                    if (ox <= 15) putLocal(map, rot, side * ox, -1, lz, BlockRole.DECK_BRICK);
                }
            }
            putLocal(map, rot, side * 17, -1, -6, BlockRole.RUST_BROWN);
        }
    }

    /** Exact team spawn locations for the 4 Cardinal Vault-Tec Bases (Red, Blue, Green, Yellow). */
    public static int[][] teamSpawns() {
        return new int[][]{
            {0, BASE_Y + 1, -BASE_DIST + 2},   // Team 0 (Red, North, facing +Z)
            {0, BASE_Y + 1, BASE_DIST - 2},    // Team 1 (Blue, South, facing -Z)
            {-BASE_DIST + 2, BASE_Y + 1, 0},   // Team 2 (Green, West, facing +X)
            {BASE_DIST - 2, BASE_Y + 1, 0}     // Team 3 (Yellow, East, facing -X)
        };
    }

    /** Exact base CHEST coordinates for the 4 Vault-Tec bases (lateral edge, clear AIR above, zero door interference). */
    public static int[][] teamChestCoords() {
        return new int[][]{
            {-3, BASE_Y + 1, -BASE_DIST + 2},  // Team 0 (Red)
            {3, BASE_Y + 1, BASE_DIST - 2},    // Team 1 (Blue)
            {-BASE_DIST + 2, BASE_Y + 1, 3},   // Team 2 (Green)
            {BASE_DIST - 2, BASE_Y + 1, -3}    // Team 3 (Yellow)
        };
    }

    /** Exact base ENDER_CHEST coordinates adjacent to each CHEST (safe pair, facing toward spawn). */
    public static int[][] teamEnderChestCoords() {
        return new int[][]{
            {-3, BASE_Y + 1, -BASE_DIST + 3},  // Team 0 (Red)
            {3, BASE_Y + 1, BASE_DIST - 3},    // Team 1 (Blue)
            {-BASE_DIST + 3, BASE_Y + 1, 3},   // Team 2 (Green)
            {BASE_DIST - 3, BASE_Y + 1, -3}    // Team 3 (Yellow)
        };
    }

    /** Exact Red Rocket diamond generator coordinates (3x3 light-blue pad center, inner side). */
    public static int[][] diamondGenerators() {
        return new int[][]{
            {DIAMOND_COORD - 4, DIAMOND_Y + 1, -DIAMOND_COORD + 4},
            {-DIAMOND_COORD + 4, DIAMOND_Y + 1, DIAMOND_COORD - 4},
            {-DIAMOND_COORD + 4, DIAMOND_Y + 1, -DIAMOND_COORD + 4},
            {DIAMOND_COORD - 4, DIAMOND_Y + 1, DIAMOND_COORD - 4}
        };
    }

    /** Exact 4 Emerald generator coordinates on the Reactor Pedestal corners. */
    public static int[][] emeraldGenerators() {
        return new int[][]{
            {5, PIT_Y + 2, 5},
            {-5, PIT_Y + 2, 5},
            {-5, PIT_Y + 2, -5},
            {5, PIT_Y + 2, -5}
        };
    }
}
