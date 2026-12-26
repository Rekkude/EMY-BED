package io.recodex.bedwars.platform;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Deque;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

/**
 * Pure-Java FIFO expiration tracker for CLASSIC "Puentes frágiles" vote mode.
 * Lifetime is constant within a match (14s Normal/Rápido, 10s Frenético), so
 * insertion order matches expiration order: O(1) offer and O(k) tick polling.
 * Zero Bukkit dependencies.
 */
public final class FragileBridgeTracker {
    public static final long NORMAL_TTL_MS = 14_000L;
    public static final long FRENETIC_TTL_MS = 10_000L;
    public static final long WARN_BEFORE_MS = 3_000L;
    public static final double BED_EXCLUDE_RADIUS = 3.0;
    public static final double BED_EXCLUDE_RADIUS_SQ = BED_EXCLUDE_RADIUS * BED_EXCLUDE_RADIUS;
    public static final double GEN_EXCLUDE_RADIUS = 2.0;
    public static final double GEN_EXCLUDE_RADIUS_SQ = GEN_EXCLUDE_RADIUS * GEN_EXCLUDE_RADIUS;

    public static final class BlockEntry {
        public final String arenaId;
        public final int x;
        public final int y;
        public final int z;
        public final long expiresAtMs;
        public boolean warned;

        public BlockEntry(String arenaId, int x, int y, int z, long expiresAtMs) {
            this.arenaId = arenaId;
            this.x = x;
            this.y = y;
            this.z = z;
            this.expiresAtMs = expiresAtMs;
        }
    }

    private final Map<String, Deque<BlockEntry>> queues = new HashMap<>();

    /** Returns lifetime in ms for a match pace (14s Normal/Rápido, 10s Frenético). */
    public static long ttlMsForPace(boolean frenetic) {
        return frenetic ? FRENETIC_TTL_MS : NORMAL_TTL_MS;
    }

    /** Excludes obsidian, blast-proof/stained glass, beds, and air/liquid/untrackable materials. */
    public static boolean isExcludedMaterial(String materialName) {
        if (materialName == null) return true;
        String m = materialName.trim().toUpperCase(Locale.ROOT);
        if (m.isEmpty() || m.equals("AIR") || m.equals("CAVE_AIR") || m.equals("VOID_AIR")) return true;
        if (m.contains("OBSIDIAN")) return true;
        if (m.contains("GLASS")) return true;
        if (m.contains("BED")) return true;
        if (m.contains("WATER") || m.contains("LAVA")) return true;
        if (m.equals("TNT") || m.equals("FIRE")) return true;
        return false;
    }

    public static boolean isWithinRadius(int x, int y, int z, double px, double py, double pz, double radius) {
        double dx = (x + 0.5) - px;
        double dy = (y + 0.5) - py;
        double dz = (z + 0.5) - pz;
        return (dx * dx + dy * dy + dz * dz) <= (radius * radius);
    }

    /** Tracks a player-placed block if material is eligible. */
    public void track(String arenaId, int x, int y, int z, String materialName, long nowMs, long ttlMs) {
        if (arenaId == null || isExcludedMaterial(materialName) || ttlMs <= 0L) return;
        Deque<BlockEntry> q = queues.computeIfAbsent(arenaId, k -> new ArrayDeque<>());
        q.addLast(new BlockEntry(arenaId, x, y, z, nowMs + ttlMs));
    }

    /** Polls blocks entering their final 3-second warning window (marked once per block). */
    public List<BlockEntry> pollWarnings(String arenaId, long nowMs) {
        List<BlockEntry> out = new ArrayList<>();
        Deque<BlockEntry> q = queues.get(arenaId);
        if (q == null || q.isEmpty()) return out;
        long warnCutoff = nowMs + WARN_BEFORE_MS;
        for (BlockEntry entry : q) {
            if (entry.expiresAtMs > warnCutoff) break; // FIFO: later entries expire even later
            if (!entry.warned && entry.expiresAtMs > nowMs) {
                entry.warned = true;
                out.add(entry);
            }
        }
        return out;
    }

    /** Polls and removes all expired blocks in FIFO order. */
    public List<BlockEntry> pollExpired(String arenaId, long nowMs) {
        List<BlockEntry> out = new ArrayList<>();
        Deque<BlockEntry> q = queues.get(arenaId);
        if (q == null || q.isEmpty()) return out;
        while (!q.isEmpty()) {
            BlockEntry head = q.peekFirst();
            if (head.expiresAtMs > nowMs) break;
            out.add(q.pollFirst());
        }
        if (q.isEmpty()) queues.remove(arenaId);
        return out;
    }

    public boolean isEmpty() {
        for (Deque<BlockEntry> q : queues.values()) if (!q.isEmpty()) return false;
        return true;
    }

    public int trackedCount(String arenaId) {
        Deque<BlockEntry> q = queues.get(arenaId);
        return q == null ? 0 : q.size();
    }

    public List<String> activeArenas() {
        return new ArrayList<>(queues.keySet());
    }

    public void clearArena(String arenaId) {
        if (arenaId != null) queues.remove(arenaId);
    }

    public void clearAll() {
        queues.clear();
    }
}
