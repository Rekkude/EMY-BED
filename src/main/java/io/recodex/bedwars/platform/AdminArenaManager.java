package io.recodex.bedwars.platform;

import io.recodex.bedwars.core.Match;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.text.SimpleDateFormat;
import java.util.*;

/** Pure state, category/mode rotation, delete confirmation, and audit helper for /bed admin. */
public final class AdminArenaManager {
    private static final long CONFIRM_MS = 15_000L;
    private final Map<String, Long> pendingDeletes = new HashMap<>();

    public static String stateLabel(boolean published, boolean draining) {
        if (draining) return "DRAIN";
        return published ? "ON" : "OFF";
    }

    public static String categoryOf(int capacity) {
        if (capacity <= 1) return "SOLO";
        if (capacity == 2) return "DUOS";
        return "SQUADS";
    }

    public static int capacityFor(String category) {
        if (category == null) return -1;
        String c = category.trim().toUpperCase(Locale.ROOT);
        if ("SOLO".equals(c)) return 1;
        if ("DUOS".equals(c) || "DUO".equals(c)) return 2;
        if ("SQUADS".equals(c) || "SQUAD".equals(c)) return 4;
        return -1;
    }

    public static int nextCapacity(int current) {
        if (current <= 1) return 2;
        if (current == 2) return 4;
        return 1;
    }

    public static Match.Mode parseMode(String raw) {
        if (raw == null) return null;
        String m = raw.trim().toUpperCase(Locale.ROOT);
        if ("CLASSIC".equals(m)) return Match.Mode.CLASSIC;
        if ("BLITZ".equals(m)) return Match.Mode.BLITZ;
        if ("FRACTURE".equals(m)) return Match.Mode.FRACTURE;
        return null;
    }

    public static Match.Mode nextMode(Match.Mode current) {
        if (current == Match.Mode.CLASSIC) return Match.Mode.BLITZ;
        if (current == Match.Mode.BLITZ) return Match.Mode.FRACTURE;
        return Match.Mode.CLASSIC;
    }

    public static String nextFilter(String current) {
        if ("ALL".equals(current)) return "CLASSIC";
        if ("CLASSIC".equals(current)) return "BLITZ";
        if ("BLITZ".equals(current)) return "FRACTURE";
        return "ALL";
    }

    public boolean requestDelete(String senderKey, String arenaId, long nowMs) {
        String key = senderKey + "|" + arenaId.toLowerCase(Locale.ROOT);
        Long exp = pendingDeletes.get(key);
        if (exp != null && nowMs <= exp) {
            pendingDeletes.remove(key);
            return true;
        }
        pendingDeletes.put(key, nowMs + CONFIRM_MS);
        return false;
    }

    public boolean confirmDelete(String senderKey, String arenaId, long nowMs) {
        String key = senderKey + "|" + arenaId.toLowerCase(Locale.ROOT);
        Long exp = pendingDeletes.remove(key);
        return exp != null && nowMs <= exp;
    }

    public static void appendAudit(File dataFolder, String sender, String action, String arenaId, String details) {
        try {
            if (!dataFolder.exists()) dataFolder.mkdirs();
            File log = new File(dataFolder, "admin-audit.log");
            String ts = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.ROOT).format(new Date());
            String line = ts + " | " + sender + " | " + action + " | " + (arenaId == null ? "-" : arenaId) + " | " + (details == null ? "" : details) + System.lineSeparator();
            try (OutputStreamWriter w = new OutputStreamWriter(new FileOutputStream(log, true), StandardCharsets.UTF_8)) {
                w.write(line);
            }
        } catch (IOException ignored) {}
    }

    public static long folderSizeBytes(File dir) {
        if (dir == null || !dir.exists()) return 0L;
        if (dir.isFile()) return dir.length();
        long sum = 0L;
        File[] kids = dir.listFiles();
        if (kids != null) for (File k : kids) sum += folderSizeBytes(k);
        return sum;
    }
}
