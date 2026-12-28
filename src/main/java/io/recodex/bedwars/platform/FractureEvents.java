package io.recodex.bedwars.platform;

import java.util.*;

/**
 * Pure-Java scheduler and state holder for rotating FRACTURE match events:
 * - RIFT_COLLAPSE (25 s): temporarily removes floating L-bridge / outer flank fragments in waves, restores exactly.
 * - SHARD_RAIN (20 s): monolith particle stream + periodic shard pickups (+2 Gold / +1 Emerald).
 * - VOID_PULSE (15 s): Jump Boost II + Slow Falling (1.21.4) / safe fall reduction (1.8.8) inside r <= 22.
 * Zero Bukkit dependencies for fast unit testing and dual 1.8.8 / 1.21.4 safety.
 */
public final class FractureEvents {
    public static final int DEFAULT_FIRST_EVENT_SEC = 95;
    public static final int DEFAULT_INTERVAL_SEC = 105; // within 90-120 s cycle
    public static final int FAST_INTERVAL_SEC = 68;     // accelerated modifier
    public static final int WARN_BEFORE_SEC = 10;
    public static final double CORE_PROTECTED_RADIUS = 20.0;
    public static final double VOID_PULSE_RADIUS = 22.0;
    public static final double CHECKPOINT_PROTECTED_RADIUS = 4.0;
    public static final double FALL_DAMAGE_FACTOR_1_8 = 0.35;
    public static final int COLLAPSE_WAVES = 5;
    public static final int SHARD_DROP_EVERY_SEC = 4;

    public enum EventType {
        RIFT_COLLAPSE("Colapso de Puentes", 25, "\u00a75\u26a0 COLAPSO DE PUENTES", "\u00a7dLos fragmentos exteriores colapsan"),
        SHARD_RAIN("Lluvia de Fragmentos", 20, "\u00a7d\u2726 LLUVIA DE FRAGMENTOS", "\u00a7fRecoge cristales en el centro"),
        VOID_PULSE("Pulso de Gravedad", 15, "\u00a7b\u2726 PULSO DE GRAVEDAD", "\u00a7fGravedad reducida en el n\u00facleo");

        public final String displayName;
        public final int durationSeconds;
        public final String title;
        public final String subtitle;

        EventType(String displayName, int durationSeconds, String title, String subtitle) {
            this.displayName = displayName;
            this.durationSeconds = durationSeconds;
            this.title = title;
            this.subtitle = subtitle;
        }
    }

    public enum ShardReward {
        GOLD_2(2, 0, "\u00a76+2 Oro \u00a77(Fragmento de Grieta)"),
        EMERALD_1(0, 1, "\u00a7a+1 Esmeralda \u00a77(Fragmento de Grieta)");

        public final int gold;
        public final int emerald;
        public final String actionBar;

        ShardReward(int gold, int emerald, String actionBar) {
            this.gold = gold;
            this.emerald = emerald;
            this.actionBar = actionBar;
        }
    }

    public static final class BlockSnapshot {
        public final int x;
        public final int y;
        public final int z;
        public final String materialName;
        public final String blockData;
        public final byte legacyData;
        public final int wave;

        public BlockSnapshot(int x, int y, int z, String materialName, String blockData, byte legacyData, int wave) {
            this.x = x;
            this.y = y;
            this.z = z;
            this.materialName = materialName;
            this.blockData = blockData;
            this.legacyData = legacyData;
            this.wave = wave;
        }
    }

    public static final class TickAction {
        public final EventType warnEvent;
        public final EventType startEvent;
        public final EventType endEvent;
        public final EventType activeEvent;
        public final int remainingSeconds;
        public final int collapseWaveIndex; // -1 when not collapsing
        public final boolean dropShards;

        TickAction(EventType warnEvent, EventType startEvent, EventType endEvent,
                   EventType activeEvent, int remainingSeconds, int collapseWaveIndex, boolean dropShards) {
            this.warnEvent = warnEvent;
            this.startEvent = startEvent;
            this.endEvent = endEvent;
            this.activeEvent = activeEvent;
            this.remainingSeconds = remainingSeconds;
            this.collapseWaveIndex = collapseWaveIndex;
            this.dropShards = dropShards;
        }

