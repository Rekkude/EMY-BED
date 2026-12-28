package io.recodex.bedwars.platform;

import io.recodex.bedwars.core.Match;
import java.util.*;

/**
 * Pure-Java arena routing priority rules for lobby mode NPCs and quick-join.
 * Prioritizes featured arenas (blitz_casino_4t for BLITZ, fracture_rift_4t for FRACTURE)
 * ahead of demo_* arenas. Zero Bukkit dependencies for deterministic unit testing.
 */
public final class ArenaRouting {
    public static final String FEATURED_CLASSIC = "classic_seasons_8t";
    public static final String FEATURED_BLITZ = "blitz_casino_4t";
    public static final String FEATURED_FRACTURE = "fracture_rift_4t";

    public static final class Candidate {
        public final String id;
        public final Match.Mode mode;
        public final int capacity;
        public final int players;
        public final int maxPlayers;
        public final boolean waiting;

        public Candidate(String id, Match.Mode mode, int capacity, int players, int maxPlayers, boolean waiting) {
            this.id = id;
            this.mode = mode;
            this.capacity = capacity;
            this.players = players;
            this.maxPlayers = maxPlayers;
            this.waiting = waiting;
        }
    }

    public static String featuredArenaForMode(Match.Mode mode) {
        if (mode == Match.Mode.CLASSIC) return FEATURED_CLASSIC;
        if (mode == Match.Mode.BLITZ) return FEATURED_BLITZ;
        if (mode == Match.Mode.FRACTURE) return FEATURED_FRACTURE;
        return null;
    }

    /** Priority rank: lower is preferred (featured=0, standard=1, demo_*=2). */
    public static int arenaPriorityRank(Match.Mode mode, String arenaId) {
        if (arenaId == null) return 9;
        String id = arenaId.toLowerCase(Locale.ROOT);
        String featured = featuredArenaForMode(mode);
        if (featured != null && id.equals(featured)) return 0;
        if (id.startsWith("demo_")) return 2;
        return 1;
    }

    public static String pickBestArenaId(Match.Mode mode, int cap, Collection<Candidate> candidates) {
        if (mode == null || candidates == null) return null;
        Candidate best = null;
        for (Candidate c : candidates) {
            if (c == null || c.mode != mode || c.capacity != cap || !c.waiting || c.players >= c.maxPlayers) continue;
            if (best == null) { best = c; continue; }
            if (c.players > best.players) { best = c; continue; }
            if (c.players == best.players) {
                int r1 = arenaPriorityRank(mode, c.id);
                int r2 = arenaPriorityRank(mode, best.id);
                if (r1 < r2 || (r1 == r2 && c.id.compareToIgnoreCase(best.id) < 0)) {
                    best = c;
                }
            }
        }
        return best == null ? null : best.id;
    }

    private ArenaRouting() {}
}
