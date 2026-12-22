package io.recodex.bedwars.platform.hud;

import java.util.*;

/**
 * Centralized transient HUD queue for ActionBar and title messages.
 * Channels are replaced independently; the active message is the highest
 * priority non-expired one, so an expiring alert restores the previous context.
 */
public final class NotificationQueue {
    public enum Priority {
        INFO(0), EVENT(10), ALERT(20), CRITICAL(30);
        public final int weight;
        Priority(int weight) { this.weight = weight; }
    }

    public static final class Message {
        public final String channel;
        public final String text;
        public final Priority priority;
        /** Absolute millisecond expiry; 0 means it stays until replaced or cleared. */
        public final long expiresAt;

        Message(String channel, String text, Priority priority, long expiresAt) {
            this.channel = channel;
            this.text = text;
            this.priority = priority;
            this.expiresAt = expiresAt;
        }

        public boolean expired(long now) {
            return expiresAt > 0 && now >= expiresAt;
        }
    }

    private final Map<String, Message> channels = new LinkedHashMap<>();

    /** Offers using the wall clock. Returns false when deduplicated. */
    public boolean offer(String channel, Priority priority, String text, long ttlMillis) {
        return offer(channel, priority, text, ttlMillis, System.currentTimeMillis());
    }

    public boolean offer(String channel, Priority priority, String text, long ttlMillis, long now) {
        Objects.requireNonNull(channel, "channel");
        Objects.requireNonNull(priority, "priority");
        if (text == null || text.isEmpty()) return false;
        Message existing = channels.get(channel);
        if (existing != null && existing.text.equals(text) && !existing.expired(now)) return false;
        channels.put(channel, new Message(channel, text, priority, ttlMillis > 0 ? now + ttlMillis : 0L));
        return true;
    }

    /** Highest-priority live message; expired channels are purged first. */
    public Message active(long now) {
        Iterator<Message> entries = channels.values().iterator();
        while (entries.hasNext()) if (entries.next().expired(now)) entries.remove();
        Message best = null;
        for (Message message : channels.values()) {
            if (best == null || message.priority.weight > best.priority.weight) best = message;
        }
        return best;
    }

    public Message active() {
        return active(System.currentTimeMillis());
    }

    public void clear(String channel) {
        channels.remove(channel);
    }

    public void clearAll() {
        channels.clear();
    }

    public int size() {
        return channels.size();
    }
}
