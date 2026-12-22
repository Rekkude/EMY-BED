package io.recodex.bedwars.platform.hud;

import java.util.List;

/** Pure presentation math for physical generators; no Bukkit types. */
public final class GeneratorHud {
    /** Hard cap of visual cues emitted per economy tick. */
    public static final int MAX_CUES_PER_TICK = 4;
    /** Maximum visible width of the compact generator summary. */
    public static final int MAX_SUMMARY = 32;

    private GeneratorHud() {}

    /** Seconds until the next drop, matching the economy's modulo schedule. */
    public static int secondsToNext(int elapsedSeconds, int interval) {
        if (interval <= 0) throw new IllegalArgumentException("interval must be positive");
        int mod = Math.floorMod(elapsedSeconds, interval);
        return mod == 0 ? 0 : interval - mod;
    }

    /** Stored/cap fill percentage clamped to 0..100. */
    public static int percent(int stored, int cap) {
        if (cap <= 0 || stored <= 0) return 0;
        return Math.min(100, stored * 100 / cap);
    }

    /** Joins tokens ("H12", "O3"...) without exceeding {@link #MAX_SUMMARY}. */
    public static String compact(List<String> tokens) {
        StringBuilder out = new StringBuilder();
        if (tokens == null) return "";
        for (String token : tokens) {
            if (token == null || token.isEmpty()) continue;
            int extra = (out.length() == 0 ? 0 : 1) + token.length();
            if (out.length() + extra > MAX_SUMMARY) break;
            if (out.length() > 0) out.append(' ');
            out.append(token);
        }
        return out.toString();
    }

    /** ASCII meter, e.g. {@code [###..]}, safe on every client. */
    public static String meter(int percent, int width) {
        if (width < 1) throw new IllegalArgumentException("width must be positive");
        int p = Math.max(0, Math.min(100, percent));
        int filled = p * width / 100;
        StringBuilder out = new StringBuilder(width + 2).append('[');
        for (int i = 0; i < width; i++) out.append(i < filled ? '#' : '.');
        return out.append(']').toString();
    }
}
