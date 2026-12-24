package io.recodex.bedwars.platform;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Thread-safe player statistics store + optional PlaceholderAPI identifier resolver.
 * Works identically with or without PlaceholderAPI installed (zero external linkage).
 */
public final class StatsRepository {
    public static final class Record {
        public int wins;
        public int gamesPlayed;
        public int kills;
        public int finalKills;
        public int bedsBroken;
        public int currentStreak;
        public int bestStreak;
    }

    private final Map<UUID, Record> records = new ConcurrentHashMap<>();

    public Record getOrCreate(UUID id) {
        return records.computeIfAbsent(id, k -> new Record());
    }

    public void recordWin(UUID id) {
        Record r = getOrCreate(id);
        r.wins++;
        r.gamesPlayed++;
        r.currentStreak++;
        if (r.currentStreak > r.bestStreak) r.bestStreak = r.currentStreak;
    }

    public void recordLoss(UUID id) {
        Record r = getOrCreate(id);
        r.gamesPlayed++;
        r.currentStreak = 0;
    }

    public void recordKill(UUID id, boolean isFinal) {
        Record r = getOrCreate(id);
        r.kills++;
        if (isFinal) r.finalKills++;
    }

    public void recordBedBreak(UUID id) {
        getOrCreate(id).bedsBroken++;
    }

    /** Resolves %emybed_<key>% placeholders without requiring PlaceholderAPI. */
    public String resolvePlaceholder(UUID id, String key, String arenaName, String modeName) {
        Record r = id == null ? new Record() : getOrCreate(id);
        String k = key == null ? "" : key.trim().toLowerCase();
        switch (k) {
            case "wins": return String.valueOf(r.wins);
            case "games_played": return String.valueOf(r.gamesPlayed);
            case "kills": return String.valueOf(r.kills);
            case "final_kills": return String.valueOf(r.finalKills);
            case "beds": return String.valueOf(r.bedsBroken);
            case "streak": return String.valueOf(r.currentStreak);
            case "best_streak": return String.valueOf(r.bestStreak);
            case "arena": return arenaName == null ? "" : arenaName;
            case "mode": return modeName == null ? "" : modeName;
            default: return "";
        }
    }

    public void clearAll() {
        records.clear();
    }
}
