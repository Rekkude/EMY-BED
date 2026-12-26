package io.recodex.bedwars.platform;

import java.util.ArrayList;
import java.util.Collections;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;

/**
 * Pure-Java 4-tier priority BossBar state engine with strict dirty-checking (1.8.8-safe),
 * configurable sections (bossbar.yml), rotating lobby frames, and optional CRITICAL color pulse.
 * Guarantees a single active BossBar per player and tracks zero strong Player references.
 */
public final class BossBarService {
    public enum Priority {
        BASE(1),
        START(2),
        EVENT(3),
        CRITICAL(4);

        public final int weight;
        Priority(int weight) { this.weight = weight; }
    }

    public enum Color {
        RED, PURPLE, YELLOW, GREEN, BLUE, WHITE;

        public static Color parseSafe(String raw, Color fallback) {
            if (raw == null || raw.trim().isEmpty()) return fallback == null ? BLUE : fallback;
            try { return valueOf(raw.trim().toUpperCase(Locale.ROOT)); }
            catch (IllegalArgumentException ignored) { return fallback == null ? BLUE : fallback; }
        }
    }

    public enum Style {
        SOLID, SEGMENTED_6, SEGMENTED_10;

        public static Style parseSafe(String raw, Style fallback) {
            if (raw == null || raw.trim().isEmpty()) return fallback == null ? SOLID : fallback;
            try { return valueOf(raw.trim().toUpperCase(Locale.ROOT)); }
            catch (IllegalArgumentException ignored) { return fallback == null ? SOLID : fallback; }
        }
    }

    public enum Section {
        LOBBY, WAITING, STARTING, INTRO, BASE, EVENT, CRITICAL
    }

    public static final class SectionConfig {
        public final boolean enabled;
        public final Color color;
        public final Color pulseColor;
        public final Style style;
        public final double progress;
        public final long durationMs;
        public final long frameIntervalMs;
        public final String title;
        public final List<String> frames;

        public SectionConfig(boolean enabled, Color color, Color pulseColor, Style style,
                             double progress, long durationMs, long frameIntervalMs,
                             String title, List<String> frames) {
            this.enabled = enabled;
            this.color = color == null ? Color.BLUE : color;
            this.pulseColor = pulseColor;
            this.style = style == null ? Style.SOLID : style;
            this.progress = Math.max(0.0, Math.min(1.0, progress));
            this.durationMs = Math.max(500L, durationMs);
            this.frameIntervalMs = Math.max(1000L, frameIntervalMs);
            this.title = title == null ? "" : title;
            this.frames = frames == null ? Collections.<String>emptyList() : Collections.unmodifiableList(new ArrayList<>(frames));
        }

        public String resolveFrame(long nowMs) {
            if (frames.isEmpty()) return title;
            int idx = (int) ((Math.max(0L, nowMs) / frameIntervalMs) % frames.size());
            return frames.get(idx);
        }

        public Color resolveColor(long nowMs) {
            if (pulseColor == null || pulseColor == color) return color;
            return ((Math.max(0L, nowMs) / 500L) % 2L == 1L) ? pulseColor : color;
        }
    }

    public static final class BarState {
        public final String title;
        public final double progress;
        public final Color color;
        public final Style style;
        public final Priority priority;
        public final long expiresAtMs;

        public BarState(String title, double progress, Color color, Style style, Priority priority, long expiresAtMs) {
            this.title = title == null ? "" : title;
            this.progress = Math.max(0.0, Math.min(1.0, progress));
            this.color = color == null ? Color.BLUE : color;
            this.style = style == null ? Style.SOLID : style;
            this.priority = priority == null ? Priority.BASE : priority;
            this.expiresAtMs = expiresAtMs;
        }

        public boolean sameVisual(BarState other) {
            if (other == null) return false;
            return this.title.equals(other.title)
                    && this.color == other.color
                    && this.style == other.style
                    && Math.abs(this.progress - other.progress) < 1e-4;
        }
    }

    private boolean globalEnabled = true;
    private final Map<Section, SectionConfig> configs = new EnumMap<>(Section.class);
    private final Map<String, BarState> arenaBase = new HashMap<>();
    private final Map<String, BarState> arenaAlert = new HashMap<>();
    private final Map<UUID, BarState> playerOverride = new HashMap<>();
    private final Map<UUID, BarState> lastSent = new HashMap<>();

    public BossBarService() {
        resetDefaults();
    }

