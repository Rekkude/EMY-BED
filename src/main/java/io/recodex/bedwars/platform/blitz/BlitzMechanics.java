package io.recodex.bedwars.platform.blitz;

import java.util.*;

/**
 * Decoupled pure-Java core policies for BLITZ mode (MIT Clean-Room).
 * Zero coupling to CLASSIC mechanics; safe for both 1.8.8 and 1.21.4.
 */
public final class BlitzMechanics {

    public static final class ResourcePulsePolicy {
        public static final int DEFAULT_INTERVAL_SEC = 35;
        public static final String ACTION_BAR = "\u00a7b\u25b8 Pulso de Recursos \u00a7f\u00a1Aprovecha los generadores!";

        public static boolean shouldTrigger(boolean enabled, boolean isLive, int elapsedSec, int intervalSec) {
            if (!enabled || !isLive || elapsedSec <= 0 || intervalSec <= 0) return false;
            return (elapsedSec % intervalSec) == 0;
        }

        public static int nextPulseIn(int elapsedSec, int intervalSec) {
            if (intervalSec <= 0) return 0;
            int rem = intervalSec - (Math.max(0, elapsedSec) % intervalSec);
            return rem == 0 ? intervalSec : rem;
        }
    }

    public static final class IncursionPolicy {
        public static final int DEFAULT_START_SEC = 120;
        public static final double DEFAULT_RADIUS_SQ = 144.0; // 12 blocks

        public static boolean isIncursionActive(boolean enabled, int elapsedSec, int startSec,
                                                boolean rivalBedAlive, boolean attackerInvisible,
                                                double distSqToRivalBed, double radiusSq) {
            if (!enabled || elapsedSec < startSec || !rivalBedAlive || attackerInvisible) return false;
            return distSqToRivalBed <= radiusSq;
        }
    }

    public static final class InnerRegenPolicy {
        public static final double DEFAULT_RADIUS_SQ = 100.0; // 10 blocks
        public static final long DEFAULT_COMBAT_LOCK_MS = 4000L;

        public static boolean canRegen(boolean enabled, boolean bedAlive, boolean isEndgame,
                                       double distSqToOwnSpawn, double radiusSq,
                                       long msSinceLastDamage, long combatLockMs) {
            if (!enabled || !bedAlive || isEndgame) return false;
            if (distSqToOwnSpawn > radiusSq) return false;
            return msSinceLastDamage >= combatLockMs;
        }
    }

    public static final class LastBreathPolicy {
        public static final long DEFAULT_DURATION_MS = 6000L;
        public static final String ACTION_BAR = "\u00a7c\u25b8 \u00a7l\u00daLTIMO ALIENTO \u00a77\u2022 \u00a7f\u00a1Contrataque final!";

        private final Map<String, Long> activeUntilByTeam = new HashMap<>();
        private final Set<String> triggeredTeams = new HashSet<>();

        private static String key(String arenaId, int teamId) {
            return arenaId + ":" + teamId;
        }

        public boolean triggerOnce(String arenaId, int teamId, long nowMs, long durationMs) {
            String k = key(arenaId, teamId);
            if (!triggeredTeams.add(k)) return false;
            activeUntilByTeam.put(k, nowMs + Math.max(0L, durationMs));
            return true;
        }

        public boolean isActive(String arenaId, int teamId, long nowMs) {
            Long until = activeUntilByTeam.get(key(arenaId, teamId));
            return until != null && nowMs < until;
        }

        public void clearArena(String arenaId) {
            String prefix = arenaId + ":";
            activeUntilByTeam.keySet().removeIf(k -> k.startsWith(prefix));
            triggeredTeams.removeIf(k -> k.startsWith(prefix));
        }

        public void clearAll() {
            activeUntilByTeam.clear();
            triggeredTeams.clear();
        }
    }

    public static final class BlitzState {
        public final LastBreathPolicy lastBreath = new LastBreathPolicy();
        private final Set<String> activeIncursionArenas = new HashSet<>();
        private final Map<UUID, Long> lastDamageMs = new HashMap<>();

        public void recordDamage(UUID playerId, long nowMs) {
            if (playerId != null) lastDamageMs.put(playerId, nowMs);
        }

        public long msSinceLastDamage(UUID playerId, long nowMs) {
            Long last = lastDamageMs.get(playerId);
            return last == null ? Long.MAX_VALUE : Math.max(0L, nowMs - last);
        }

        public void clearPlayer(UUID playerId) {
            lastDamageMs.remove(playerId);
        }

        public void setIncursion(String arenaId, boolean active) {
            if (active) activeIncursionArenas.add(arenaId);
            else activeIncursionArenas.remove(arenaId);
        }

        public boolean hasIncursion(String arenaId) {
            return activeIncursionArenas.contains(arenaId);
        }

        public String hudStatusLine(String arenaId, int elapsedSec, int pulseIntervalSec, boolean isEndgame) {
            if (isEndgame) return "\u00a7eMuerte S\u00fabita";
            if (hasIncursion(arenaId)) return "\u00a7c\u00a7lINCURSI\u00d3N";
            return "\u00a7bPulso en " + ResourcePulsePolicy.nextPulseIn(elapsedSec, pulseIntervalSec) + "s";
        }

        public void clearArena(String arenaId) {
            lastBreath.clearArena(arenaId);
            activeIncursionArenas.remove(arenaId);
        }

        public void clearAll() {
            lastBreath.clearAll();
            activeIncursionArenas.clear();
            lastDamageMs.clear();
        }
    }

    private BlitzMechanics() {}
}
