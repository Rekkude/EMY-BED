package io.recodex.bedwars.platform;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Pure-Java engine for RadialRadiation (safe cylinder shrinking by match phase/time
 * with an anti-skybase ceiling Y above islands/beds):
 * - CLASSIC: "Zona de Radiaci\u00f3n" (progressive gradual damage)
 * - BLITZ: "Impuesto de Cobard\u00eda" (drains Oro to La Banca, x2 for Millonario; light damage only at 0 Oro)
 * - FRACTURE: "Corrupci\u00f3n de Grieta" (gradual damage + BossBar hint without overwriting GRADO / Doble Grieta)
 * Zero Bukkit dependencies: 1.8.8 / 1.21.4 safe and deterministically testable.
 */
public final class RadialRadiation {
    public enum Mode {
        CLASSIC("Zona de Radiaci\u00f3n"),
        BLITZ("Impuesto de Cobard\u00eda"),
        FRACTURE("Corrupci\u00f3n de Grieta");

        public final String displayName;

        Mode(String displayName) {
            this.displayName = displayName;
        }
    }

    public static final int DEFAULT_GRACE_SECONDS = 3;
    public static final long ATTRIBUTION_WINDOW_MS = 8_000L;
    public static final double DEFAULT_BASE_RADIUS = 88.0;
    public static final double DEFAULT_MIN_RADIUS = 24.0;
    public static final double DEFAULT_CEILING_OFFSET = 28.0; // above island/bed Y (e.g. 64 + 28 = 92)
    public static final double DEFAULT_BASE_DAMAGE = 1.0;
    public static final double DEFAULT_DAMAGE_STEP_PER_5S = 0.5;
    public static final double DEFAULT_MAX_DAMAGE = 4.0;
    public static final int DEFAULT_BLITZ_GOLD_TAX = 3;
    public static final double BLITZ_ZERO_GOLD_DAMAGE = 1.0;

    public static final class TickResult {
        public final boolean outsideSafeCylinder;
        public final boolean inGrace;
        public final boolean shouldWarn;
        public final double damage;
        public final int goldDrainedToBank;
        public final UUID killAttribution; // non-null if pushed <= 8s ago
        public final String actionBar;

        TickResult(boolean outsideSafeCylinder, boolean inGrace, boolean shouldWarn,
                   double damage, int goldDrainedToBank, UUID killAttribution, String actionBar) {
            this.outsideSafeCylinder = outsideSafeCylinder;
            this.inGrace = inGrace;
            this.shouldWarn = shouldWarn;
            this.damage = damage;
            this.goldDrainedToBank = goldDrainedToBank;
            this.killAttribution = killAttribution;
            this.actionBar = actionBar;
        }

        public static TickResult safe() {
            return new TickResult(false, false, false, 0.0, 0, null, null);
        }
    }

    private static final class AttackerStamp {
        final UUID attacker;
        final long timeMs;

        AttackerStamp(UUID attacker, long timeMs) {
            this.attacker = attacker;
            this.timeMs = timeMs;
        }
    }

    private final Map<UUID, Integer> outsideSeconds = new HashMap<>();
    private final Map<UUID, AttackerStamp> lastHit = new HashMap<>();

    public double safeRadiusFor(double baseRadius, int matchSeconds) {
        double start = baseRadius > 0.0 ? baseRadius : DEFAULT_BASE_RADIUS;
        if (matchSeconds < 120) return start;
        double steps = (matchSeconds - 120) / 60.0;
        double shrunk = start - (steps * 12.0);
        return Math.max(DEFAULT_MIN_RADIUS, shrunk);
    }

    public double ceilingYFor(double maxIslandY) {
        return maxIslandY + DEFAULT_CEILING_OFFSET;
    }

    public boolean isOutsideCylinder(double x, double y, double z,
                                     double centerX, double centerZ,
                                     double safeRadius, double ceilingY) {
        double dx = x - centerX;
        double dz = z - centerZ;
        if ((dx * dx + dz * dz) > (safeRadius * safeRadius)) return true;
        return y > ceilingY;
    }

    public void recordEnemyHit(UUID victim, UUID attacker, long nowMs) {
        if (victim == null || attacker == null || victim.equals(attacker)) return;
        lastHit.put(victim, new AttackerStamp(attacker, nowMs));
    }

    public UUID recentAttacker(UUID victim, long nowMs) {
        if (victim == null) return null;
        AttackerStamp st = lastHit.get(victim);
        if (st == null) return null;
        return (nowMs - st.timeMs) <= ATTRIBUTION_WINDOW_MS ? st.attacker : null;
    }

    public TickResult tickPlayer(UUID playerId,
                                 Mode mode,
                                 boolean playingAndAlive,
                                 double x, double y, double z,
                                 double centerX, double centerZ,
                                 double safeRadius, double ceilingY,
                                 int playerBlitzGold,
                                 boolean isMillionaire,
                                 long nowMs) {
        if (playerId == null || mode == null || !playingAndAlive) {
            if (playerId != null) outsideSeconds.remove(playerId);
            return TickResult.safe();
        }
        boolean outside = isOutsideCylinder(x, y, z, centerX, centerZ, safeRadius, ceilingY);
        if (!outside) {
            outsideSeconds.remove(playerId);
            return TickResult.safe();
        }

        int secs = outsideSeconds.getOrDefault(playerId, 0) + 1;
        outsideSeconds.put(playerId, secs);
        UUID attribution = recentAttacker(playerId, nowMs);

        if (secs <= DEFAULT_GRACE_SECONDS) {
            int rem = DEFAULT_GRACE_SECONDS - secs + 1;
            String warn = "\u00a7e\u26a0 " + mode.displayName + " \u00a78\u2022 \u00a7fVuelve en \u00a7c" + rem + "s";
            return new TickResult(true, true, true, 0.0, 0, attribution, warn);
        }

        int over = secs - DEFAULT_GRACE_SECONDS;
        if (mode == Mode.BLITZ) {
            int mult = isMillionaire ? 2 : 1;
            int tax = DEFAULT_BLITZ_GOLD_TAX * mult;
            int drained = Math.min(Math.max(0, playerBlitzGold), tax);
            double dmg = (playerBlitzGold <= 0) ? BLITZ_ZERO_GOLD_DAMAGE : 0.0;
            String bar = (drained > 0)
                ? "\u00a76\u26a0 " + mode.displayName + " \u00a78\u2022 \u00a7c-" + drained + " Oro \u00a77(La Banca)"
                : "\u00a7c\u26a0 " + mode.displayName + " \u00a78\u2022 \u00a7f0 Oro (-" + dmg + " HP)";
            return new TickResult(true, false, false, dmg, drained, attribution, bar);
        }

        double dmg = Math.min(DEFAULT_MAX_DAMAGE, DEFAULT_BASE_DAMAGE + ((over - 1) / 5) * DEFAULT_DAMAGE_STEP_PER_5S);
        String col = (mode == Mode.FRACTURE) ? "\u00a7d" : "\u00a7c";
        String bar = col + "\u26a0 " + mode.displayName + " \u00a78\u2022 \u00a7f-" + dmg + " HP";
        return new TickResult(true, false, false, dmg, 0, attribution, bar);
    }

    public int graceSecondsFor(UUID playerId) {
        return playerId == null ? 0 : outsideSeconds.getOrDefault(playerId, 0);
    }

    public void clearPlayer(UUID playerId) {
        if (playerId == null) return;
        outsideSeconds.remove(playerId);
        lastHit.remove(playerId);
    }

    public void resetArena() {
        outsideSeconds.clear();
        lastHit.clear();
    }
}
