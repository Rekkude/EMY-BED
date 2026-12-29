package io.recodex.bedwars.platform;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Comparator;
import java.util.Date;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Pure-Java registry of online + offline players with last-seen info and bounded match history (max 15/player).
 * Atomically persisted in player_history.properties (.tmp -> rename). Zero Bukkit dependencies.
 */
public final class PlayerRegistry {
    public static final int MAX_HISTORY_PER_PLAYER = 15;

    public static final class MatchLog {
        public final String date;
        public final String arena;
        public final String mode;
        public final String result;
        public final long coinsEarned;

        public MatchLog(String date, String arena, String mode, String result, long coinsEarned) {
            this.date = safe(date);
            this.arena = safe(arena);
            this.mode = safe(mode);
            this.result = safe(result);
            this.coinsEarned = coinsEarned;
        }

        public String serialize() {
            return date.replace(";", ",") + ";" + arena.replace(";", ",") + ";"
                    + mode.replace(";", ",") + ";" + result.replace(";", ",") + ";" + coinsEarned;
        }

        public static MatchLog parse(String raw) {
            if (raw == null) return null;
            String[] p = raw.split(";");
            if (p.length < 5) return null;
            long c = 0L;
            try { c = Long.parseLong(p[4].trim()); } catch (NumberFormatException ignored) {}
            return new MatchLog(p[0], p[1], p[2], p[3], c);
        }
    }

    public static final class PlayerEntry {
        public final UUID uuid;
        public String nick;
        public long lastSeenMs;
        public String lastArena = "-";
        public String lastMode = "-";
        public final List<MatchLog> history = new ArrayList<>();

        public PlayerEntry(UUID uuid, String nick, long lastSeenMs) {
            this.uuid = uuid;
            this.nick = (nick == null || nick.isEmpty()) ? uuid.toString().substring(0, 8) : nick;
            this.lastSeenMs = lastSeenMs;
        }

        void addMatch(MatchLog log) {
            if (log == null) return;
            history.add(0, log);
            while (history.size() > MAX_HISTORY_PER_PLAYER) {
                history.remove(history.size() - 1);
            }
        }
    }

    private final Map<UUID, PlayerEntry> entries = new LinkedHashMap<>();

    private static String safe(String s) {
        return s == null ? "-" : s.replace("|", "/").replace("\n", " ").replace("\r", " ").trim();
    }

    public PlayerEntry get(UUID id) {
        return id == null ? null : entries.get(id);
    }

    public PlayerEntry getOrCreate(UUID id, String nick, long nowMs) {
        if (id == null) return null;
        PlayerEntry e = entries.get(id);
        if (e == null) {
            e = new PlayerEntry(id, nick, nowMs);
            entries.put(id, e);
        } else {
            if (nick != null && !nick.isEmpty()) e.nick = nick;
            if (nowMs > e.lastSeenMs) e.lastSeenMs = nowMs;
        }
        return e;
    }

    public void recordJoin(UUID id, String nick, long nowMs) {
        getOrCreate(id, nick, nowMs);
    }

    public void recordMatch(UUID id, String nick, String arena, String mode, String result, long coinsEarned, long nowMs) {
        PlayerEntry e = getOrCreate(id, nick, nowMs);
        if (e == null) return;
        e.lastArena = safe(arena);
        e.lastMode = safe(mode);
        String dt = new SimpleDateFormat("dd/MM HH:mm").format(new Date(nowMs));
        e.addMatch(new MatchLog(dt, e.lastArena, e.lastMode, safe(result), Math.max(0L, coinsEarned)));
    }

    public List<PlayerEntry> listSorted(Set<UUID> onlineIds, boolean onlineOnly, String searchQuery) {
        String q = (searchQuery == null || searchQuery.trim().isEmpty()) ? null : searchQuery.trim().toLowerCase(Locale.ROOT);
        List<PlayerEntry> out = new ArrayList<>();
        for (PlayerEntry e : entries.values()) {
            boolean isOnline = onlineIds != null && onlineIds.contains(e.uuid);
            if (onlineOnly && !isOnline) continue;
            if (q != null) {
                if (!e.nick.toLowerCase(Locale.ROOT).contains(q) && !e.uuid.toString().toLowerCase(Locale.ROOT).contains(q)) {
                    continue;
                }
            }
            out.add(e);
        }
        if (onlineOnly) {
            out.sort(Comparator.comparing(a -> a.nick.toLowerCase(Locale.ROOT)));
        } else {
            out.sort((a, b) -> {
                boolean oa = onlineIds != null && onlineIds.contains(a.uuid);
                boolean ob = onlineIds != null && onlineIds.contains(b.uuid);
                if (oa != ob) return oa ? -1 : 1;
                return Long.compare(b.lastSeenMs, a.lastSeenMs);
            });
        }
        return out;
    }

