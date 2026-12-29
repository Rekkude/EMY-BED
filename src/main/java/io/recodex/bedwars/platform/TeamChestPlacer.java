package io.recodex.bedwars.platform;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Pure-Java deterministic placer for per-team base CHEST and ENDER_CHEST pairs.
 * Ensures:
 *  - Solid floor below (y - 1), AIR at y, AIR at y + 1 (clear opening on 1.8.8, 1.21.4+, Bedrock).
 *  - Convenient distance (2..6 blocks preferred, 2..8 fallback) from spawn.
 *  - Outside direct spawn -> bed corridor, >= 2 blocks from bed, >= 1 block from generator & NPCs.
 *  - Zero accidental double chests (CHEST + ENDER_CHEST side-by-side is safe!).
 *  - Facing oriented toward spawn (legacy 1.8.8 byte: 2=NORTH, 3=SOUTH, 4=WEST, 5=EAST).
 * Zero Bukkit dependencies for deterministic unit testing.
 */
public final class TeamChestPlacer {
    public enum Facing {
        NORTH(0, -1, (byte) 2),
        SOUTH(0, 1, (byte) 3),
        WEST(-1, 0, (byte) 4),
        EAST(1, 0, (byte) 5);

        public final int dx;
        public final int dz;
        public final byte legacyData;

        Facing(int dx, int dz, byte legacyData) {
            this.dx = dx;
            this.dz = dz;
            this.legacyData = legacyData;
        }
    }

    public static final class BlockPos {
        public final int x, y, z;

        public BlockPos(int x, int y, int z) {
            this.x = x;
            this.y = y;
            this.z = z;
        }

        public String key() {
            return HologramLayout.cellKey(x, y, z);
        }

        @Override
        public boolean equals(Object o) {
            if (!(o instanceof BlockPos)) return false;
            BlockPos b = (BlockPos) o;
            return x == b.x && y == b.y && z == b.z;
        }

        @Override
        public int hashCode() {
            return ((x * 31) + y) * 31 + z;
        }
    }

    public static final class Placement {
        public final BlockPos pos;
        public final Facing facing;

        public Placement(BlockPos pos, Facing facing) {
            this.pos = pos;
            this.facing = facing;
        }
    }

    public static final class PairResult {
        public final Placement chest;
        public final Placement enderChest;

        public PairResult(Placement chest, Placement enderChest) {
            this.chest = chest;
            this.enderChest = enderChest;
        }
    }

    public interface SolidProbe {
        boolean isSolid(int x, int y, int z);
        boolean isAir(int x, int y, int z);
    }

    private TeamChestPlacer() {}

    /** Computes facing direction from block (bx, bz) looking toward target (tx, tz). */
    public static Facing facingToward(double bx, double bz, double tx, double tz) {
        double dx = tx - bx;
        double dz = tz - bz;
        if (Math.abs(dx) >= Math.abs(dz)) {
            return dx >= 0 ? Facing.EAST : Facing.WEST;
        }
        return dz >= 0 ? Facing.SOUTH : Facing.NORTH;
    }

    /** Returns true if point (px, pz) lies too close to the direct segment (ax, az) -> (bx, bz). */
    public static boolean onCorridor(double px, double pz, double ax, double az, double bx, double bz, double halfWidth) {
        double vx = bx - ax, vz = bz - az;
        double lenSq = vx * vx + vz * vz;
        if (lenSq < 1e-4) return false;
        double t = ((px - ax) * vx + (pz - az) * vz) / lenSq;
        if (t < -0.1 || t > 1.1) return false;
        double cx = ax + t * vx, cz = az + t * vz;
        double dx = px - cx, dz = pz - cz;
        return (dx * dx + dz * dz) <= halfWidth * halfWidth;
    }

    private static boolean hasAdjacentChest(int x, int y, int z, Set<String> existingChests) {
        return existingChests.contains(HologramLayout.cellKey(x + 1, y, z))
                || existingChests.contains(HologramLayout.cellKey(x - 1, y, z))
                || existingChests.contains(HologramLayout.cellKey(x, y, z + 1))
                || existingChests.contains(HologramLayout.cellKey(x, y, z - 1));
    }

    private static boolean tooClose2D(int x, int z, int tx, int tz, double minDist) {
        double dx = x - tx, dz = z - tz;
        return (dx * dx + dz * dz) < (minDist * minDist);
    }

