package io.recodex.bedwars.platform.hud;

import java.util.*;

/**
 * Differential scoreboard sidebar renderer that avoids duplicate line collisions,
 * strips trailing incomplete color codes on truncation, and emits only changed rows.
 */
public final class SidebarRenderer {
    public static final int MAX_LINES = 15;
    private final int maxLength;
    private String[] previous = new String[0];

    public SidebarRenderer(int maxLength) {
        if (maxLength < 8 || maxLength > 64) {
            throw new IllegalArgumentException("maxLength debe estar entre 8 y 64");
        }
        this.maxLength = maxLength;
    }

    public static final class Diff {
        public final List<String> lines;
        public final int changedCount;

        Diff(List<String> lines, int changedCount) {
            this.lines = Collections.unmodifiableList(lines);
            this.changedCount = changedCount;
        }
    }

    public Diff render(List<String> rawLines) {
        int count = Math.min(MAX_LINES, rawLines == null ? 0 : rawLines.size());
        List<String> normalized = new ArrayList<>(count);
        Set<String> used = new HashSet<>();

        for (int i = 0; i < count; i++) {
            String line = safeTruncate(rawLines.get(i), maxLength);
            if (!used.add(line)) {
                // Guarantee unique entry key without altering visible meaning.
                String suffix = "\u00a7" + Integer.toHexString(i);
                line = safeTruncate(line, Math.max(0, maxLength - suffix.length())) + suffix;
                used.add(line);
            }
            normalized.add(line);
        }

        int changed = 0;
        for (int i = 0; i < normalized.size(); i++) {
            if (i >= previous.length || !normalized.get(i).equals(previous[i])) {
                changed++;
            }
        }
        if (previous.length > normalized.size()) {
            changed += previous.length - normalized.size();
        }
        previous = normalized.toArray(new String[0]);
        return new Diff(normalized, changed);
    }

    private static String safeTruncate(String s, int max) {
        if (s == null) return "";
        if (s.length() <= max) return s;
        String cut = s.substring(0, max);
        if (cut.endsWith("\u00a7")) {
            cut = cut.substring(0, cut.length() - 1);
        }
        return cut;
    }
}
