package io.recodex.bedwars.platform;

import java.util.Random;
import org.bukkit.Bukkit;
import org.bukkit.Location;
import org.bukkit.Material;
import org.bukkit.World;
import org.bukkit.block.Block;

/**
 * Clean-room isometric Backrooms Level 0 builder for arena `backrooms_4t`.
 * Matches the target 3D cutaway render with NO pre-built bridges, real bridging
 * distance (~18-22 blocks void), 4 separate Diamond islands, and 1.8.8 fallback.
 */
public final class BackroomsBuilder {
    public static final int FLOOR_Y = 64;
    public static final int MID_RADIUS = 18;
    public static final int BASE_DIST = 46;
    public static final int DIAMOND_OFFSET = 28;

    private BackroomsBuilder() {}

    public static final class BuildSummary {
        public int birchLogCount;
        public int totalBlocks;
        public int wallBlocks;
        public int columnBlocks;
        public int ceilingBlocks;
        public final String midCoord = "(0, " + FLOOR_Y + ", 0) r=" + MID_RADIUS;
        public final String[] baseCoords = {
                "(0, " + FLOOR_Y + ", " + BASE_DIST + ") Rojo",
                "(" + BASE_DIST + ", " + FLOOR_Y + ", 0) Azul",
                "(0, " + FLOOR_Y + ", -" + BASE_DIST + ") Verde",
                "(-" + BASE_DIST + ", " + FLOOR_Y + ", 0) Amarillo"
        };
        public final String[] diamondCoords = {
                "(" + DIAMOND_OFFSET + ", " + FLOOR_Y + ", " + DIAMOND_OFFSET + ")",
                "(" + DIAMOND_OFFSET + ", " + FLOOR_Y + ", -" + DIAMOND_OFFSET + ")",
                "(-" + DIAMOND_OFFSET + ", " + FLOOR_Y + ", -" + DIAMOND_OFFSET + ")",
                "(-" + DIAMOND_OFFSET + ", " + FLOOR_Y + ", " + DIAMOND_OFFSET + ")"
        };
    }

    private static Material mat(String modern, String legacy) {
        Material m = Studio.material(modern, legacy);
        return m != null ? m : Material.STONE;
    }

    private static void set(World w, int x, int y, int z, Material m, BuildSummary s) {
        Block b = w.getBlockAt(x, y, z);
        b.setType(m, false);
        s.totalBlocks++;
    }

    private static void setData(World w, int x, int y, int z, String blockDataStr, Material fallback, BuildSummary s) {
        Block b = w.getBlockAt(x, y, z);
        try {
            Class<?> bdCls = Class.forName("org.bukkit.block.data.BlockData");
            Object data = Bukkit.class.getMethod("createBlockData", String.class).invoke(null, blockDataStr);
            Block.class.getMethod("setBlockData", bdCls, boolean.class).invoke(b, data, Boolean.FALSE);
        } catch (Throwable ignored) {
            b.setType(fallback, false);
        }
        s.totalBlocks++;
    }

    private static void setWall(World w, int x, int y, int z, Random rng, boolean isCol, BuildSummary s) {
        Material m;
        int r = rng.nextInt(10);
        if (r < 4) m = mat("CUT_SANDSTONE", "SANDSTONE");
        else if (r < 7) m = mat("SANDSTONE", "SANDSTONE");
        else m = mat("STRIPPED_BAMBOO_BLOCK", "SANDSTONE");
        set(w, x, y, z, m, s);
        if (isCol) s.columnBlocks++; else s.wallBlocks++;
    }

    private static Material carpetMat(Random rng) {
        int r = rng.nextInt(20);
        if (r < 7) return mat("SANDSTONE", "SANDSTONE");
        if (r < 14) return mat("SMOOTH_SANDSTONE", "SANDSTONE");
        if (r < 18) return mat("BIRCH_PLANKS", "WOOD");
        return r == 18 ? mat("STRIPPED_OAK_WOOD", "WOOD") : mat("LIGHT_GRAY_TERRACOTTA", "STAINED_CLAY");
    }

    private static Material coneRock(Random rng) {
        int r = rng.nextInt(10);
        if (r < 4) return Material.STONE;
        if (r < 7) return Material.COBBLESTONE;
        if (r < 9) return mat("ANDESITE", "STONE");
        return mat("DEEPSLATE", "COBBLESTONE");
    }