        public static TickAction idle() {
            return new TickAction(null, null, null, null, 0, -1, false);
        }
    }

    private static final class ArenaState {
        int nextIndex = 0;
        int nextStartSec;
        int warnedForStartSec = -1;
        EventType active = null;
        int activeStartSec = -1;
        int activeEndSec = -1;
        int lastProcessedSec = -1;
        int lastShardDropSec = -1;
        int lastCollapseWave = -1;
        final int intervalSec;
        final List<BlockSnapshot> savedBlocks = new ArrayList<>();
        final Set<String> removedKeys = new HashSet<>();

        ArenaState(int firstStartSec, int intervalSec) {
            this.nextStartSec = firstStartSec;
            this.intervalSec = intervalSec;
        }
    }

    private final Map<String, ArenaState> states = new HashMap<>();
    private final Set<UUID> voidPulseProtected = new HashSet<>();

    public void configureArena(String arenaId, int firstStartSec, int intervalSec) {
        if (arenaId == null || arenaId.isEmpty()) return;
        int first = Math.max(WARN_BEFORE_SEC + 1, firstStartSec);
        int interval = Math.max(40, intervalSec);
        states.put(arenaId, new ArenaState(first, interval));
    }

    public void configureArena(String arenaId, boolean fastEvents) {
        if (fastEvents) {
            configureArena(arenaId, 60, FAST_INTERVAL_SEC);
        } else {
            configureArena(arenaId, DEFAULT_FIRST_EVENT_SEC, DEFAULT_INTERVAL_SEC);
        }
    }

    private ArenaState ensureState(String arenaId) {
        ArenaState st = states.get(arenaId);
        if (st == null) {
            st = new ArenaState(DEFAULT_FIRST_EVENT_SEC, DEFAULT_INTERVAL_SEC);
            states.put(arenaId, st);
        }
        return st;
    }

    public TickAction advance(String arenaId, int matchSeconds) {
        if (arenaId == null || matchSeconds < 0) return TickAction.idle();
        ArenaState st = ensureState(arenaId);
        if (matchSeconds == st.lastProcessedSec) {
            return new TickAction(null, null, null, st.active,
                st.active == null ? 0 : Math.max(0, st.activeEndSec - matchSeconds), -1, false);
        }
        st.lastProcessedSec = matchSeconds;

        EventType warn = null;
        EventType start = null;
        EventType end = null;
        int waveIdx = -1;
        boolean dropShards = false;

        if (st.active != null && matchSeconds >= st.activeEndSec) {
            end = st.active;
            st.active = null;
            st.activeStartSec = -1;
            st.activeEndSec = -1;
            st.lastShardDropSec = -1;
            st.lastCollapseWave = -1;
            st.nextIndex = (st.nextIndex + 1) % EventType.values().length;
            st.nextStartSec = matchSeconds + st.intervalSec;
        }

        if (st.active == null) {
            int warnAt = st.nextStartSec - WARN_BEFORE_SEC;
            if (matchSeconds >= warnAt && matchSeconds < st.nextStartSec && st.warnedForStartSec != st.nextStartSec) {
                warn = EventType.values()[st.nextIndex];
                st.warnedForStartSec = st.nextStartSec;
            }
            if (matchSeconds >= st.nextStartSec) {
                start = EventType.values()[st.nextIndex];
                st.active = start;
                st.activeStartSec = matchSeconds;
                st.activeEndSec = matchSeconds + start.durationSeconds;
                st.lastShardDropSec = -1;
                st.lastCollapseWave = -1;
            }
        }

        if (st.active == EventType.RIFT_COLLAPSE) {
            int elapsed = Math.max(0, matchSeconds - st.activeStartSec);
            int w = Math.min(COLLAPSE_WAVES - 1, elapsed / Math.max(1, (EventType.RIFT_COLLAPSE.durationSeconds - 5) / COLLAPSE_WAVES));
            if (w > st.lastCollapseWave && elapsed < EventType.RIFT_COLLAPSE.durationSeconds - 3) {
                st.lastCollapseWave = w;
                waveIdx = w;
            }
        } else if (st.active == EventType.SHARD_RAIN) {
            if (st.lastShardDropSec < 0 || matchSeconds - st.lastShardDropSec >= SHARD_DROP_EVERY_SEC) {
                st.lastShardDropSec = matchSeconds;
                dropShards = true;
            }
        }

        int rem = st.active == null ? 0 : Math.max(0, st.activeEndSec - matchSeconds);
        return new TickAction(warn, start, end, st.active, rem, waveIdx, dropShards);
    }

