package io.recodex.bedwars.platform;

import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Date;
import java.util.List;
import java.util.Locale;

/**
 * Pure-Java structured admin audit logger, legacy parser, filter, and paginator.
 * Canonical format:
 *   yyyy-MM-dd HH:mm:ss | admin | category | target | action | before -> after
 * Backward compatible with legacy EDITOR and EconomyStatsGui log lines.
 */
public final class AdminAuditLog {
    public static final String CAT_ALL = "ALL";
    public static final String CAT_ECONOMY = "ECONOMY";
    public static final String CAT_PLAYERS = "PLAYERS";
    public static final String CAT_COSMETICS = "COSMETICS";
    public static final String CAT_MAPS = "MAPS";

    public static final class Entry {
        public final String timestamp;
        public final String admin;
        public final String category;
        public final String target;
        public final String action;
        public final String change;
        public final String raw;

        public Entry(String timestamp, String admin, String category, String target,
                     String action, String change, String raw) {
            this.timestamp = safe(timestamp);
            this.admin = safe(admin);
            this.category = normalizeCategory(category);
            this.target = safe(target);
            this.action = safe(action);
            this.change = safe(change);
            this.raw = safe(raw);
        }

        public String summary() {
            return timestamp + " | " + admin + " | " + category + " | " + target + " | " + action + " | " + change;
        }
    }

    private AdminAuditLog() {}

    private static String safe(String s) {
        return s == null ? "" : s.trim();
    }

    public static String normalizeCategory(String cat) {
        if (cat == null) return CAT_ALL;
        String u = cat.trim().toUpperCase(Locale.ROOT);
        if (u.startsWith("ECO")) return CAT_ECONOMY;
        if (u.startsWith("PLAY") || u.startsWith("JUG") || u.startsWith("STAT")) return CAT_PLAYERS;
        if (u.startsWith("COS") || u.startsWith("BAL") || u.startsWith("GLOB")) return CAT_COSMETICS;
        if (u.startsWith("MAP") || u.startsWith("EDIT") || u.startsWith("AREN")) return CAT_MAPS;
        return CAT_ALL;
    }

    public static String categoryLabel(String cat) {
        switch (normalizeCategory(cat)) {
            case CAT_ECONOMY: return "Econom\u00eda";
            case CAT_PLAYERS: return "Jugadores";
            case CAT_COSMETICS: return "Cosm\u00e9ticos";
            case CAT_MAPS: return "Mapas";
            default: return "Todos";
        }
    }

    public static String nextCategory(String cat) {
        switch (normalizeCategory(cat)) {
            case CAT_ALL: return CAT_ECONOMY;
            case CAT_ECONOMY: return CAT_PLAYERS;
            case CAT_PLAYERS: return CAT_COSMETICS;
            case CAT_COSMETICS: return CAT_MAPS;
            default: return CAT_ALL;
        }
    }

    public static String formatStructured(String admin, String category, String target,
                                          String action, String before, String after) {
        String ts = new SimpleDateFormat("yyyy-MM-dd HH:mm:ss").format(new Date());
        return ts + " | " + cleanPipe(admin) + " | " + normalizeCategory(category) + " | "
                + cleanPipe(target) + " | " + cleanPipe(action) + " | "
                + cleanPipe(before) + " -> " + cleanPipe(after);
    }

    private static String cleanPipe(String s) {
        return s == null ? "-" : s.replace("|", "/").replace("\n", " ").replace("\r", " ").trim();
    }

