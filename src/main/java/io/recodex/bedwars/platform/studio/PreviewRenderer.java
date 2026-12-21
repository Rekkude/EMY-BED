package io.recodex.bedwars.platform.studio;

import java.util.*;

/**
 * Budgeted wireframe and marker preview planner for Arena Studio Interactive.
 * Limits emitted points per tick so client particle rendering stays lightweight.
 */
public final class PreviewRenderer {
    public static final int MAX_POINTS_PER_TICK = 128;

    private PreviewRenderer() {}

    /**
     * Compute bounded corner and edge sample points for a cuboid region selection.
     * Never exceeds {@link #MAX_POINTS_PER_TICK}.
     */
    public static List<Vec3i> wireframePoints(RegionSelection selection, int maxPoints) {
        if (selection == null || !selection.complete()) {
            return Collections.emptyList();
        }
        int budget = Math.max(8, Math.min(MAX_POINTS_PER_TICK, maxPoints));
        Vec3i lo = selection.min();
        Vec3i hi = selection.max();
        Set<Vec3i> pts = new LinkedHashSet<>();

        // Always emit the 8 corners first
        int[] xs = {lo.x, hi.x};
        int[] ys = {lo.y, hi.y};
        int[] zs = {lo.z, hi.z};
        for (int x : xs) for (int y : ys) for (int z : zs) pts.add(new Vec3i(x, y, z));

        // Sample the 12 edges uniformly within remaining budget using safe long arithmetic
        long span = ((long) hi.x - lo.x) + ((long) hi.y - lo.y) + ((long) hi.z - lo.z);
        long remaining = Math.max(1, budget - pts.size());
        long step = Math.max(1L, (long) Math.ceil((span * 4.0) / remaining));
        for (long x = (long) lo.x + step; x < hi.x && pts.size() < budget; x += step) {
            for (int y : ys) for (int z : zs) if (pts.size() < budget) pts.add(new Vec3i((int) x, y, z));
        }
        for (long y = (long) lo.y + step; y < hi.y && pts.size() < budget; y += step) {
            for (int x : xs) for (int z : zs) if (pts.size() < budget) pts.add(new Vec3i(x, (int) y, z));
        }
        for (long z = (long) lo.z + step; z < hi.z && pts.size() < budget; z += step) {
            for (int x : xs) for (int y : ys) if (pts.size() < budget) pts.add(new Vec3i(x, y, (int) z));
        }
        return new ArrayList<>(pts);
    }
}
