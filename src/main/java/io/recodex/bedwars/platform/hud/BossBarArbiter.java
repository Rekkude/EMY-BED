package io.recodex.bedwars.platform.hud;

import java.util.*;

/**
 * Priority-based BossBar arbiter. Only the highest-priority active entry
 * is displayed; clearing it falls back deterministically to the next entry.
 */
public final class BossBarArbiter {
    public static final class Entry {
        public final String channel;
        public final int priority;
        public final String title;
        public final double progress;

        public Entry(String channel, int priority, String title, double progress) {
            this.channel = Objects.requireNonNull(channel, "channel");
            this.priority = priority;
            this.title = title == null ? "" : title;
            this.progress = Math.max(0.0, Math.min(1.0, progress));
        }
    }

    private final Map<String, Entry> channels = new LinkedHashMap<>();

    public void put(Entry entry) {
        Objects.requireNonNull(entry, "entry");
        channels.put(entry.channel, entry);
    }

    public void clear(String channel) {
        channels.remove(channel);
    }

    public void clearAll() {
        channels.clear();
    }

    public Entry active() {
        Entry best = null;
        for (Entry e : channels.values()) {
            if (best == null || e.priority > best.priority) {
                best = e;
            }
        }
        return best;
    }

    public int channelCount() {
        return channels.size();
    }
}
