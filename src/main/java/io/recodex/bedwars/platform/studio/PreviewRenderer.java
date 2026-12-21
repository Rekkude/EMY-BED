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

        // Sample the 12 edges uniformly within remaining budget
        int step = Math.max(1, (int) Math.ceil(
                ((hi.x - lo.x) + (hi.y - lo.y) + (hi.z - lo.z)) * 4.0 / Math.max(1, budget - pts.size())));
        for (int x = lo.x + step; x < hi.x && pts.size() < budget; x += step) {
            for (int y : ys) for (int z : zs) if (pts.size() < budget) pts.add(new Vec3i(x, y, z));
        }
        for (int y = lo.y + step; y < hi.y && pts.size() < budget; y += step) {
            for (int x : xs) for (int z : zs) if (pts.size() < budget) pts.add(new Vec3i(x, y, z));
        }
        for (int z = lo.z + step; z < hi.z && pts.size() < budget; z += step) {
            for (int x : xs) for (int y : ys) if (pts.size() < budget) pts.add(new Vec3i(x, y, z));
        }
        return new ArrayList<>(pts);
    }
}