    public void resetDefaults() {
        globalEnabled = true;
        configs.clear();
        List<String> defaultLobbyFrames = new ArrayList<>();
        defaultLobbyFrames.add("\u00a7b\u00a7lEMY-BED \u00a78\u2022 \u00a7fConectados: \u00a7a%players%\u00a77/\u00a7f%max%");
        defaultLobbyFrames.add("\u00a76\u00a7lCL\u00c1SICO \u00a78\u2022 \u00a7f7 herramientas t\u00e1cticas activas");
        defaultLobbyFrames.add("\u00a7e\u00a7lVOTACIONES \u00a78\u2022 \u00a7fRitmo, puentes fr\u00e1giles y clima");
        configs.put(Section.LOBBY, new SectionConfig(true, Color.BLUE, null, Style.SOLID, 1.0, 4000L, 4000L, defaultLobbyFrames.get(0), defaultLobbyFrames));
        configs.put(Section.WAITING, new SectionConfig(true, Color.GREEN, null, Style.SOLID, 1.0, 4000L, 4000L, "\u00a7a\u00a7l%arena% \u00a78\u2022 \u00a7fEsperando jugadores \u00a7e%players%\u00a77/\u00a7f%max%", null));
        configs.put(Section.STARTING, new SectionConfig(true, Color.YELLOW, null, Style.SOLID, 1.0, 4000L, 4000L, "\u00a7e\u00a7l%arena% \u00a78\u2022 \u00a7fInicio en \u00a76%countdown%s \u00a77(%players%/%max%)", null));
        configs.put(Section.INTRO, new SectionConfig(false, Color.PURPLE, null, Style.SOLID, 1.0, 4000L, 4000L, "\u00a7d\u00a7l%arena% \u00a78\u2022 \u00a7fPreparando partida (%mode%)", null));
        configs.put(Section.BASE, new SectionConfig(true, Color.BLUE, null, Style.SOLID, 1.0, 4000L, 4000L, "\u00a7b\u00a7l%event% \u00a78| \u00a7fEn \u00a7b%time%", null));
        configs.put(Section.EVENT, new SectionConfig(true, Color.YELLOW, null, Style.SEGMENTED_10, 1.0, 5000L, 4000L, "\u00a7e\u00a7l\u2726 %event% \u00a78| \u00a7f%arena%", null));
        configs.put(Section.CRITICAL, new SectionConfig(true, Color.RED, Color.YELLOW, Style.SEGMENTED_6, 1.0, 5000L, 4000L, "\u00a7c\u00a7l\u2716 %event% \u00a78| \u00a7f%team%", null));
    }

    public boolean isGlobalEnabled() { return globalEnabled; }
    public void setGlobalEnabled(boolean enabled) { this.globalEnabled = enabled; }

    public SectionConfig configFor(Section section) {
        if (section == null) return configs.get(Section.BASE);
        SectionConfig c = configs.get(section);
        return c != null ? c : configs.get(Section.BASE);
    }

    public void setSectionConfig(Section section, SectionConfig cfg) {
        if (section != null && cfg != null) configs.put(section, cfg);
    }

    public boolean isSectionEnabled(Section section) {
        if (!globalEnabled) return false;
        SectionConfig c = configFor(section);
        return c != null && c.enabled;
    }

    public static String colorize(String s) {
        if (s == null) return "";
        return s.replace('&', '\u00a7');
    }

    public static String formatPlaceholders(String template, Map<String, String> vars) {
        String out = colorize(template);
        if (vars == null || vars.isEmpty()) return out;
        for (Map.Entry<String, String> e : vars.entrySet()) {
            String key = e.getKey();
            String val = e.getValue() == null ? "" : e.getValue();
            out = out.replace("%" + key + "%", val);
        }
        return out;
    }

    public String lobbyFrameTitle(long nowMs, Map<String, String> vars) {
        SectionConfig cfg = configFor(Section.LOBBY);
        return formatPlaceholders(cfg.resolveFrame(nowMs), vars);
    }

    /**
     * Resolves and applies dirty-check for a player outside any arena (LOBBY only).
     * Never mixes with arena WAITING bars. Returns null if unchanged or disabled.
     */
    public BarState resolveLobbyIfDirty(UUID playerId, long nowMs, double progress, Map<String, String> vars) {
        if (playerId == null) return null;
        if (!isSectionEnabled(Section.LOBBY)) {
            playerOverride.remove(playerId);
            lastSent.remove(playerId);
            return null;
        }
        SectionConfig cfg = configFor(Section.LOBBY);
        String title = formatPlaceholders(cfg.resolveFrame(nowMs), vars);
        double effProg = Double.isFinite(progress) ? progress : cfg.progress;
        setPlayerAlert(playerId, title, effProg, cfg.resolveColor(nowMs), cfg.style, Priority.BASE, nowMs, 0L);
        return resolveIfDirty(playerId, null, nowMs);
    }