    private static Material rimDirt(Random rng) {
        int r = rng.nextInt(3);
        if (r == 0) return Material.DIRT;
        if (r == 1) return mat("BROWN_TERRACOTTA", "STAINED_CLAY");
        return mat("COARSE_DIRT", "DIRT");
    }

    private static Material ceilingTile(int x, int z) {
        int p = Math.floorMod(x, 2) + Math.floorMod(z, 2);
        if (p == 0) return mat("POLISHED_DIORITE", "STONE");
        if (p == 1) return mat("SMOOTH_SANDSTONE_SLAB", "STONE");
        return mat("LIGHT_GRAY_CONCRETE", "QUARTZ_BLOCK");
    }

    /** Clears the full arena build volume (including legacy Y=120 studio islands) before reconstructing. */
    public static void clearVolume(World w) {
        int minX = -64, maxX = 64, minZ = -64, maxZ = 64, minY = 30, maxY = 140;
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                if (!w.getChunkAt(x >> 4, z >> 4).isLoaded()) w.getChunkAt(x >> 4, z >> 4).load(true);
                for (int y = minY; y <= maxY; y++) {
                    Block b = w.getBlockAt(x, y, z);
                    if (b.getType() != Material.AIR) b.setType(Material.AIR, false);
                }
            }
        }
    }

    private static void buildUndersideCircle(World w, int cx, int cz, int radius, Random rng, BuildSummary s) {
        // Damp carpet floor (Y = FLOOR_Y) + irregular dirt rim (Y = FLOOR_Y - 1)
        for (int dx = -radius; dx <= radius; dx++) {
            for (int dz = -radius; dz <= radius; dz++) {
                double d = Math.sqrt(dx * dx + dz * dz);
                if (d > radius + (rng.nextDouble() - 0.5) * 0.6) continue;
                set(w, cx + dx, FLOOR_Y, cz + dz, carpetMat(rng), s);
                set(w, cx + dx, FLOOR_Y - 1, cz + dz, rimDirt(rng), s);
            }
        }
        // Tapered rocky floating cone below
        int depth = Math.max(4, (radius * 2) / 3);
        for (int dy = 2; dy <= depth; dy++) {
            double frac = 1.0 - ((double) (dy - 1) / depth);
            double layerR = radius * Math.pow(frac, 0.75);
            for (int dx = -(int) Math.ceil(layerR + 1); dx <= (int) Math.ceil(layerR + 1); dx++) {
                for (int dz = -(int) Math.ceil(layerR + 1); dz <= (int) Math.ceil(layerR + 1); dz++) {
                    double d = Math.sqrt(dx * dx + dz * dz);
                    if (d <= layerR + (rng.nextDouble() - 0.5) * 0.9) {
                        set(w, cx + dx, FLOOR_Y - dy, cz + dz, coneRock(rng), s);
                    }
                }
            }
        }
    }

    private static void buildVentGenerator(World w, int gx, int gz, Material coreMat, BuildSummary s) {
        set(w, gx, FLOOR_Y, gz, coreMat, s);
        for (int dx = -1; dx <= 1; dx++) {
            for (int dz = -1; dz <= 1; dz++) {
                if (dx == 0 && dz == 0) continue;
                setData(w, gx + dx, FLOOR_Y, gz + dz, "minecraft:iron_trapdoor[facing=north,half=top,open=false]", mat("IRON_TRAPDOOR", "IRON_PLATE"), s);
            }
        }
    }

    private static void buildMidColumn(World w, int cx, int cz, Random rng, BuildSummary s) {
        // 2x2 square wallpaper pillar, height 7 (Y = 65..71)
        Material baseMold = mat("OAK_PLANKS", "WOOD");
        for (int dx = 0; dx <= 1; dx++) {
            for (int dz = 0; dz <= 1; dz++) {
                set(w, cx + dx, FLOOR_Y + 1, cz + dz, baseMold, s);
                s.columnBlocks++;
                for (int y = FLOOR_Y + 2; y <= FLOOR_Y + 7; y++) {
                    setWall(w, cx + dx, y, cz + dz, rng, true, s);
                }
            }
        }
        // Thin 1-block thick floating false office ceiling (Y = 72, cross/rounded 6x6)
        Material seaLantern = mat("SEA_LANTERN", "GLOWSTONE");
        for (int dx = -2; dx <= 3; dx++) {
            for (int dz = -2; dz <= 3; dz++) {
                boolean corner = (dx == -2 || dx == 3) && (dz == -2 || dz == 3);
                if (corner) continue;
                boolean isLight = (dx == 0 && dz == -1) || (dx == 1 && dz == 2);
                set(w, cx + dx, FLOOR_Y + 8, cz + dz, isLight ? seaLantern : ceilingTile(cx + dx, cz + dz), s);
                s.ceilingBlocks++;
            }
        }
        // Hanging horizontal fluorescent bar (Y = 70) held by 2 vertical chains (Y = 71) in open air (gap from pillar!)
        boolean modernEndRod = Studio.material("END_ROD", "END_ROD") != null;
        Material chainMat = mat("CHAIN", "IRON_FENCE");
        if (modernEndRod) {
            set(w, cx - 1, FLOOR_Y + 7, cz + 3, chainMat, s);
            set(w, cx + 2, FLOOR_Y + 7, cz + 3, chainMat, s);
            for (int lx = cx - 1; lx <= cx + 2; lx++) {
                setData(w, lx, FLOOR_Y + 6, cz + 3, "minecraft:end_rod[facing=east]", seaLantern, s);
            }
        } else {
            set(w, cx - 1, FLOOR_Y + 7, cz + 3, chainMat, s);
            set(w, cx + 2, FLOOR_Y + 7, cz + 3, chainMat, s);
            for (int lx = cx; lx <= cx + 1; lx++) {
                set(w, lx, FLOOR_Y + 6, cz + 3, seaLantern, s);
            }
        }
    }

    /** Builds one cutaway Backrooms Level 0 base island facing Mid (dx/dz toward center). */
    private static void buildBaseIsland(World w, int cx, int cz, int dirX, int dirZ, int team, Random rng, BuildSummary s) {
        // Basis: fwd points toward Mid, right is perpendicular
        int fx = dirX, fz = dirZ;
        int rx = -fz, rz = fx;
        // Floor 11x11 (local f in -5..5, r in -5..5) + tapered rocky cone below
        for (int f = -5; f <= 5; f++) {
            for (int r = -5; r <= 5; r++) {
                int wx = cx + fx * f + rx * r;
                int wz = cz + fz * f + rz * r;
                set(w, wx, FLOOR_Y, wz, carpetMat(rng), s);
                set(w, wx, FLOOR_Y - 1, wz, rimDirt(rng), s);
            }
        }
        // Small clean 2x2 exit ledge facing Mid (NO bridge!)
        for (int f = 6; f <= 7; f++) {
            for (int r = 0; r <= 1; r++) {
                int wx = cx + fx * f + rx * r;
                int wz = cz + fz * f + rz * r;
                set(w, wx, FLOOR_Y, wz, mat("SMOOTH_SANDSTONE", "SANDSTONE"), s);
                set(w, wx, FLOOR_Y - 1, wz, rimDirt(rng), s);
            }
        }
        // Underside cone under base
        for (int dy = 2; dy <= 7; dy++) {
            double rad = 5.5 * (1.0 - (dy - 1.0) / 7.5);
            for (int f = -5; f <= 5; f++) {
                for (int r = -5; r <= 5; r++) {
                    if (Math.sqrt(f * f + r * r) <= rad + (rng.nextDouble() - 0.5) * 0.6) {
                        int wx = cx + fx * f + rx * r;
                        int wz = cz + fz * f + rz * r;
                        set(w, wx, FLOOR_Y - dy, wz, coneRock(rng), s);
                    }
                }
            }
        }
        Material baseMold = mat("OAK_PLANKS", "WOOD");
        // Back wall (f = -5, r = -5..5), height 5 (Y = 65..69)
        for (int r = -5; r <= 5; r++) {
            int wx = cx + fx * (-5) + rx * r;
            int wz = cz + fz * (-5) + rz * r;
            set(w, wx, FLOOR_Y + 1, wz, baseMold, s);
            s.wallBlocks++;
            for (int y = FLOOR_Y + 2; y <= FLOOR_Y + 5; y++) setWall(w, wx, y, wz, rng, false, s);
        }
        // Right side wall (r = 5, f = -4..4) - full length
        for (int f = -4; f <= 4; f++) {
            int wx = cx + fx * f + rx * 5;
            int wz = cz + fz * f + rz * 5;
            set(w, wx, FLOOR_Y + 1, wz, baseMold, s);
            s.wallBlocks++;
            for (int y = FLOOR_Y + 2; y <= FLOOR_Y + 5; y++) setWall(w, wx, y, wz, rng, false, s);
        }
        // Left side wall (r = -5, f = -4..1) - half cutaway for visibility & PvP
        for (int f = -4; f <= 1; f++) {
            int wx = cx + fx * f + rx * (-5);
            int wz = cz + fz * f + rz * (-5);
            set(w, wx, FLOOR_Y + 1, wz, baseMold, s);
            s.wallBlocks++;
            for (int y = FLOOR_Y + 2; y <= FLOOR_Y + 5; y++) setWall(w, wx, y, wz, rng, false, s);
        }
        // Partial flat office ceiling (1 block thick, Y = 70) covering rear half (f = -5..0)
        Material seaLantern = mat("SEA_LANTERN", "GLOWSTONE");
        for (int f = -5; f <= 0; f++) {
            for (int r = -5; r <= 5; r++) {
                int wx = cx + fx * f + rx * r;
                int wz = cz + fz * f + rz * r;
                boolean isLight = (f == -2 || f == -3) && (r == -2 || r == 2);
                set(w, wx, FLOOR_Y + 6, wz, isLight ? seaLantern : ceilingTile(wx, wz), s);
                s.ceilingBlocks++;
            }
        }
        // Hanging cables & interior horizontal fluorescent lamp
        Material chainMat = mat("CHAIN", "IRON_FENCE");
        set(w, cx + fx * (-3) + rx * (-3), FLOOR_Y + 5, cz + fz * (-3) + rz * (-3), chainMat, s);
        set(w, cx + fx * (-3) + rx * 3, FLOOR_Y + 5, cz + fz * (-3) + rz * 3, mat("DARK_OAK_FENCE", "FENCE"), s);
        boolean modernEndRod = Studio.material("END_ROD", "END_ROD") != null;
        for (int r = -1; r <= 1; r++) {
            int wx = cx + fx * (-1) + rx * r;
            int wz = cz + fz * (-1) + rz * r;
            if (modernEndRod) setData(w, wx, FLOOR_Y + 5, wz, "minecraft:end_rod[facing=east]", seaLantern, s);
            else set(w, wx, FLOOR_Y + 5, wz, seaLantern, s);
        }
        // Decorative low oak_planks defense row in front of bed (left side)
        Material oakPlanks = mat("OAK_PLANKS", "WOOD");
        for (int f = 0; f <= 3; f++) {
            set(w, cx + fx * f + rx * (-2), FLOOR_Y + 1, cz + fz * f + rz * (-2), oakPlanks, s);
        }
        // Shop corner: chest + crafting table + furnace (near rear-right)
        set(w, cx + fx * (-4) + rx * 3, FLOOR_Y + 1, cz + fz * (-4) + rz * 3, Material.CHEST, s);
        set(w, cx + fx * (-4) + rx * 2, FLOOR_Y + 1, cz + fz * (-4) + rz * 2, mat("CRAFTING_TABLE", "WORKBENCH"), s);
        set(w, cx + fx * (-4) + rx * 1, FLOOR_Y + 1, cz + fz * (-4) + rz * 1, Material.FURNACE, s);
        // Ambient isolated box near center-front
        set(w, cx + fx * 1 + rx * 1, FLOOR_Y + 1, cz + fz * 1 + rz * 1, mat("CRAFTING_TABLE", "WORKBENCH"), s);
    }

    private static void buildDiamondIsland(World w, int cx, int cz, Random rng, BuildSummary s) {
        buildUndersideCircle(w, cx, cz, 3, rng, s);
        buildVentGenerator(w, cx, cz, Material.DIAMOND_BLOCK, s);
        // Broken yellow corner wall fragment + protruding iron bar + floor light
        setWall(w, cx + 2, FLOOR_Y + 1, cz + 2, rng, false, s);
        setWall(w, cx + 2, FLOOR_Y + 2, cz + 2, rng, false, s);
        setWall(w, cx + 1, FLOOR_Y + 1, cz + 2, rng, false, s);
        set(w, cx + 2, FLOOR_Y + 3, cz + 2, mat("IRON_BARS", "IRON_FENCE"), s);
        set(w, cx - 2, FLOOR_Y, cz - 2, mat("SEA_LANTERN", "GLOWSTONE"), s);
    }

    /** Rebuilds the entire `backrooms_4t` arena and updates its `Arena` markers. */
    public static BuildSummary rebuild(Arena a) throws java.io.IOException {
        World w = a.world;
        BuildSummary s = new BuildSummary();
        Random rng = new Random(20261226L);
        clearVolume(w);

        // 1. Mid floating circular island (r=18 at 0,64,0)
        buildUndersideCircle(w, 0, 0, MID_RADIUS, rng, s);
        // 6 Level 0 columns in a balanced ring around Mid
        int[][] cols = {{9, 0}, {-9, 0}, {5, 8}, {-5, 8}, {5, -8}, {-5, -8}};
        for (int[] c : cols) buildMidColumn(w, c[0], c[1], rng, s);
        // Clean recessed Emerald generator at (0, 64, 0)
        buildVentGenerator(w, 0, 0, Material.EMERALD_BLOCK, s);

        // 2. 4 Cutaway Base islands (real bridging void ~21 blocks to Mid!)
        int[][] bases = {{0, BASE_DIST, 0, -1}, {BASE_DIST, 0, -1, 0}, {0, -BASE_DIST, 0, 1}, {-BASE_DIST, 0, 1, 0}};
        String[] bedColors = {"RED_BED", "BLUE_BED", "LIME_BED", "YELLOW_BED"};
        io.recodex.bedwars.platform.defense.SmartDefense.Facing[] facings = {
                io.recodex.bedwars.platform.defense.SmartDefense.Facing.NORTH,
                io.recodex.bedwars.platform.defense.SmartDefense.Facing.WEST,
                io.recodex.bedwars.platform.defense.SmartDefense.Facing.SOUTH,
                io.recodex.bedwars.platform.defense.SmartDefense.Facing.EAST
        };
        for (int i = 0; i < 4; i++) {
            int cx = bases[i][0], cz = bases[i][1], fx = bases[i][2], fz = bases[i][3];
            int rx = -fz, rz = fx;
            buildBaseIsland(w, cx, cz, fx, fz, i, rng, s);
            a.spawn[i] = new Location(w, cx + 0.5, FLOOR_Y + 1.0, cz + 0.5, (float) (i * 90), 0f);
            a.generator[i] = new Location(w, cx - fx * 3 + 0.5, FLOOR_Y + 1.0, cz - fz * 3 + 0.5);
            Block bedFoot = w.getBlockAt(cx + fx * 1 + rx * (-3), FLOOR_Y + 1, cz + fz * 1 + rz * (-3));
            a.anchor[i] = bedFoot.getLocation();
            a.beds[i] = new ClassicBed(bedFoot, facings[i], mat(bedColors[i], "BED_BLOCK"));
            try { a.beds[i].restore(); } catch (Throwable ignored) {}
        }

        // 3. 4 separate Diamond islands (no bridges!)
        int[][] dias = {{DIAMOND_OFFSET, DIAMOND_OFFSET}, {DIAMOND_OFFSET, -DIAMOND_OFFSET}, {-DIAMOND_OFFSET, -DIAMOND_OFFSET}, {-DIAMOND_OFFSET, DIAMOND_OFFSET}};
        for (int i = 0; i < 4; i++) {
            buildDiamondIsland(w, dias[i][0], dias[i][1], rng, s);
            if (a.diamonds != null && i < a.diamonds.length) {
                a.diamonds[i] = new Location(w, dias[i][0] + 0.5, FLOOR_Y + 1.0, dias[i][1] + 0.5);
            }
        }

        a.relay = new Location(w, 0.5, FLOOR_Y + 1.0, 0.5);
        a.floor = 38;
        a.radius = 80;
        a.mode = io.recodex.bedwars.core.Match.Mode.CLASSIC;
        a.physicalEconomy = true;

        // World atmosphere (noon, no weather, no daylight cycle)
        w.setTime(6000L);
        w.setStorm(false);
        w.setThundering(false);
        try { w.getClass().getMethod("setGameRuleValue", String.class, String.class).invoke(w, "doDaylightCycle", "false"); } catch (Throwable ignored) {}
        try { w.getClass().getMethod("setGameRuleValue", String.class, String.class).invoke(w, "doWeatherCycle", "false"); } catch (Throwable ignored) {}

        // Apply custom biome `emybed:backrooms_level0` in tiled <=32768-block slices (1.21.4+, safe fallback on 1.8.8)
        try {
            for (int bx = -64; bx < 64; bx += 16) {
                for (int bz = -64; bz < 64; bz += 16) {
                    String cmd = "execute in minecraft:" + w.getName()
                            + " run fillbiome " + bx + " 32 " + bz + " " + (bx + 15) + " 95 " + (bz + 15)
                            + " emybed:backrooms_level0";
                    Bukkit.dispatchCommand(Bukkit.getConsoleSender(), cmd);
                }
            }
        } catch (Throwable ignored) {}

        a.save();
        w.save();
        return s;
    }

    /** Scans the REAL live loaded world for forbidden blocks, beds, generators, bridges & biomes. */
    public static java.util.List<String> auditLiveWorld(World w) {
        int birchLog = 0, netherBricks = 0, blackWool = 0, yellowWool = 0, redWool = 0, stoneBricks = 0;
        int emeralds = 0, diamonds = 0, bedHalves = 0, ironTrapdoors = 0, bridgeBlocks = 0, endRods = 0;
        int midCeilingBlocksY72 = 0, midCeilingAboveY73 = 0;
        for (int x = -60; x <= 60; x++) {
            for (int z = -60; z <= 60; z++) {
                if (!w.getChunkAt(x >> 4, z >> 4).isLoaded()) w.getChunkAt(x >> 4, z >> 4).load(false);
                double distMid = Math.sqrt(x * x + z * z);
                boolean inBridgeGapMid = distMid > 19.5 && distMid < 38.0
                        && (Math.abs(x) <= 2 || Math.abs(z) <= 2);
                for (int y = 40; y <= 135; y++) {
                    Material m = w.getBlockAt(x, y, z).getType();
                    if (m == Material.AIR) continue;
                    String n = m.name();
                    if ("BIRCH_LOG".equals(n)) birchLog++;
                    else if ("NETHER_BRICKS".equals(n) || "NETHER_BRICK".equals(n)) netherBricks++;
                    else if ("BLACK_WOOL".equals(n)) blackWool++;
                    else if ("YELLOW_WOOL".equals(n)) yellowWool++;
                    else if ("RED_WOOL".equals(n)) redWool++;
                    else if (n.contains("STONE_BRICK")) stoneBricks++;
                    else if (m == Material.EMERALD_BLOCK) emeralds++;
                    else if (m == Material.DIAMOND_BLOCK) diamonds++;
                    else if (n.endsWith("_BED") || "BED_BLOCK".equals(n)) bedHalves++;
                    else if ("IRON_TRAPDOOR".equals(n)) ironTrapdoors++;
                    else if ("END_ROD".equals(n)) endRods++;
                    if (inBridgeGapMid && y >= 62 && y <= 66) bridgeBlocks++;
                    if (distMid <= 16.0 && y == 72) midCeilingBlocksY72++;
                    if (distMid <= 16.0 && y >= 73) midCeilingAboveY73++;
                }
            }
        }
        java.util.List<String> out = new java.util.ArrayList<>();
        out.add("AUDIT_BLOCKS birch_log=" + birchLog + " nether_bricks=" + netherBricks
                + " black_wool=" + blackWool + " yellow_wool=" + yellowWool + " red_wool=" + redWool
                + " stone_bricks=" + stoneBricks);
        out.add("AUDIT_OBJ emeralds=" + emeralds + " diamonds=" + diamonds
                + " beds=" + (bedHalves / 2) + " (halves=" + bedHalves + ") iron_trapdoors=" + ironTrapdoors
                + " end_rods=" + endRods);
        out.add("AUDIT_BRIDGES mid_to_base_gap_blocks=" + bridgeBlocks
                + " mid_ceil_y72=" + midCeilingBlocksY72 + " mid_above_y73=" + midCeilingAboveY73);
        int[][] probe = {{0, 64, 0}, {0, 64, 46}, {46, 64, 0}, {0, 64, -46}, {-46, 64, 0}};
        StringBuilder bs = new StringBuilder("AUDIT_BIOMES");
        for (int[] p : probe) {
            String bn = "unknown";
            try {
                Object bio = w.getClass().getMethod("getBiome", int.class, int.class, int.class).invoke(w, p[0], p[1], p[2]);
                bn = bio == null ? "null" : bio.toString();
            } catch (Throwable ignored) {}
            bs.append(" (").append(p[0]).append(",").append(p[2]).append(")=").append(bn);
        }
        out.add(bs.toString());
        return out;
    }
}