    public EventType activeEvent(String arenaId) {
        ArenaState st = states.get(arenaId);
        return st == null ? null : st.active;
    }

    public static String shortHudLabel(EventType type) {
        if (type == null) return "";
        switch (type) {
            case RIFT_COLLAPSE: return "\u00a7c\u00a1COLAPSO!";
            case SHARD_RAIN: return "\u00a7d\u00a1FRAGMENTOS!";
            case VOID_PULSE: return "\u00a7b\u00a1PULSO!";
            default: return type.displayName;
        }
    }

    public static BossBarService.Color bossBarColor(EventType type) {
        if (type == null) return BossBarService.Color.YELLOW;
        switch (type) {
            case RIFT_COLLAPSE: return BossBarService.Color.RED;
            case SHARD_RAIN: return BossBarService.Color.PURPLE;
            case VOID_PULSE: return BossBarService.Color.BLUE;
            default: return BossBarService.Color.PURPLE;
        }
    }

    public static String bossBarText(EventType type, int remainingSeconds) {
        int s = Math.max(0, remainingSeconds);
        if (type == null) return "";
        switch (type) {
            case RIFT_COLLAPSE: return "\u00a7c\u2716 COLAPSO DE PUENTES \u00b7 \u00a7f" + s + "s";
            case SHARD_RAIN: return "\u00a7d\u2726 LLUVIA DE FRAGMENTOS \u00b7 \u00a7f" + s + "s";
            case VOID_PULSE: return "\u00a7b\u2604 PULSO DE GRAVEDAD \u00b7 \u00a7f" + s + "s";
            default: return type.displayName + " \u00b7 " + s + "s";
        }
    }

    public static String warnBossBarText(EventType type, int remainingSeconds) {
        int s = Math.max(0, remainingSeconds);
        return "\u00a7e\u26a1 \u00a1" + (type == null ? "Evento" : type.displayName) + " en " + s + "s!";
    }

    public int secondsUntilNextEvent(String arenaId, int matchSeconds) {
        ArenaState st = ensureState(arenaId);
        if (st.active != null) return Math.max(0, st.activeEndSec - matchSeconds);
        return Math.max(0, st.nextStartSec - matchSeconds);
    }

    /** Clean compact line for FRACTURE scoreboard synchronized with BossBar colors. */
    public String hudEventLine(String arenaId, int matchSeconds) {
        ArenaState st = ensureState(arenaId);
        if (st.active != null) {
            int rem = Math.max(0, st.activeEndSec - matchSeconds);
            return shortHudLabel(st.active) + " \u00a7f" + rem + "s";
        }
        int wait = Math.max(0, st.nextStartSec - matchSeconds);
        int mins = wait / 60;
        int secs = wait % 60;
        String tCol = wait <= WARN_BEFORE_SEC ? "\u00a7e" : "\u00a7d";
        return String.format(Locale.ROOT, "\u00a7fEvento: %s%02d:%02d", tCol, mins, secs);
    }

    public void saveBlock(String arenaId, BlockSnapshot snap) {
        if (arenaId == null || snap == null) return;
        ArenaState st = ensureState(arenaId);
        String key = snap.x + ":" + snap.y + ":" + snap.z;
        if (st.removedKeys.add(key)) {
            st.savedBlocks.add(snap);
        }
    }

    public List<BlockSnapshot> savedBlocks(String arenaId) {
        ArenaState st = states.get(arenaId);
        return st == null ? Collections.emptyList() : Collections.unmodifiableList(st.savedBlocks);
    }