    public int totalCount() {
        return entries.size();
    }

    public PlayerEntry findByNick(String nick) {
        if (nick == null || nick.trim().isEmpty()) return null;
        String target = nick.trim().toLowerCase(Locale.ROOT);
        for (PlayerEntry e : entries.values()) {
            if (e.nick.toLowerCase(Locale.ROOT).equals(target)) return e;
        }
        for (PlayerEntry e : entries.values()) {
            if (e.nick.toLowerCase(Locale.ROOT).contains(target)) return e;
        }
        return null;
    }

    public static String formatTimeAgo(long lastSeenMs, long nowMs) {
        if (lastSeenMs <= 0L) return "desconocido";
        long sec = Math.max(0L, (nowMs - lastSeenMs) / 1000L);
        if (sec < 60L) return "hace " + sec + "s";
        long min = sec / 60L;
        if (min < 60L) return "hace " + min + "m";
        long hr = min / 60L;
        if (hr < 24L) return "hace " + hr + "h";
        long days = hr / 24L;
        return "hace " + days + "d";
    }

    public void saveAtomic(Path path) throws IOException {
        if (path == null) return;
        StringBuilder sb = new StringBuilder();
        for (PlayerEntry e : entries.values()) {
            sb.append(e.uuid).append("|")
                    .append(safe(e.nick)).append("|")
                    .append(e.lastSeenMs).append("|")
                    .append(safe(e.lastArena)).append("|")
                    .append(safe(e.lastMode)).append("\n");
            for (MatchLog ml : e.history) {
                sb.append("H|").append(e.uuid).append("|").append(ml.serialize()).append("\n");
            }
        }
        if (path.getParent() != null) Files.createDirectories(path.getParent());
        Path tmp = path.resolveSibling(path.getFileName().toString() + ".tmp");
        Files.write(tmp, sb.toString().getBytes(StandardCharsets.UTF_8));
        Files.move(tmp, path, StandardCopyOption.REPLACE_EXISTING);
    }

    public void load(Path path) {
        entries.clear();
        if (path == null || !Files.isRegularFile(path)) return;
        try {
            List<String> lines = Files.readAllLines(path, StandardCharsets.UTF_8);
            Map<UUID, List<MatchLog>> tempHist = new LinkedHashMap<>();
            for (String ln : lines) {
                if (ln == null || ln.trim().isEmpty()) continue;
                String[] p = ln.split("\\|");
                if (p[0].equals("H") && p.length >= 3) {
                    try {
                        UUID id = UUID.fromString(p[1].trim());
                        MatchLog ml = MatchLog.parse(p[2]);
                        if (ml != null) tempHist.computeIfAbsent(id, k -> new ArrayList<>()).add(ml);
                    } catch (IllegalArgumentException ignored) {}
                } else if (p.length >= 5) {
                    try {
                        UUID id = UUID.fromString(p[0].trim());
                        long seen = Long.parseLong(p[2].trim());
                        PlayerEntry e = new PlayerEntry(id, p[1].trim(), seen);
                        e.lastArena = p[3].trim();
                        e.lastMode = p[4].trim();
                        entries.put(id, e);
                    } catch (Exception ignored) {}
                }
            }
            for (Map.Entry<UUID, List<MatchLog>> he : tempHist.entrySet()) {
                PlayerEntry pe = entries.get(he.getKey());
                if (pe != null) {
                    List<MatchLog> logs = he.getValue();
                    for (int i = 0; i < Math.min(logs.size(), MAX_HISTORY_PER_PLAYER); i++) {
                        pe.history.add(logs.get(i));
                    }
                }
            }
        } catch (IOException ignored) {}
    }

    public List<PlayerEntry> allEntries() {
        return Collections.unmodifiableList(new ArrayList<>(entries.values()));
    }
}