    public void setArenaBase(String arenaId, String title, double progress, Color color, Style style, Priority priority) {
        if (arenaId == null) return;
        Priority p = (priority == Priority.START || priority == Priority.BASE) ? priority : Priority.BASE;
        arenaBase.put(arenaId, new BarState(title, progress, color, style, p, 0L));
    }

    public void pushArenaAlert(String arenaId, String title, double progress, Color color, Style style, Priority priority, long nowMs, long ttlMs) {
        if (arenaId == null) return;
        Priority p = (priority == Priority.CRITICAL || priority == Priority.EVENT) ? priority : Priority.EVENT;
        long exp = nowMs + Math.max(500L, ttlMs);
        BarState cur = arenaAlert.get(arenaId);
        if (cur != null && cur.expiresAtMs > nowMs && cur.priority.weight > p.weight) return;
        arenaAlert.put(arenaId, new BarState(title, progress, color, style, p, exp));
    }

    public void setPlayerAlert(UUID playerId, String title, double progress, Color color, Style style, Priority priority, long nowMs, long ttlMs) {
        if (playerId == null) return;
        long exp = ttlMs <= 0L ? 0L : (nowMs + ttlMs);
        playerOverride.put(playerId, new BarState(title, progress, color, style, priority, exp));
    }

    /** Returns the highest-priority active bar for player in arena (or null if none or disabled). */
    public BarState activeFor(UUID playerId, String arenaId, long nowMs) {
        if (!globalEnabled) return null;
        BarState best = null;
        if (arenaId != null) {
            BarState base = arenaBase.get(arenaId);
            if (base != null) best = base;
            BarState alert = arenaAlert.get(arenaId);
            if (alert != null) {
                if (alert.expiresAtMs > 0L && nowMs >= alert.expiresAtMs) {
                    arenaAlert.remove(arenaId);
                } else if (best == null || alert.priority.weight >= best.priority.weight) {
                    best = alert;
                }
            }
        }
        if (playerId != null) {
            BarState ov = playerOverride.get(playerId);
            if (ov != null) {
                if (ov.expiresAtMs > 0L && nowMs >= ov.expiresAtMs) {
                    playerOverride.remove(playerId);
                } else if (best == null || ov.priority.weight >= best.priority.weight) {
                    best = ov;
                }
            }
        }
        return best;
    }

    /**
     * Strict dirty-check resolver: returns the BarState ONLY when visually changed since the last send.
     * Returns null when identical (avoiding redundant packets on unchanged ticks).
     */
    public BarState resolveIfDirty(UUID playerId, String arenaId, long nowMs) {
        if (playerId == null) return null;
        BarState wanted = activeFor(playerId, arenaId, nowMs);
        BarState prev = lastSent.get(playerId);
        if (wanted == null) {
            if (prev == null) return null;
            lastSent.remove(playerId);
            return null;
        }
        if (wanted.sameVisual(prev)) return null;
        lastSent.put(playerId, wanted);
        return wanted;
    }

    public boolean hadPrevious(UUID playerId) {
        return lastSent.containsKey(playerId);
    }

    public void removePlayer(UUID playerId) {
        if (playerId == null) return;
        playerOverride.remove(playerId);
        lastSent.remove(playerId);
    }

    public void clearArena(String arenaId) {
        if (arenaId == null) return;
        arenaBase.remove(arenaId);
        arenaAlert.remove(arenaId);
    }

    public void pruneExpired(long nowMs) {
        Iterator<Map.Entry<String, BarState>> itA = arenaAlert.entrySet().iterator();
        while (itA.hasNext()) {
            BarState s = itA.next().getValue();
            if (s.expiresAtMs > 0L && nowMs >= s.expiresAtMs) itA.remove();
        }
        Iterator<Map.Entry<UUID, BarState>> itP = playerOverride.entrySet().iterator();
        while (itP.hasNext()) {
            BarState s = itP.next().getValue();
            if (s.expiresAtMs > 0L && nowMs >= s.expiresAtMs) itP.remove();
        }
    }

    public void clearAll() {
        arenaBase.clear();
        arenaAlert.clear();
        playerOverride.clear();
        lastSent.clear();
    }

    public int trackedPlayers() { return lastSent.size(); }
    public int trackedArenas() { return arenaBase.size() + arenaAlert.size(); }
}