    public static void append(Path logPath, String line) {
        if (logPath == null || line == null || line.trim().isEmpty()) return;
        try {
            if (logPath.getParent() != null) Files.createDirectories(logPath.getParent());
            Files.write(logPath, (line.trim() + System.lineSeparator()).getBytes(StandardCharsets.UTF_8),
                    StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException ignored) {}
    }

    public static Entry parseLine(String rawLine) {
        if (rawLine == null) return null;
        String line = rawLine.trim();
        if (line.isEmpty()) return null;

        // 1. Canonical 6-part pipe format or legacy 6-part EconomyStatsGui format
        if (line.contains(" | ")) {
            String[] parts = line.split("\\|");
            if (parts.length >= 6) {
                String ts = parts[0].trim();
                String admin = parts[1].trim();
                String p2 = parts[2].trim();
                String p3 = parts[3].trim();
                String p4 = parts[4].trim();
                String p5 = parts[5].trim();
                String u2 = p2.toUpperCase(Locale.ROOT);
                if (u2.equals(CAT_ECONOMY) || u2.equals(CAT_PLAYERS) || u2.equals(CAT_COSMETICS) || u2.equals(CAT_MAPS)) {
                    return new Entry(ts, admin, u2, p3, p4, p5, line);
                }
                // Legacy EconomyStatsGui format: ts | actor | target(uuid) | field | before -> after | origin
                String cat = p3.toLowerCase(Locale.ROOT).contains("coin") ? CAT_ECONOMY : CAT_PLAYERS;
                return new Entry(ts, admin, cat, p2, p3 + " (" + p5 + ")", p4, line);
            }
        }

        // 2. Legacy EDITOR format: [2026-12-29T16:48:45.123] EDITOR RKWORK (uuid): ACTION arena ...
        if (line.startsWith("[") && line.contains("] EDITOR ")) {
            int br = line.indexOf(']');
            String ts = line.substring(1, br).replace('T', ' ');
            if (ts.length() > 19) ts = ts.substring(0, 19);
            String rest = line.substring(br + 9); // after "] EDITOR "
            int colon = rest.indexOf(':');
            if (colon > 0) {
                String who = rest.substring(0, colon).trim();
                int sp = who.indexOf(' ');
                String admin = sp > 0 ? who.substring(0, sp) : who;
                String payload = rest.substring(colon + 1).trim();
                String[] toks = payload.split("\\s+", 3);
                String action = toks.length >= 1 ? toks[0] : "EDIT";
                String target = toks.length >= 2 ? toks[1] : "-";
                String change = toks.length >= 3 ? toks[2] : "";
                return new Entry(ts, admin, CAT_MAPS, target, action, change, line);
            }
        }

        // Fallback generic entry
        return new Entry("", "SYSTEM", CAT_ALL, "-", line, "", line);
    }

    public static List<Entry> readNewestFirst(Path logPath, int maxLines) {
        List<Entry> out = new ArrayList<>();
        if (logPath == null || !Files.isRegularFile(logPath)) return out;
        try {
            List<String> lines = Files.readAllLines(logPath, StandardCharsets.UTF_8);
            int start = Math.max(0, lines.size() - Math.max(1, maxLines));
            for (int i = lines.size() - 1; i >= start; i--) {
                Entry e = parseLine(lines.get(i));
                if (e != null) out.add(e);
            }
        } catch (IOException ignored) {}
        return out;
    }

    public static List<Entry> filter(List<Entry> all, String category, String query) {
        if (all == null || all.isEmpty()) return Collections.emptyList();
        String normCat = normalizeCategory(category);
        String q = (query == null || query.trim().isEmpty()) ? null : query.trim().toLowerCase(Locale.ROOT);
        List<Entry> out = new ArrayList<>();
        for (Entry e : all) {
            if (e == null) continue;
            if (!CAT_ALL.equals(normCat) && !normCat.equals(e.category)) continue;
            if (q != null) {
                String hay = (e.admin + " " + e.target + " " + e.action + " " + e.change + " " + e.raw).toLowerCase(Locale.ROOT);
                if (!hay.contains(q)) continue;
            }
            out.add(e);
        }
        return out;
    }

    public static List<Entry> page(List<Entry> filtered, int pageIndex, int pageSize) {
        if (filtered == null || filtered.isEmpty() || pageSize <= 0) return Collections.emptyList();
        int totalPages = Math.max(1, (filtered.size() + pageSize - 1) / pageSize);
        int safePage = Math.max(0, Math.min(totalPages - 1, pageIndex));
        int from = safePage * pageSize;
        int to = Math.min(filtered.size(), from + pageSize);
        return new ArrayList<>(filtered.subList(from, to));
    }

    public static int totalPages(int totalItems, int pageSize) {
        if (totalItems <= 0 || pageSize <= 0) return 1;
        return Math.max(1, (totalItems + pageSize - 1) / pageSize);
    }
}