    public List<BlockSnapshot> popRestoreAll(String arenaId) {
        ArenaState st = states.get(arenaId);
        if (st == null || st.savedBlocks.isEmpty()) return Collections.emptyList();
        List<BlockSnapshot> copy = new ArrayList<>(st.savedBlocks);
        st.savedBlocks.clear();
        st.removedKeys.clear();
        return copy;
    }

    public boolean isVoidPulseProtected(UUID id) {
        return id != null && voidPulseProtected.contains(id);
    }

    public void setVoidPulseProtected(UUID id, boolean protectedFlag) {
        if (id == null) return;
        if (protectedFlag) voidPulseProtected.add(id);
        else voidPulseProtected.remove(id);
    }

    public void clearArena(String arenaId) {
        states.remove(arenaId);
    }

    public void clearAll() {
        states.clear();
        voidPulseProtected.clear();
    }

    /**
     * Eligibility check for RIFT_COLLAPSE blocks:
     * Excludes the central core (r <= 20), all 4 cardinal checkpoints (r <= 4),
     * and any protected bed/forge/island-spawn coordinate.
     * Targets floating L-bridge segments and outer fractured flanking arcs.
     */
    public static boolean isCollapsibleCell(int x, int y, int z,
                                            List<double[]> protectedCenters,
                                            double protectedRadius,
                                            boolean isSolid) {
        if (!isSolid || y < 58 || y > 70) return false;
        double rSq = (double) x * x + (double) z * z;
        if (rSq <= CORE_PROTECTED_RADIUS * CORE_PROTECTED_RADIUS) return false;

        // Protect 4 cardinal checkpoints at (0, +-35) and (+-35, 0)
        int[][] checkpoints = {{0, -35}, {35, 0}, {0, 35}, {-35, 0}};
        for (int[] cp : checkpoints) {
            double dx = x - cp[0];
            double dz = z - cp[1];
            if (dx * dx + dz * dz <= CHECKPOINT_PROTECTED_RADIUS * CHECKPOINT_PROTECTED_RADIUS) return false;
        }

        // Protect team islands / beds / forges / spawns
        if (protectedCenters != null) {
            double prSq = protectedRadius * protectedRadius;
            for (double[] c : protectedCenters) {
                if (c == null || c.length < 2) continue;
                double dx = x - c[0];
                double dz = z - c[1];
                if (dx * dx + dz * dz <= prSq) return false;
            }
        }

        // Only target outer ring beyond core: broken L-bridge corridors and outer flanking arcs
        return rSq <= 46.0 * 46.0;
    }

    public static boolean isInsideVoidPulse(double dx, double dz) {
        return dx * dx + dz * dz <= VOID_PULSE_RADIUS * VOID_PULSE_RADIUS;
    }

    public static double fallDamageMultiplier(boolean eventActive, boolean insideCore) {
        return (eventActive && insideCore) ? FALL_DAMAGE_FACTOR_1_8 : 1.0;
    }

    /** Deterministic/balanced reward picker: 75% +2 Gold, 25% +1 Emerald. */
    public static ShardReward rollShardReward(int roll0to99) {
        int v = Math.floorMod(roll0to99, 100);
        return v < 25 ? ShardReward.EMERALD_1 : ShardReward.GOLD_2;
    }

    public static ShardReward rollShardReward(Random rng) {
        return rollShardReward(rng == null ? 0 : rng.nextInt(100));
    }

    /** Exact shard spawn points: 4 core quadrants + 4 cardinal checkpoints at r=35. */
    public static int[][] shardSpawnPoints() {
        return new int[][]{
            {9, 66, 9}, {-9, 66, 9}, {9, 66, -9}, {-9, 66, -9},
            {0, 66, -35}, {35, 66, 0}, {0, 66, 35}, {-35, 66, 0}
        };
    }

    /** Deterministic wave index 0..COLLAPSE_WAVES-1 from distance to collapse center. */
    public static int waveForCoord(int x, int z) {
        int h = Math.abs(x * 31 + z * 17);
        return h % COLLAPSE_WAVES;
    }
}
