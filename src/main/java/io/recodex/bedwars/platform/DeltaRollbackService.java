package io.recodex.bedwars.platform;

import java.util.*;

/**
 * Bounded-batch delta rollback queue (default 250 blocks/tick) to prevent TPS spikes
 * when resetting arenas (1.8.8-safe, pure Java).
 */
public final class DeltaRollbackService {
    public static final int DEFAULT_BATCH_SIZE = 250;

    public static final class BlockDelta {
        public final int x, y, z;
        public final String previousMaterial;

        public BlockDelta(int x, int y, int z, String previousMaterial) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.previousMaterial = previousMaterial == null ? "AIR" : previousMaterial;
        }
    }

    private final Map<String, Deque<BlockDelta>> blocksByArena = new HashMap<>();
    private final Map<String, Set<UUID>> entitiesByArena = new HashMap<>();

    public void recordBlock(String arenaId, int x, int y, int z, String previousMaterial) {
        if (arenaId == null) return;
        blocksByArena.computeIfAbsent(arenaId, k -> new ArrayDeque<>())
                .addFirst(new BlockDelta(x, y, z, previousMaterial));
    }

    public void recordEntity(String arenaId, UUID entityId) {
        if (arenaId == null || entityId == null) return;
        entitiesByArena.computeIfAbsent(arenaId, k -> new HashSet<>()).add(entityId);
    }

    public List<BlockDelta> pollBatch(String arenaId, int maxBlocks) {
        Deque<BlockDelta> q = blocksByArena.get(arenaId);
        if (q == null || q.isEmpty()) return Collections.emptyList();
        int cap = Math.max(1, maxBlocks);
        List<BlockDelta> batch = new ArrayList<>(Math.min(cap, q.size()));
        for (int i = 0; i < cap && !q.isEmpty(); i++) batch.add(q.pollFirst());
        return batch;
    }

    public Set<UUID> drainEntities(String arenaId) {
        Set<UUID> set = entitiesByArena.remove(arenaId);
        return set == null ? Collections.emptySet() : set;
    }

    public int pendingBlocks(String arenaId) {
        Deque<BlockDelta> q = blocksByArena.get(arenaId);
        return q == null ? 0 : q.size();
    }

    public void clearArena(String arenaId) {
        blocksByArena.remove(arenaId);
        entitiesByArena.remove(arenaId);
    }

    public void clearAll() {
        blocksByArena.clear();
        entitiesByArena.clear();
    }
}
