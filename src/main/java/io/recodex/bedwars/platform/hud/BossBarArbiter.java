package io.recodex.bedwars.platform.hud;

import java.util.*;

/**
 * Priority-based BossBar arbiter. Only the highest-priority active entry
 * is displayed; clearing it falls back deterministically to the next entry.
 * Entries may carry an expiry so transient alerts restore the previous bar.
 */
public final class BossBarArbiter {
    public static final class Entry {
        public final String channel;
        public final int priority;
        public final String title;
        public final double progress;
        /** System.currentTimeMillis() after which the entry is stale; 0 means no expiry. */
        public final long expiresAt;

        public Entry(String channel, int priority, String title, double progress) {
            this(channel, priority, title, progress, 0L);
        }

        public Entry(String channel, int priority, String title, double progress, long expiresAt) {
            this.channel = Objects.requireNonNull(channel, "channel");
            this.priority = priority;
            this.title = title == null ? "" : title;
            this.progress = Math.max(0.0, Math.min(1.0, progress));
            this.expiresAt = Math.max(0L, expiresAt);
        }

        public boolean expired(long nowMillis) {
            return expiresAt > 0 && nowMillis >= expiresAt;
        }
    }

    private final Map<String, Entry> channels = new LinkedHashMap<>();

    public void put(Entry entry) {
        Objects.requireNonNull(entry, "entry");
        channels.put(entry.channel, entry);
    }

    /** Convenience overload: ttlMillis <= 0 keeps the entry until replaced or cleared. */
    public void put(String channel, int priority, String title, double progress, long ttlMillis) {
        put(new Entry(channel, priority, title, progress,
                ttlMillis > 0 ? System.currentTimeMillis() + ttlMillis : 0L));
    }

    public void clear(String channel) {
        channels.remove(channel);
    }

    public void clearAll() {
        channels.clear();
    }

    /** Highest-priority entry, discarding entries whose TTL has elapsed. */
    public Entry active() {
        return active(System.currentTimeMillis());
    }

    public Entry active(long nowMillis) {
        clearExpired(nowMillis);
        Entry best = null;
        for (Entry e : channels.values()) {
            if (best == null || e.priority > best.priority) {
                best = e;
            }
        }
        return best;
    }

    public int clearExpired(long nowMillis) {
        int removed = 0;
        Iterator<Entry> entries = channels.values().iterator();
        while (entries.hasNext()) {
            if (entries.next().expired(nowMillis)) {
                entries.remove();
                removed++;
            }
        }
        return removed;
    }

    public int channelCount() {
        return channels.size();
    }
}