    /**
     * Finds the best valid CHEST + ENDER_CHEST pair for a team base.
     * Existing valid chest or ender chest positions are preserved when provided.
     */
    public static PairResult findPair(int sx, int sy, int sz,
                                      int bedX, int bedZ,
                                      int genX, int genZ,
                                      List<BlockPos> npcPositions,
                                      Set<String> existingChests,
                                      BlockPos keepChest,
                                      BlockPos keepEnder,
                                      SolidProbe probe) {
        Set<String> npcs = new HashSet<>();
        if (npcPositions != null) for (BlockPos n : npcPositions) if (n != null) npcs.add(n.key());
        Set<String> chests = existingChests == null ? new HashSet<>() : new HashSet<>(existingChests);
        if (keepChest != null) chests.add(keepChest.key());

        Placement pChest = keepChest != null
                ? new Placement(keepChest, facingToward(keepChest.x + 0.5, keepChest.z + 0.5, sx + 0.5, sz + 0.5))
                : null;
        Placement pEnder = keepEnder != null
                ? new Placement(keepEnder, facingToward(keepEnder.x + 0.5, keepEnder.z + 0.5, sx + 0.5, sz + 0.5))
                : null;

        if (pChest != null && pEnder != null) return new PairResult(pChest, pEnder);

        // Pass 1: preferred distance 2..6; Pass 2: relaxed 2..8
        for (int maxR : new int[]{6, 8}) {
            List<BlockPos> candidates = collectCandidates(sx, sy, sz, bedX, bedZ, genX, genZ, npcs, maxR, probe);
            // If one already exists, place the missing one right next to it if possible
            if (pChest != null && pEnder == null) {
                for (Facing f : Facing.values()) {
                    BlockPos adj = new BlockPos(pChest.pos.x + f.dx, pChest.pos.y, pChest.pos.z + f.dz);
                    if (isCandidateValid(adj, bedX, bedZ, genX, genZ, npcs, probe) && !adj.equals(pChest.pos)) {
                        pEnder = new Placement(adj, facingToward(adj.x + 0.5, adj.z + 0.5, sx + 0.5, sz + 0.5));
                        return new PairResult(pChest, pEnder);
                    }
                }
            }
            if (pEnder != null && pChest == null) {
                for (Facing f : Facing.values()) {
                    BlockPos adj = new BlockPos(pEnder.pos.x + f.dx, pEnder.pos.y, pEnder.pos.z + f.dz);
                    if (isCandidateValid(adj, bedX, bedZ, genX, genZ, npcs, probe)
                            && !hasAdjacentChest(adj.x, adj.y, adj.z, chests)
                            && !adj.equals(pEnder.pos)) {
                        pChest = new Placement(adj, facingToward(adj.x + 0.5, adj.z + 0.5, sx + 0.5, sz + 0.5));
                        return new PairResult(pChest, pEnder);
                    }
                }
            }
            // Place a fresh side-by-side pair
            if (pChest == null && pEnder == null) {
                for (BlockPos c : candidates) {
                    if (hasAdjacentChest(c.x, c.y, c.z, chests)) continue;
                    for (Facing f : Facing.values()) {
                        BlockPos e = new BlockPos(c.x + f.dx, c.y, c.z + f.dz);
                        if (!isCandidateValid(e, bedX, bedZ, genX, genZ, npcs, probe)) continue;
                        pChest = new Placement(c, facingToward(c.x + 0.5, c.z + 0.5, sx + 0.5, sz + 0.5));
                        pEnder = new Placement(e, facingToward(e.x + 0.5, e.z + 0.5, sx + 0.5, sz + 0.5));
                        return new PairResult(pChest, pEnder);
                    }
                }
            }
            // Fallback: place individually if no adjacent pair fits
            for (BlockPos c : candidates) {
                if (pChest == null && !hasAdjacentChest(c.x, c.y, c.z, chests)) {
                    pChest = new Placement(c, facingToward(c.x + 0.5, c.z + 0.5, sx + 0.5, sz + 0.5));
                    chests.add(c.key());
                } else if (pEnder == null && (pChest == null || !c.equals(pChest.pos))) {
                    pEnder = new Placement(c, facingToward(c.x + 0.5, c.z + 0.5, sx + 0.5, sz + 0.5));
                }
                if (pChest != null && pEnder != null) return new PairResult(pChest, pEnder);
            }
        }
        return new PairResult(pChest, pEnder);
    }

    private static boolean isCandidateValid(BlockPos b, int bedX, int bedZ, int genX, int genZ,
                                            Set<String> npcs, SolidProbe probe) {
        if (!probe.isSolid(b.x, b.y - 1, b.z)) return false;
        if (!probe.isAir(b.x, b.y, b.z)) return false;
        if (!probe.isAir(b.x, b.y + 1, b.z)) return false;
        if (tooClose2D(b.x, b.z, bedX, bedZ, 2.0)) return false;
        if (tooClose2D(b.x, b.z, genX, genZ, 1.0)) return false;
        if (npcs.contains(b.key())) return false;
        return true;
    }

    private static List<BlockPos> collectCandidates(int sx, int sy, int sz, int bedX, int bedZ,
                                                    int genX, int genZ, Set<String> npcs,
                                                    int maxR, SolidProbe probe) {
        List<BlockPos> list = new ArrayList<>();
        for (int dx = -maxR; dx <= maxR; dx++) {
            for (int dz = -maxR; dz <= maxR; dz++) {
                double dist = Math.sqrt(dx * dx + dz * dz);
                if (dist < 2.0 || dist > maxR) continue;
                int x = sx + dx, z = sz + dz;
                if (onCorridor(x + 0.5, z + 0.5, sx + 0.5, sz + 0.5, bedX + 0.5, bedZ + 0.5, 1.15)) continue;
                BlockPos bp = new BlockPos(x, sy, z);
                if (isCandidateValid(bp, bedX, bedZ, genX, genZ, npcs, probe)) {
                    list.add(bp);
                }
            }
        }
        list.sort((a, b) -> {
            double da = Math.abs(Math.hypot(a.x - sx, a.z - sz) - 3.5);
            double db = Math.abs(Math.hypot(b.x - sx, b.z - sz) - 3.5);
            // Prefer wall-adjacent spots slightly
            int wa = wallTouchCount(a, probe) > 0 ? 0 : 1;
            int wb = wallTouchCount(b, probe) > 0 ? 0 : 1;
            if (wa != wb) return Integer.compare(wa, wb);
            return Double.compare(da, db);
        });
        return list;
    }

    private static int wallTouchCount(BlockPos b, SolidProbe probe) {
        int c = 0;
        if (probe.isSolid(b.x + 1, b.y, b.z)) c++;
        if (probe.isSolid(b.x - 1, b.y, b.z)) c++;
        if (probe.isSolid(b.x, b.y, b.z + 1)) c++;
        if (probe.isSolid(b.x, b.y, b.z - 1)) c++;
        return c;
    }
}
