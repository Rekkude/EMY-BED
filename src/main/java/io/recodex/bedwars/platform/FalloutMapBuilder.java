package io.recodex.bedwars.platform;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Pure-Java monumental procedural generator for rx_fallout_4t ("Refugio 77", 4 teams).
 * Exact 0 / 90 / 180 / 270 deg rotational symmetry on 4 Cardinal Vault-Tec Bases
 * + 4 Diagonal Red Rocket Diamond Outposts + Monumental Central Crater & Atomic Reactor.
 *
 * CRITICAL BEDWARS RULE: NO bridges connect islands; only short broken highway stubs
 * leaving clean AIR voids >= 12 blocks between any pair of islands.
 * 100% full solid cubes (ZERO BARRIER, CARPET, WATER, LAVA, SLABS, FENCES, or PANES).
 */
public final class FalloutMapBuilder {
    public static final String ARENA_ID = "fallout_4t";
    public static final int MID_Y = 70;      // Main PvP deck level (Crater ring, Bases, Red Rocket)
    public static final int PIT_Y = 64;      // Sunken radioactive lagoon surface
    public static final int CRATER_RADIUS = 23;
    public static final int DIAMOND_COORD = 40;
    public static final int DIAMOND_Y = 70;
    public static final int DIAMOND_RADIUS = 10;
    public static final int BASE_DIST = 56;
    public static final int BASE_Y = 70;
    public static final int VOID_Y = 38;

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
        if (n < 46) return BlockRole.ROCK_STONE;
        if (n < 74) return BlockRole.ROCK_COBBLE;
        if (n < 94) return BlockRole.ROCK_ANDESITE;
        return BlockRole.STEEL_DARK;
    }

    private static BlockRole rustRingMix(int x, int y, int z) {
        int n = hash(x, y, z);
        if (n < 42) return BlockRole.RUST_ORANGE;
        if (n < 76) return BlockRole.DIRT_WASTELAND;
        if (n < 92) return BlockRole.RUST_BROWN;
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
        Map<Long, BlockSpec> map = new HashMap<>(65536);

        buildCrater(map);
        buildFourRedRockets(map);
        buildFourVaultBases(map);

        return Collections.unmodifiableList(new ArrayList<>(map.values()));
    }

    // =========================================================================
    // 1. MONUMENTAL CENTRAL CRATER (0, 48..90, 0), R = 23
    // =========================================================================
    private static void buildCrater(Map<Long, BlockSpec> map) {
        // A. Conical rocky lower hull (Y = 48..57) + industrial ribbed cylinder (Y = 58..69)
        for (int dx = -CRATER_RADIUS; dx <= CRATER_RADIUS; dx++) {
            for (int dz = -CRATER_RADIUS; dz <= CRATER_RADIUS; dz++) {
                double r = Math.hypot(dx, dz);
                if (r > CRATER_RADIUS + 0.4) continue;
                double angleDeg = Math.toDegrees(Math.atan2(dz, dx));
                if (angleDeg < 0) angleDeg += 360.0;
                // 16 vertical dark ribs spaced every 22.5 degrees
                double ribPhase = angleDeg % 22.5;
                boolean isRib = (ribPhase < 3.4 || ribPhase > 19.1);

                // Conical rocky under-hull Y = 48..57 (tapers from R=22 down to R=6)
                for (int y = 48; y <= 57; y++) {
                    double t = (double) (y - 48) / 9.0; // 0 at Y=48 -> 1 at Y=57
                    double jitter = (hash(dx, y, dz) - 50) * 0.03; // +-1.5 blocks
                    double maxR = 6.0 + t * 16.0 + jitter;
                    if (r <= maxR && (r >= maxR - 2.2 || y <= 50)) {
                        int n = hash(dx, y, dz);
                        BlockRole br = n < 45 ? BlockRole.ROCK_STONE : (n < 78 ? BlockRole.ROCK_COBBLE : BlockRole.RUST_BROWN);
                        put(map, dx, y, dz, br);
                    }
                }

                // Industrial cylinder shell Y = 58..69
                if (r >= 21.3 && r <= CRATER_RADIUS + 0.35) {
                    for (int y = 58; y <= 69; y++) {
                        BlockRole br;
                        if (isRib) {
                            br = (y == 58 || y == 64 || y == 69) ? BlockRole.STEEL_BLACK : BlockRole.STEEL_DARK;
                        } else {
                            int n = hash(dx, y, dz);
                            br = n < 50 ? BlockRole.RUST_ORANGE : (n < 80 ? BlockRole.RUST_RED : BlockRole.RUST_BROWN);
                        }
                        put(map, dx, y, dz, br);
                    }
                }

                // Solid structural sub-deck under upper combat ring (r = 16..22, Y = 68..69)
                if (r >= 15.6 && r <= 22.2) {
                    put(map, dx, 68, dz, BlockRole.RUST_BROWN);
                    put(map, dx, 69, dz, BlockRole.STEEL_DARK);
                }

                // Upper combat ring Y = 70 (r = 16..23, width 7 blocks)
                if (r >= 15.8 && r <= CRATER_RADIUS + 0.35) {
                    BlockRole top;
                    if (r >= 21.8) {
                        top = isRib ? BlockRole.STEEL_BLACK : BlockRole.STEEL_DARK;
                    } else if (r <= 16.7) {
                        top = ((dx + dz) & 1) == 0 ? BlockRole.DECK_BRICK : BlockRole.STEEL_DARK;
                    } else {
                        top = rustRingMix(dx, MID_Y, dz);
                    }
                    put(map, dx, MID_Y, dz, top);
                }

                // Inner crater bowl wall (Y = 64..69, r = 15..16)
                if (r >= 14.8 && r <= 16.2) {
                    for (int y = PIT_Y; y <= 69; y++) {
                        BlockRole wall;
                        if (y == PIT_Y) wall = BlockRole.STEEL_BLACK;
                        else if (y == 69) wall = BlockRole.STEEL_DARK;
                        else wall = (y % 2 == 0) ? BlockRole.RUST_ORANGE : (hash(dx, y, dz) < 55 ? BlockRole.RUST_RED : BlockRole.RUST_BROWN);
                        put(map, dx, y, dz, wall);
                    }
                }

                // Deep radioactive lagoons inside crater (r <= 15.2)
                if (r <= 15.2) {
                    // Bottom solid floor Y = 61
                    put(map, dx, 61, dz, BlockRole.STEEL_BLACK);
                    // Deep glow layer Y = 62
                    boolean glowNode = (Math.abs(dx) % 3 == 0 && Math.abs(dz) % 3 == 0);
                    boolean quadrantCenter = (Math.abs(Math.abs(dx) - 9) <= 1 && Math.abs(Math.abs(dz) - 9) <= 1);
                    if (quadrantCenter && Math.abs(dx) == 9 && Math.abs(dz) == 9) {
                        put(map, dx, 62, dz, BlockRole.ACID_GLOW);
                        put(map, dx, 63, dz, BlockRole.ACID_GLOW);
                    } else if (glowNode) {
                        put(map, dx, 62, dz, BlockRole.ACID_GLOW);
                        put(map, dx, 63, dz, BlockRole.ACID_GLASS_DEEP);
                    } else if (hash(dx, 62, dz) < 28) {
                        put(map, dx, 62, dz, BlockRole.EMERALD);
                        put(map, dx, 63, dz, BlockRole.ACID_GLASS_DEEP);
                    } else {
                        put(map, dx, 62, dz, BlockRole.ACID_GLASS_DEEP);
                        put(map, dx, 63, dz, BlockRole.ACID_GLASS_DEEP);
                    }
                    // Walkable flush lime radioactive glass surface Y = 64
                    put(map, dx, PIT_Y, dz, BlockRole.ACID_GLASS_TOP);
                }
            }
        }

        // Small decorative crate clusters on outer diagonal corners of upper ring (Y=71..72, clear of PvP flow)
        int[][] diagCrates = {{15, 15}, {-15, 15}, {-15, -15}, {15, -15}};
        for (int[] dc : diagCrates) {
            int cx = dc[0] + Integer.signum(dc[0]) * 1;
            int cz = dc[1] + Integer.signum(dc[1]) * 1;
            put(map, cx, MID_Y + 1, cz, BlockRole.RUST_RED);
            put(map, cx, MID_Y + 2, cz, BlockRole.RUST_ORANGE);
            put(map, cx - Integer.signum(dc[0]), MID_Y + 1, cz, BlockRole.CRATE_DARK);
        }

        // B. 4 Monumental Staircases (r=11..15, width 5) + 4 Acid Walkways (r=7..10, width 3) in Cardinals
        int[][] cardDirs = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
        for (int[] d : cardDirs) {
            int dx = d[0], dz = d[1];
            int px = -dz, pz = dx; // perpendicular

            // Staircase descending from Y=70 (r=15) to Y=66 (r=11), solid stepped blocks (0 slab/stair glitches)
            for (int step = 0; step < 5; step++) {
                int r = 15 - step;
                int stepY = MID_Y - step; // 70, 69, 68, 67, 66
                for (int w = -3; w <= 3; w++) {
                    int bx = dx * r + px * w;
                    int bz = dz * r + pz * w;
                    // Clear air headroom above staircase up to Y=73
                    for (int cy = stepY + 1; cy <= MID_Y + 3; cy++) {
                        remove(map, bx, cy, bz);
                    }
                    if (Math.abs(w) == 3) {
                        // Low dark steel side rail
                        for (int sy = PIT_Y; sy <= stepY + 1; sy++) {
                            put(map, bx, sy, bz, sy == stepY + 1 ? BlockRole.STEEL_DARK : BlockRole.DECK_BRICK);
                        }
                    } else {
                        for (int sy = PIT_Y; sy <= stepY; sy++) {
                            put(map, bx, sy, bz, sy == stepY ? BlockRole.DECK_POLISHED : BlockRole.DECK_BRICK);
                        }
                    }
                }
            }

            // Acid walkway (r=7..10, width 3, flush Y=65, no fences)
            for (int r = 7; r <= 10; r++) {
                for (int w = -1; w <= 1; w++) {
                    int bx = dx * r + px * w;
                    int bz = dz * r + pz * w;
                    put(map, bx, PIT_Y, bz, BlockRole.STEEL_BLACK);
                    put(map, bx, PIT_Y + 1, bz, Math.abs(w) == 1 ? BlockRole.STEEL_DARK : BlockRole.DECK_POLISHED);
                }
            }
        }

        // C. Reactor Pedestal ([-6..+6] x [-6..+6], chamfered corners cut, Y=64..65)
        for (int x = -6; x <= 6; x++) {
            for (int z = -6; z <= 6; z++) {
                if (Math.abs(x) == 6 && Math.abs(z) == 6) continue; // chamfered corners
                put(map, x, PIT_Y, z, BlockRole.DECK_BRICK);
                boolean perimeter = (Math.abs(x) == 6 || Math.abs(z) == 6) || (Math.abs(x) == 5 && Math.abs(z) == 5);
                if (perimeter) {
                    put(map, x, PIT_Y + 1, z, ((x + z) & 1) == 0 ? BlockRole.HAZARD_YELLOW : BlockRole.HAZARD_BLACK);
                } else if (Math.abs(x) == 4 && Math.abs(z) == 4) {
                    put(map, x, PIT_Y + 1, z, BlockRole.STEEL_IRON); // 4 Emerald generator pads
                } else {
                    put(map, x, PIT_Y + 1, z, deckMix(x, PIT_Y + 1, z));
                }
            }
        }

        // D. Monumental Atomic Reactor Tower ([-3..+3], Y=66..88 + lightning rod Y=89..90)
        // Base industrial block Y=66..70
        for (int y = 66; y <= 70; y++) {
            for (int x = -3; x <= 3; x++) {
                for (int z = -3; z <= 3; z++) {
                    int ax = Math.abs(x), az = Math.abs(z);
                    if (ax == 3 && az == 3) continue;
                    if (ax <= 2 && az <= 2) {
                        if (x == 0 && z == 0) {
                            put(map, x, y, z, (y % 2 == 0) ? BlockRole.ACID_GLOW : BlockRole.EMERALD);
                        } else if ((ax == 2 && z == 0) || (az == 2 && x == 0)) {
                            // 4 vertical glowing reactor slits
                            put(map, x, y, z, BlockRole.ACID_GLASS_TOP);
                        } else if (ax == 2 && az == 2) {
                            put(map, x, y, z, BlockRole.STEEL_BLACK);
                        } else {
                            put(map, x, y, z, hash(x, y, z) < 50 ? BlockRole.STEEL_DARK : BlockRole.RUST_BROWN);
                        }
                    } else if ((ax == 3 && az <= 1) || (az == 3 && ax <= 1)) {
                        // Cross buttresses in rust/dark steel
                        if (y <= 68 || (ax == 0 || az == 0)) {
                            put(map, x, y, z, (y == 66) ? BlockRole.STEEL_DARK : (hash(x, y, z) < 50 ? BlockRole.RUST_BROWN : BlockRole.RUST_ORANGE));
                        }
                    } else if ((ax == 2 && az == 3) || (az == 2 && ax == 3)) {
                        // 4 pairs of vertical metallic pipes rising to Y=71
                        put(map, x, y, z, BlockRole.STEEL_IRON);
                    }
                }
            }
        }
        // Top elbows of the 8 vertical pipes at Y=71
        int[][] pipeCoords = {{2, 3}, {-2, 3}, {2, -3}, {-2, -3}, {3, 2}, {-3, 2}, {3, -2}, {-3, -2}};
        for (int[] pc : pipeCoords) {
            put(map, pc[0], 71, pc[1], BlockRole.STEEL_IRON);
        }

        // Main steel reactor shaft Y=71..85 (5x5 with 2 thick diagonal hazard bands at Y=74..75 & Y=80..81)
        for (int y = 71; y <= 85; y++) {
            boolean hazardBand = (y == 74 || y == 75 || y == 80 || y == 81);
            for (int x = -2; x <= 2; x++) {
                for (int z = -2; z <= 2; z++) {
                    int ax = Math.abs(x), az = Math.abs(z);
                    if (x == 0 && z == 0) {
                        put(map, x, y, z, (y % 2 == 0) ? BlockRole.ACID_GLOW : BlockRole.ACID_GLASS_TOP);
                    } else if (hazardBand && (ax == 2 || az == 2)) {
                        put(map, x, y, z, ((x + y + z) & 1) == 0 ? BlockRole.HAZARD_YELLOW : BlockRole.HAZARD_BLACK);
                    } else if (ax == 2 && az == 2) {
                        put(map, x, y, z, BlockRole.STEEL_BLACK);
                    } else if (ax == 2 || az == 2) {
                        // Recessed dark steel lattice with glowing glimpses
                        boolean openSlit = (y % 3 == 0) && (x == 0 || z == 0);
                        put(map, x, y, z, openSlit ? BlockRole.STEEL_COAL : (hash(x, y, z) < 65 ? BlockRole.STEEL_DARK : BlockRole.RUST_BROWN));
                    } else if (y == 73 || y == 78 || y == 83) {
                        put(map, x, y, z, BlockRole.STEEL_DARK);
                    }
                }
            }
        }

        // Crown / upper chimney Y=86..88 + short antenna rod Y=89..90
        for (int y = 86; y <= 88; y++) {
            for (int x = -2; x <= 2; x++) {
                for (int z = -2; z <= 2; z++) {
                    int ax = Math.abs(x), az = Math.abs(z);
                    if (x == 0 && z == 0 && y == 86) {
                        put(map, x, y, z, BlockRole.ACID_GLOW);
                    } else if (ax == 2 || az == 2) {
                        if (y == 88 && (ax == 2 && az == 2)) {
                            put(map, x, y, z, BlockRole.STEEL_IRON);
                        } else if (y == 88 && ((x + z) & 1) == 0) {
                            put(map, x, y, z, BlockRole.STEEL_DARK);
                        } else {
                            put(map, x, y, z, (y == 87) ? BlockRole.STEEL_IRON : BlockRole.STEEL_BLACK);
                        }
                    } else if (y == 86) {
                        put(map, x, y, z, BlockRole.STEEL_DARK);
                    }
                }
            }
        }
        put(map, 2, 89, 2, BlockRole.STEEL_IRON);
        put(map, 2, 90, 2, BlockRole.STEEL_DARK);

        // E. 4 Broken Highway Stubs from Crater (r=24..27, broken rebar at r=28, width 7, Y=70)
        for (int[] d : cardDirs) {
            int dx = d[0], dz = d[1];
            int px = -dz, pz = dx;
            for (int r = 24; r <= 27; r++) {
                for (int w = -3; w <= 3; w++) {
                    // Irregular fractured asphalt tip at r=27
                    if (r == 27 && (w >= 2 || w == -3)) continue;
                    int bx = dx * r + px * w;
                    int bz = dz * r + pz * w;
                    if (Math.abs(w) == 3) {
                        // Concrete curb Y=70..71
                        put(map, bx, MID_Y, bz, BlockRole.DECK_BRICK);
                        put(map, bx, MID_Y + 1, bz, BlockRole.ROCK_ANDESITE);
                    } else {
                        boolean dash = (w == 0) && ((r % 3) != 0);
                        put(map, bx, MID_Y, bz, dash ? BlockRole.ASPHALT_LINE : BlockRole.ASPHALT_DARK);
                    }
                    // Viaduct concrete under-support Y=68..69
                    if (Math.abs(w) <= 2 && r <= 26) {
                        put(map, bx, MID_Y - 1, bz, BlockRole.DECK_BRICK);
                        if (r <= 25) put(map, bx, MID_Y - 2, bz, BlockRole.ROCK_STONE);
                    }
                }
            }
            // 2 protruding rusty broken steel rebar beams at r=28 (still leaves 13-block AIR void to Base at 42!)
            put(map, dx * 28 + px * (-2), MID_Y - 1, dz * 28 + pz * (-2), BlockRole.RUST_BROWN);
            put(map, dx * 28 + px * 1, MID_Y - 1, dz * 28 + pz * 1, BlockRole.RUST_BROWN);
        }
    }

    // =========================================================================
    // 2. 4 RED ROCKET DIAMOND OUTPOSTS AT (+-40, 70, +-40), R = 10
    // =========================================================================
    private static void buildFourRedRockets(Map<Long, BlockSpec> map) {
        int[][] diags = {{1, -1}, {-1, 1}, {-1, -1}, {1, 1}};
        for (int[] dg : diags) {
            int sx = dg[0], sz = dg[1];
            int cx = sx * DIAMOND_COORD;
            int cz = sz * DIAMOND_COORD;

            // Rocky floating island hull Y=58..69 + flat combat plaza Y=70
            for (int dx = -DIAMOND_RADIUS; dx <= DIAMOND_RADIUS; dx++) {
                for (int dz = -DIAMOND_RADIUS; dz <= DIAMOND_RADIUS; dz++) {
                    double r = Math.hypot(dx, dz);
                    if (r > DIAMOND_RADIUS + 0.35) continue;

                    // Conical rocky underside
                    int depth = (int) Math.max(2, Math.round((DIAMOND_RADIUS - r) * 0.95 + 2.5 + (hash(cx + dx, 60, cz + dz) % 3) - 1));
                    for (int y = DIAMOND_Y - depth; y < DIAMOND_Y; y++) {
                        BlockRole under = (y == DIAMOND_Y - 1 && r > DIAMOND_RADIUS - 2.0)
                            ? BlockRole.DIRT_WASTELAND
                            : rockMix(cx + dx, y, cz + dz);
                        put(map, cx + dx, y, cz + dz, under);
                    }

                    // Flat PvP surface Y = 70
                    BlockRole top;
                    if (dx == 0 && dz == 0) {
                        top = BlockRole.STEEL_IRON;
                    } else if (Math.abs(dx) <= 1 && Math.abs(dz) <= 1) {
                        top = BlockRole.GLASS_BLUE_PAD;
                        put(map, cx + dx, DIAMOND_Y - 1, cz + dz, BlockRole.ACID_GLOW);
                    } else if (Math.abs(dx) <= 2 && Math.abs(dz) <= 2) {
                        top = BlockRole.DECK_POLISHED;
                    } else if (r > DIAMOND_RADIUS - 1.5) {
                        top = (hash(cx + dx, DIAMOND_Y, cz + dz) < 55) ? BlockRole.DIRT_WASTELAND : BlockRole.RUST_BROWN;
                    } else if (Math.abs(dx) <= 1 || Math.abs(dz) <= 1) {
                        top = ((dx + dz) & 1) == 0 ? BlockRole.ASPHALT_LINE : BlockRole.ASPHALT_DARK;
                    } else {
                        top = (hash(cx + dx, DIAMOND_Y, cz + dz) < 60) ? BlockRole.ASPHALT_DARK : BlockRole.DECK_BRICK;
                    }
                    put(map, cx + dx, DIAMOND_Y, cz + dz, top);
                }
            }

            // Red Rocket gas station kiosk & cantilevered canopy on outer back corner (sx*4..sx*7, sz*4..sz*7)
            for (int ox = 3; ox <= 7; ox++) {
                for (int oz = 3; oz <= 7; oz++) {
                    int bx = cx + sx * ox;
                    int bz = cz + sz * oz;
                    if (Math.hypot(ox, oz) > DIAMOND_RADIUS - 0.5) continue;
                    // Back kiosk walls (ox >= 5, oz >= 5)
                    if ((ox == 5 || ox == 7 || oz == 5 || oz == 7) && ox >= 5 && oz >= 5) {
                        for (int y = DIAMOND_Y + 1; y <= DIAMOND_Y + 4; y++) {
                            if (ox == 5 && oz == 6 && y <= DIAMOND_Y + 2) continue; // doorway
                            BlockRole w = (y == DIAMOND_Y + 4) ? BlockRole.RED_ROCKET_RED
                                : (y == DIAMOND_Y + 3 ? BlockRole.VAULT_WHITE : BlockRole.STEEL_DARK);
                            put(map, bx, y, bz, w);
                        }
                    }
                    // Iconic Red Rocket cantilevered canopy roof Y=75 (white trim + red center)
                    boolean edge = (ox == 3 || oz == 3 || ox == 7 || oz == 7);
                    put(map, bx, DIAMOND_Y + 5, bz, edge ? BlockRole.VAULT_WHITE : BlockRole.RED_ROCKET_RED);
                }
            }
            // Support pillar & fuel pump under canopy
            for (int y = DIAMOND_Y + 1; y <= DIAMOND_Y + 4; y++) {
                put(map, cx + sx * 3, y, cz + sz * 3, (y <= DIAMOND_Y + 2) ? BlockRole.RED_ROCKET_RED : BlockRole.STEEL_IRON);
            }
            put(map, cx + sx * 4, DIAMOND_Y + 4, cz + sz * 4, BlockRole.ACID_GLOW);

            // Red Rocket iconic rocket-fin spire / radio tower rising to Y=82 on outer flank
            int tx = cx + sx * 7;
            int tz = cz + sz * 1;
            for (int y = DIAMOND_Y + 1; y <= DIAMOND_Y + 12; y++) {
                BlockRole tr = (y <= DIAMOND_Y + 3) ? BlockRole.STEEL_DARK
                    : (y <= DIAMOND_Y + 8 ? BlockRole.RUST_BROWN : BlockRole.RED_ROCKET_RED);
                put(map, tx, y, tz, tr);
                if (y <= DIAMOND_Y + 4) {
                    put(map, tx - sx, y, tz, BlockRole.STEEL_DARK);
                    put(map, tx, y, tz + sz, BlockRole.STEEL_DARK);
                } else if (y == DIAMOND_Y + 7 || y == DIAMOND_Y + 10) {
                    put(map, tx - sx, y, tz, BlockRole.RED_ROCKET_RED);
                }
            }
            put(map, tx, DIAMOND_Y + 13, tz, BlockRole.ACID_GLOW);

            // Supply crates near outer edge (clear of diamond pad)
            put(map, cx - sx * 5, DIAMOND_Y + 1, cz + sz * 4, BlockRole.CRATE_WOOD);
            put(map, cx - sx * 5, DIAMOND_Y + 2, cz + sz * 4, BlockRole.CRATE_DARK);
            put(map, cx - sx * 4, DIAMOND_Y + 1, cz + sz * 5, BlockRole.CRATE_WOOD);

            // 2 short broken road stubs (2 blocks beyond R=10 -> dist 28..29 toward neighboring Bases, >=12 AIR gap!)
            for (int s = 11; s <= 12; s++) {
                for (int w = -1; w <= 1; w++) {
                    if (s == 12 && w == 1) continue;
                    // Toward X-axis base
                    put(map, cx - sx * s, DIAMOND_Y, cz + w, w == 0 ? BlockRole.ASPHALT_LINE : BlockRole.ASPHALT_DARK);
                    put(map, cx - sx * s, DIAMOND_Y - 1, cz + w, BlockRole.DECK_BRICK);
                    // Toward Z-axis base
                    put(map, cx + w, DIAMOND_Y, cz - sz * s, w == 0 ? BlockRole.ASPHALT_LINE : BlockRole.ASPHALT_DARK);
                    put(map, cx + w, DIAMOND_Y - 1, cz - sz * s, BlockRole.DECK_BRICK);
                }
            }
        }
    }

    // =========================================================================
    // 3. 4 VAULT-TEC TEAM BASES IN THE 4 CARDINALS (0/90/180/270 deg EXACT)
    // =========================================================================
    private static void buildFourVaultBases(Map<Long, BlockSpec> map) {
        // rot 0: North (0, -56) faces +Z; rot 1: South (0, +56) faces -Z;
        // rot 2: West (-56, 0) faces +X; rot 3: East (+56, 0) faces -X.
        for (int rot = 0; rot < 4; rot++) {
            buildSingleVaultBase(map, rot);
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
        // A. Wide sculpted PvP Deck (ly = 0) + organic rocky under-cliff (ly = -1..-14)
        for (int lx = -13; lx <= 13; lx++) {
            for (int lz = -11; lz <= 12; lz++) {
                int ax = Math.abs(lx);
                // Front sculpted chamfer: |lx| + (-lz) > 19 for lz < -6
                if (lz < -6 && ax + (-lz) > 19) continue;
                // Rear mountain rounded envelope
                if (lz > 4 && Math.hypot(lx * 0.92, (lz - 4) * 1.15) > 11.5) continue;
                if (lz <= 2 && ax > 11) continue;

                // Organic rocky underside down to ly = -14
                double edgeFactor = Math.max(ax / 12.0, Math.abs(lz - 1) / 12.0);
                int maxDepth = (int) Math.max(2, Math.round((1.22 - edgeFactor) * 12.0 + (hash(lx, rot, lz) % 3) - 1));
                for (int ly = -maxDepth; ly < 0; ly++) {
                    BlockRole u = (ly == -1 && ax >= 10) ? BlockRole.DIRT_WASTELAND : rockMix(lx + rot * 17, ly, lz);
                    putLocal(map, rot, lx, ly, lz, u);
                }

                // Flat PvP deck surface (lx in [-11..+11], lz in [-11..+2])
                if (lz <= 2 && ax <= 11) {
                    boolean radTile = (ax == 6 && lz == -7) || (ax == 8 && lz == -3) || (ax == 4 && lz == -1);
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

        // B. Massive Rear Wasteland Cliff / Mountain (lz = +2..+12, lx = -13..+13, ly = 1..20)
        for (int lx = -13; lx <= 13; lx++) {
            for (int lz = 2; lz <= 12; lz++) {
                double distFromCenter = Math.hypot(lx * 0.88, (lz - 3.0) * 1.12);
                if (distFromCenter > 12.2) continue;
                int baseH = (int) Math.round(20.5 - distFromCenter * 1.15);
                int ridgeNoise = (hash(lx, 7, lz) % 3) - 1;
                int topY = Math.max(4, Math.min(20, baseH + ridgeNoise));
                // Keep rock wall solid behind Vault door (lx in [-8..+8], lz in [2..5]) up to ly=18
                if (Math.abs(lx) <= 8 && lz >= 2 && lz <= 5) {
                    topY = Math.max(topY, 18 - Math.abs(lx) / 3);
                }
                for (int ly = 1; ly <= topY; ly++) {
                    BlockRole br;
                    if (ly == topY && topY >= 8) {
                        br = (hash(lx, ly, lz) < 55) ? BlockRole.DIRT_WASTELAND : BlockRole.RUST_ORANGE;
                    } else if (ly >= topY - 1 && topY >= 10 && hash(lx, ly, lz) < 40) {
                        br = BlockRole.RUST_ORANGE;
                    } else {
                        br = rockMix(lx + rot * 31, ly, lz);
                    }
                    putLocal(map, rot, lx, ly, lz, br);
                }
            }
        }

        // Side cliff buttresses hugging the left/right edges (lx = +-11..+-13, lz = -3..+2, ly = 1..11)
        for (int side : new int[]{-1, 1}) {
            for (int ox = 11; ox <= 13; ox++) {
                for (int lz = -3; lz <= 2; lz++) {
                    int h = Math.max(2, 11 - (2 - lz) * 2 - (ox - 11) * 2 + (hash(ox * side, 3, lz) % 2));
                    for (int ly = 1; ly <= h; ly++) {
                        BlockRole br = (ly == h) ? BlockRole.DIRT_WASTELAND : rockMix(ox * side, ly, lz);
                        putLocal(map, rot, side * ox, ly, lz, br);
                    }
                }
            }
        }

        // C. EXACT 15x15 3D VAULT-TEC CIRCULAR GEAR DOOR (lx in [-7..+7], ly in [1..15], depth lz = +2, +3, +4)
        for (int row = 0; row < 15; row++) {
            int ly = 15 - row;
            String line = VAULT_DOOR_MATRIX[row];
            for (int col = 0; col < 15; col++) {
                int lx = col - 7;
                char ch = line.charAt(col);
                if (ch == '.') continue; // keep surrounding organic rock cliff intact!

                // Clear lz = +2 first so recessed parts (B, Y, M, D) have true 3D depth
                removeLocal(map, rot, lx, ly, 2);
                removeLocal(map, rot, lx, ly, 3);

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
                        // Shaded recess: AIR at lz=+2 and lz=+3, dark steel/cobble backing at lz=+4
                        putLocal(map, rot, lx, ly, 4, ((lx + ly) & 1) == 0 ? BlockRole.STEEL_DARK : BlockRole.ROCK_COBBLE);
                        break;
                    default:
                        break;
                }
            }
        }

        // D. 2 Flanking Vault-Tec Shop / Upgrade Alcoves (left lx=-10..-7, right lx=+7..+10, lz=-1..+2, ly=1..6)
        for (int side : new int[]{-1, 1}) {
            int center = side * 9; // -9 and +9
            for (int dx = -1; dx <= 2; dx++) {
                int lx = center + side * (dx - 1);
                boolean outerPillar = (dx == -1 || dx == 2);
                for (int lz = -1; lz <= 2; lz++) {
                    for (int ly = 1; ly <= 6; ly++) {
                        if (ly == 6) {
                            // White curved roof arch
                            if (!outerPillar) putLocal(map, rot, lx, ly, lz, BlockRole.VAULT_WHITE);
                        } else if (ly == 5) {
                            putLocal(map, rot, lx, ly, lz, BlockRole.VAULT_WHITE);
                        } else if (outerPillar && lz <= 1) {
                            // Blue & yellow Vault-Tec striped pillars
                            BlockRole pCol = (ly == 1 || ly == 4) ? BlockRole.VAULT_YELLOW : BlockRole.VAULT_BLUE_BRIGHT;
                            putLocal(map, rot, lx, ly, lz, (lz == 1) ? BlockRole.STEEL_DARK : pCol);
                        } else if (lz == 2) {
                            // Back wall of alcove
                            putLocal(map, rot, lx, ly, lz, BlockRole.STEEL_DARK);
                        } else if (ly == 4 && !outerPillar && lz == 0) {
                            // Overhead Sea Lantern light inside alcove
                            putLocal(map, rot, lx, ly, lz, BlockRole.ACID_GLOW);
                        } else {
                            // Clear interior air for Shop/Upgrade NPC
                            removeLocal(map, rot, lx, ly, lz);
                        }
                    }
                }
            }
        }

        // E. Front broken road stub (lz = -12..-14 -> dist 42..44 from center -> 13-block AIR gap to Crater at 28!)
        for (int lz = -12; lz >= -14; lz--) {
            for (int lx = -3; lx <= 3; lx++) {
                if (lz == -14 && (lx >= 2 || lx == -3)) continue; // jagged broken tip
                if (Math.abs(lx) == 3) {
                    putLocal(map, rot, lx, 0, lz, BlockRole.DECK_BRICK);
                    putLocal(map, rot, lx, 1, lz, BlockRole.ROCK_ANDESITE);
                } else {
                    boolean dash = (lx == 0) && (lz != -13);
                    putLocal(map, rot, lx, 0, lz, dash ? BlockRole.ASPHALT_LINE : BlockRole.ASPHALT_DARK);
                }
                if (Math.abs(lx) <= 2 && lz >= -13) {
                    putLocal(map, rot, lx, -1, lz, BlockRole.DECK_BRICK);
                }
            }
        }

        // F. 2 Side broken stubs toward the diagonal Red Rocket outposts (|lx| = 12..15, lz = -6..-4 -> >=12 AIR gap!)
        for (int side : new int[]{-1, 1}) {
            for (int ox = 12; ox <= 15; ox++) {
                for (int lz = -6; lz <= -4; lz++) {
                    if (ox == 15 && lz == -6) continue; // fractured tip
                    putLocal(map, rot, side * ox, 0, lz, lz == -5 ? BlockRole.ASPHALT_LINE : BlockRole.ASPHALT_DARK);
                    if (ox <= 14) putLocal(map, rot, side * ox, -1, lz, BlockRole.DECK_BRICK);
                }
            }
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

    /** Exact Red Rocket diamond generator coordinates on the 4 Diagonals. */
    public static int[][] diamondGenerators() {
        return new int[][]{
            {DIAMOND_COORD, DIAMOND_Y + 1, -DIAMOND_COORD},
            {-DIAMOND_COORD, DIAMOND_Y + 1, DIAMOND_COORD},
            {-DIAMOND_COORD, DIAMOND_Y + 1, -DIAMOND_COORD},
            {DIAMOND_COORD, DIAMOND_Y + 1, DIAMOND_COORD}
        };
    }

    /** Exact 4 Emerald generator coordinates on the Reactor Pedestal corners. */
    public static int[][] emeraldGenerators() {
        return new int[][]{
            {4, PIT_Y + 2, 4},
            {-4, PIT_Y + 2, 4},
            {-4, PIT_Y + 2, -4},
            {4, PIT_Y + 2, -4}
        };
    }
}
