package io.recodex.bedwars.platform;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Queue;
import java.util.Set;

/**
 * Pure-Java BFS contour builder that computes non-destructive invisible BARRIER
 * coordinates around any prelobby platform without altering decorative blocks.
 * Zero Bukkit dependencies: 1.8.8, 1.21.4, 26.x, and Bedrock/Geyser safe.
 */
public final class PrelobbyBorderBuilder {
    public static final int DEFAULT_WALL_HEIGHT = 3;
    public static final int DEFAULT_MAX_ITERATIONS = 4096;
    public static final int DEFAULT_RADIUS_LIMIT = 24;

    public static final class Coord {
        public final int x;
        public final int y;
        public final int z;

        public Coord(int x, int y, int z) {
            this.x = x;
            this.y = y;
            this.z = z;
        }

        @Override
        public boolean equals(Object o) {
            if (this == o) return true;
            if (!(o instanceof Coord)) return false;
            Coord c = (Coord) o;
            return x == c.x && y == c.y && z == c.z;
        }

        @Override
        public int hashCode() {
            int h = x * 31 + y;
            return h * 31 + z;
        }
    }

    public interface BlockQuery {
        boolean isAir(int x, int y, int z);
        boolean isSolidFloor(int x, int y, int z);
        boolean isCarpet(int x, int y, int z);
    }

    private static final int[][] CARDINALS = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
    private static final int[][] DIAGONALS = {{1, 1}, {1, -1}, {-1, 1}, {-1, -1}};

    private PrelobbyBorderBuilder() {}

    /** True if standing at (x, standY, z) has a solid floor (or carpet on solid) directly below. */
    public static boolean isWalkableAt(BlockQuery q, int x, int standY, int z) {
        if (q.isSolidFloor(x, standY - 1, z)) return true;
        return q.isCarpet(x, standY, z) && q.isSolidFloor(x, standY - 1, z);
    }

    /** Finds a walkable standY in [baseY-1, baseY+1], or Integer.MIN_VALUE if none (void/drop >= 2). */
    public static int findWalkableY(BlockQuery q, int x, int baseY, int z) {
        if (isWalkableAt(q, x, baseY, z)) return baseY;
        if (isWalkableAt(q, x, baseY + 1, z)) return baseY + 1;
        if (isWalkableAt(q, x, baseY - 1, z)) return baseY - 1;
        return Integer.MIN_VALUE;
    }

    /**
     * Computes exact AIR cells to fill with BARRIER along the outer contour of a prelobby.
     * Never returns any non-AIR cell, preserving 100% of decorative blocks.
     */
    public static List<Coord> computeContourBarriers(BlockQuery q, int spawnX, int spawnY, int spawnZ,
                                                     int radiusLimit, int wallHeight, int maxIterations) {
        if (q == null || wallHeight <= 0 || maxIterations <= 0) return new ArrayList<>();
        int startY = findWalkableY(q, spawnX, spawnY, spawnZ);
        if (startY == Integer.MIN_VALUE) return new ArrayList<>();

        Queue<Coord> queue = new ArrayDeque<>();
        Set<Long> visitedXZ = new HashSet<>();
        Set<Coord> barriers = new HashSet<>();

        queue.add(new Coord(spawnX, startY, spawnZ));
        visitedXZ.add(packXZ(spawnX, spawnZ));

        int iterations = 0;
        while (!queue.isEmpty() && iterations < maxIterations) {
            Coord cur = queue.poll();
            iterations++;

            for (int[] d : CARDINALS) {
                int nx = cur.x + d[0];
                int nz = cur.z + d[1];
                if (Math.abs(nx - spawnX) > radiusLimit || Math.abs(nz - spawnZ) > radiusLimit) continue;
                int ny = findWalkableY(q, nx, cur.y, nz);
                if (ny != Integer.MIN_VALUE) {
                    long key = packXZ(nx, nz);
                    if (visitedXZ.add(key)) {
                        queue.add(new Coord(nx, ny, nz));
                    }
                } else {
                    addBarrierColumn(q, nx, cur.y, nz, wallHeight, barriers);
                }
            }

            // Also guard diagonal outer corners to prevent sprint-jump diagonal escapes
            for (int[] d : DIAGONALS) {
                int nx = cur.x + d[0];
                int nz = cur.z + d[1];
                if (Math.abs(nx - spawnX) > radiusLimit || Math.abs(nz - spawnZ) > radiusLimit) continue;
                int ny = findWalkableY(q, nx, cur.y, nz);
                if (ny == Integer.MIN_VALUE) {
                    addBarrierColumn(q, nx, cur.y, nz, wallHeight, barriers);
                }
            }
        }
        return new ArrayList<>(barriers);
    }

    private static void addBarrierColumn(BlockQuery q, int x, int standY, int z, int wallHeight, Set<Coord> out) {
        for (int dy = 0; dy < wallHeight; dy++) {
            int y = standY + dy;
            if (!q.isAir(x, y, z)) break; // never overwrite decorative blocks or roofs
            out.add(new Coord(x, y, z));
        }
    }

    private static long packXZ(int x, int z) {
        return (((long) x) << 32) ^ (z & 0xffffffffL);
    }
}
