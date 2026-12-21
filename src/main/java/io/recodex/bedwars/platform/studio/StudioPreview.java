package io.recodex.bedwars.platform.studio;

import java.util.*;

/**
 * Dry-run preview diff computed strictly in memory without modifying the world.
 * Allows admins to inspect exact block changes and bounding box before applying.
 */
public final class StudioPreview {
    public static final class Diff {
        public final Map<Vec3i, String> changes;
        public final Vec3i minBound;
        public final Vec3i maxBound;
        public final int unchangedCount;

        Diff(Map<Vec3i, String> changes, Vec3i minBound, Vec3i maxBound, int unchangedCount) {
            this.changes = Collections.unmodifiableMap(changes);
            this.minBound = minBound;
            this.maxBound = maxBound;
            this.unchangedCount = unchangedCount;
        }

        public int changeCount() { return changes.size(); }
    }

    private StudioPreview() {}

    /**
     * Compute a non-destructive diff between an existing snapshot map and target blueprint blocks.
     * Unchanged blocks are skipped so actual application budgets stay minimal.
     */
    public static Diff compute(Map<Vec3i, String> currentSnapshot, ArenaBlueprint target) {
        Map<Vec3i, String> diff = new LinkedHashMap<>();
        int unchanged = 0;
        int minX = Integer.MAX_VALUE, minY = Integer.MAX_VALUE, minZ = Integer.MAX_VALUE;
        int maxX = Integer.MIN_VALUE, maxY = Integer.MIN_VALUE, maxZ = Integer.MIN_VALUE;

        for (Map.Entry<Vec3i, String> e : target.blocks().entrySet()) {
            Vec3i pos = e.getKey();
            String desired = e.getValue();
            String existing = currentSnapshot == null ? null : currentSnapshot.get(pos);
            if (Objects.equals(existing, desired)) {
                unchanged++;
                continue;
            }
            diff.put(pos, desired);
            if (pos.x < minX) minX = pos.x;
            if (pos.y < minY) minY = pos.y;
            if (pos.z < minZ) minZ = pos.z;
            if (pos.x > maxX) maxX = pos.x;
            if (pos.y > maxY) maxY = pos.y;
            if (pos.z > maxZ) maxZ = pos.z;
        }

        Vec3i minB = diff.isEmpty() ? Vec3i.ZERO : new Vec3i(minX, minY, minZ);
        Vec3i maxB = diff.isEmpty() ? Vec3i.ZERO : new Vec3i(maxX, maxY, maxZ);
        return new Diff(diff, minB, maxB, unchanged);
    }
}
