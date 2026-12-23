package io.recodex.bedwars.platform.shop;

import java.util.*;

/**
 * Clean-room MIT pure-Java mechanics for EMY-BED CLASSIC:
 * - Adaptive 5-tier bed defense evolution + recycling
 * - Calibrated TNT / Fireball linear falloff impulses
 * - Siege Pulse cooldown, Bounty streaks, Recall channeling, Clutch Pad geometry
 */
public final class ClassicMechanics {
    public enum ClassicProfile { PURO, PLUS }

    public enum DefenseLayer {
        NONE(0, "Sin capa", "AIR", "AIR", 1, 0, ShopCatalog.Currency.IRON),
        WOOL(1, "Lana", "WHITE_WOOL", "WOOL", 16, 4, ShopCatalog.Currency.IRON),
        WOOD(2, "Madera", "OAK_PLANKS", "WOOD", 16, 4, ShopCatalog.Currency.GOLD),
        END_STONE(3, "Piedra del End", "END_STONE", "ENDER_STONE", 12, 24, ShopCatalog.Currency.IRON),
        GLASS(4, "Cristal Anti-TNT", "GLASS", "GLASS", 4, 12, ShopCatalog.Currency.IRON),
        OBSIDIAN(5, "Obsidiana", "OBSIDIAN", "OBSIDIAN", 4, 4, ShopCatalog.Currency.EMERALD);

        public final int level;
        public final String displayEs;
        public final String materialModern;
        public final String materialLegacy;
        public final int bundleSize;
        public final int bundlePrice;
        public final ShopCatalog.Currency currency;

        DefenseLayer(int level, String displayEs, String materialModern, String materialLegacy,
                     int bundleSize, int bundlePrice, ShopCatalog.Currency currency) {
            this.level = level;
            this.displayEs = displayEs;
            this.materialModern = materialModern;
            this.materialLegacy = materialLegacy;
            this.bundleSize = bundleSize;
            this.bundlePrice = bundlePrice;
            this.currency = currency;
        }

        public static DefenseLayer byLevel(int lv) {
            for (DefenseLayer l : values()) if (l.level == lv) return l;
            return NONE;
        }

        public static DefenseLayer fromMaterialName(String name) {
            if (name == null) return NONE;
            String m = name.toUpperCase(Locale.ROOT);
            if (m.equals("AIR")) return NONE;
            if (m.endsWith("WOOL")) return WOOL;
            if (m.endsWith("PLANKS") || m.equals("WOOD")) return WOOD;
            if (m.equals("END_STONE") || m.equals("ENDER_STONE")) return END_STONE;
            if (m.contains("GLASS")) return GLASS;
            if (m.equals("OBSIDIAN")) return OBSIDIAN;
            return NONE;
        }
    }

    public static final class AdaptivePlan {
        public final int currentMinLevel;
        public final int coveredCount; // blocks >= 1
        public final DefenseLayer nextLayer; // null if all 8 are OBSIDIAN
        public final List<Integer> indicesToReplace;
        public final Map<DefenseLayer, Integer> recycledCounts;

        public AdaptivePlan(int currentMinLevel, int coveredCount, DefenseLayer nextLayer,
                            List<Integer> indicesToReplace, Map<DefenseLayer, Integer> recycledCounts) {
            this.currentMinLevel = currentMinLevel;
            this.coveredCount = coveredCount;
            this.nextLayer = nextLayer;
            this.indicesToReplace = indicesToReplace;
            this.recycledCounts = recycledCounts;
        }

        public boolean isMaxed() { return nextLayer == null; }
        public int neededBlocks() { return indicesToReplace.size(); }
    }

    /**
     * Plans a 1-click adaptive upgrade over the 8 bed shell positions.
     * Replaces ONLY AIR or player-placed blocks strictly weaker than nextLayer.
     * Never touches protected/map blocks or the bed itself.
     */
    public static AdaptivePlan planAdaptiveDefense(int[] shellLevels, boolean[] playerPlaced, boolean[] blocked) {
        int minLv = 5;
        int covered = 0;
        boolean anyUpgradable = false;
        for (int i = 0; i < shellLevels.length; i++) {
            int lv = Math.max(0, Math.min(5, shellLevels[i]));
            if (lv > 0) covered++;
            if (blocked[i]) continue;
            if (lv == 0 || playerPlaced[i]) {
                if (lv < minLv) minLv = lv;
                if (lv < 5) anyUpgradable = true;
            }
        }
        if (!anyUpgradable || minLv >= 5) {
            return new AdaptivePlan(5, covered, null, Collections.emptyList(), Collections.emptyMap());
        }
        DefenseLayer target = DefenseLayer.byLevel(minLv + 1);
        List<Integer> toReplace = new ArrayList<>();
        Map<DefenseLayer, Integer> recycled = new LinkedHashMap<>();
        for (int i = 0; i < shellLevels.length; i++) {
            if (blocked[i]) continue;
            int lv = Math.max(0, Math.min(5, shellLevels[i]));
            if (lv == 0) {
                toReplace.add(i);
            } else if (playerPlaced[i] && lv < target.level) {
                toReplace.add(i);
                DefenseLayer old = DefenseLayer.byLevel(lv);
                recycled.put(old, recycled.getOrDefault(old, 0) + 1);
            }
        }
        return new AdaptivePlan(minLv, covered, target, toReplace, recycled);
    }

    public static final class BlastVelocity {
        public final double vx, vy, vz;
        public final double damage;
        public final boolean hit;

        public BlastVelocity(double vx, double vy, double vz, double damage, boolean hit) {
            this.vx = vx;
            this.vy = vy;
            this.vz = vz;
            this.damage = damage;
            this.hit = hit;
        }
    }

    public static final class JumpProfile {
        public final double radius;
        public final double minFalloff;
        public final double horizontalPower;
        public final double verticalBoost;
        public final double maxHorizontal;
        public final double maxVertical;
        public final double selfDamageCap;
        public final double airborneBonus;
        public final boolean useLookWhenUnderFeet;

        public JumpProfile(double radius, double minFalloff, double horizontalPower, double verticalBoost,
                           double maxHorizontal, double maxVertical, double selfDamageCap,
                           double airborneBonus, boolean useLookWhenUnderFeet) {
            this.radius = radius;
            this.minFalloff = minFalloff;
            this.horizontalPower = horizontalPower;
            this.verticalBoost = verticalBoost;
            this.maxHorizontal = maxHorizontal;
            this.maxVertical = maxVertical;
            this.selfDamageCap = selfDamageCap;
            this.airborneBonus = airborneBonus;
            this.useLookWhenUnderFeet = useLookWhenUnderFeet;
        }
    }

    public static final JumpProfile TNT_JUMP_DEFAULT = new JumpProfile(
            6.2, 0.20, 1.82, 0.90, 1.90, 1.08, 4.0, 0.10, false);
    public static final JumpProfile FIREBALL_JUMP_DEFAULT = new JumpProfile(
            5.0, 0.55, 2.0, 1.2, 2.4, 1.5, 2.0, 0.0, false);

    public static final double TNT_RADIUS = TNT_JUMP_DEFAULT.radius;
    public static final double TNT_MAX_HORIZ = TNT_JUMP_DEFAULT.maxHorizontal;
    public static final double TNT_MAX_VERT = TNT_JUMP_DEFAULT.maxVertical;
    public static final double TNT_SELF_MAX_DMG = TNT_JUMP_DEFAULT.selfDamageCap;

    public static final double FIREBALL_RADIUS = FIREBALL_JUMP_DEFAULT.radius;
    public static final double FIREBALL_MAX_HORIZ = FIREBALL_JUMP_DEFAULT.maxHorizontal;
    public static final double FIREBALL_MAX_VERT = FIREBALL_JUMP_DEFAULT.maxVertical;
    public static final double FIREBALL_SELF_MAX_DMG = FIREBALL_JUMP_DEFAULT.selfDamageCap;

    /** Legacy convenience overload using default profiles. */
    public static BlastVelocity computeBlastVelocity(boolean isFireball, double dx, double dy, double dz, boolean isSelf) {
        return computeBlastVelocity(isFireball ? FIREBALL_JUMP_DEFAULT : TNT_JUMP_DEFAULT, dx, dy, dz, 0.0, 0.0, true, isSelf);
    }

    /** Radial blast velocity plus 35% of the player's current horizontal inertia (natural jump momentum). */
    public static BlastVelocity computeBlastVelocityWithInertia(
            JumpProfile p, double dx, double dy, double dz,
            double curVx, double curVz, boolean onGround, boolean isSelf) {
        BlastVelocity base = computeBlastVelocity(p, dx, dy, dz, 0.0, 0.0, onGround, isSelf);
        if (!base.hit) return base;
        double vx = base.vx + curVx * 0.35;
        double vz = base.vz + curVz * 0.35;
        double h = Math.sqrt(vx * vx + vz * vz);
        if (h > p.maxHorizontal && h > 1e-6) {
            vx = (vx / h) * p.maxHorizontal;
            vz = (vz / h) * p.maxHorizontal;
        }
        return new BlastVelocity(vx, base.vy, vz, base.damage, true);
    }

    /** Soft linear falloff blast velocity with NaN-free zero-distance handling and look-direction priority. */
    public static BlastVelocity computeBlastVelocity(
            JumpProfile p, double dx, double dy, double dz,
            double lookX, double lookZ, boolean onGround, boolean isSelf) {
        double dist = Math.sqrt(dx * dx + dy * dy + dz * dz);
        if (dist >= p.radius) return new BlastVelocity(0, 0, 0, 0, false);
        double falloff = Math.max(p.minFalloff, 1.0 - dist / p.radius);
        double distHoriz = Math.sqrt(dx * dx + dz * dz);
        double nx, nz;
        if (dist < 0.05 || distHoriz < 0.30) {
            // Strictly radial: directly underfoot gives neutral vertical jump only (no forced direction)
            nx = 0.0;
            nz = 0.0;
        } else {
            nx = dx / distHoriz;
            nz = dz / distHoriz;
        }
        double airMult = (!onGround && p.airborneBonus > 0.0) ? (1.0 + p.airborneBonus) : 1.0;
        double hMag = Math.min(p.maxHorizontal, p.horizontalPower * falloff * airMult);
        double vx = nx * hMag;
        double vz = nz * hMag;
        double curH = Math.sqrt(vx * vx + vz * vz);
        if (curH > p.maxHorizontal && curH > 1e-6) {
            double s = p.maxHorizontal / curH;
            vx *= s;
            vz *= s;
        }
        double vy = clamp(p.verticalBoost * (0.45 + 0.55 * falloff) * (dist < 0.05 ? 1.1 : 1.0), 0.0, p.maxVertical);
        double rawFalloff = Math.max(0.0, 1.0 - dist / p.radius);
        double dmg = isSelf ? clamp(p.selfDamageCap * rawFalloff, 0.0, p.selfDamageCap) : clamp(7.0 * rawFalloff + 1.0, 0.0, 8.0);
        if (Double.isNaN(vx) || Double.isNaN(vy) || Double.isNaN(vz)) {
            return new BlastVelocity(0.0, clamp(p.verticalBoost, 0.0, p.maxVertical), 0.0, dmg, true);
        }
        return new BlastVelocity(vx, vy, vz, dmg, true);
    }

    private static double clamp(double v, double lo, double hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    /** Minimalist 1-line TNT countdown using exact fuseTicks * 50 ms (Locale.US dot decimal). */
    public static String tntCountdownLabel(int remainingTicks) {
        int safeTicks = Math.max(0, remainingTicks);
        double secs = (safeTicks * 50L) / 1000.0;
        String formatted = String.format(Locale.US, "%.2fs", secs);
        if (secs > 1.50) return "\u00a7a" + formatted;
        if (secs >= 0.75) return "\u00a7e" + formatted;
        return "\u00a7c\u00a7l" + formatted;
    }

    /** Subtle fuse sound milestones only: 2.0s, 1.5s, 1.0s, 0.5s, 0.25s. */
    public static boolean isTntFuseMilestone(int remainingTicks) {
        return remainingTicks == 40 || remainingTicks == 30 || remainingTicks == 20
                || remainingTicks == 10 || remainingTicks == 5;
    }

    /** Idea 2: Siege Pulse 2.5s per-team cooldown. */
    public static final class SiegePulseCooldown {
        public static final long COOLDOWN_MS = 2500L;
        private final Map<String, Long> lastMs = new HashMap<>();

        public boolean allow(String teamKey, long nowMs) {
            Long prev = lastMs.get(teamKey);
            if (prev != null && nowMs - prev < COOLDOWN_MS) return false;
            lastMs.put(teamKey, nowMs);
            return true;
        }

        public void clearTeam(String teamKey) { lastMs.remove(teamKey); }
        public void clearAll() { lastMs.clear(); }
    }

    /** Idea 3: Bounty streaks (3+ consecutive kills). */
    public static final class BountyTracker {
        public static final int THRESHOLD = 3;
        private final Map<UUID, Integer> streaks = new HashMap<>();

        public int onKill(UUID killer) {
            int next = streaks.getOrDefault(killer, 0) + 1;
            streaks.put(killer, next);
            return next;
        }

        public boolean hasBounty(UUID id) {
            return streaks.getOrDefault(id, 0) >= THRESHOLD;
        }

        public int streak(UUID id) {
            return streaks.getOrDefault(id, 0);
        }

        /** Resets victim streak and returns true if victim carried a bounty. */
        public boolean onDeath(UUID victim) {
            Integer prev = streaks.remove(victim);
            return prev != null && prev >= THRESHOLD;
        }

        public void remove(UUID id) { streaks.remove(id); }
        public void clearAll() { streaks.clear(); }
        // First-blood / first-bed tracker & clean defense distance helper
        public static boolean isCleanDefense(double distSqToOwnBed) {
            return distSqToOwnBed >= 0.0 && distSqToOwnBed <= 100.0; // <= 10 blocks
        }
        public static final int MAX_BRIDGE_ANCHORS_PER_TEAM = 2;
        public static final long DECOY_COOLDOWN_MS = 8000L;
    }

    /** Retencion web utility (replaces Bomba de Humo): 16 Iron, 4s cooldown, 3.0s TTL, max 4 active/team. */
    public static final class TrapWebTracker {
        public static final int COST_IRON = 16;
        public static final long COOLDOWN_MS = 4000L;
        public static final long DURATION_MS = 3000L;
        public static final int MAX_ACTIVE_PER_TEAM = 4;
        public static final int MAX_WEBS = 3;
        private final Map<UUID, Long> lastThrowMs = new HashMap<>();

        public boolean canThrow(UUID player, int activeForTeam, long nowMs) {
            if (player == null || activeForTeam >= MAX_ACTIVE_PER_TEAM) return false;
            Long prev = lastThrowMs.get(player);
            return prev == null || (nowMs - prev) >= COOLDOWN_MS;
        }

        public boolean recordThrow(UUID player, int activeForTeam, long nowMs) {
            if (!canThrow(player, activeForTeam, nowMs)) return false;
            lastThrowMs.put(player, nowMs);
            return true;
        }

        public long remainingCooldownSec(UUID player, long nowMs) {
            Long prev = lastThrowMs.get(player);
            if (prev == null) return 0L;
            long rem = COOLDOWN_MS - (nowMs - prev);
            return rem <= 0L ? 0L : (rem + 999L) / 1000L;
        }

        /** Candidate relative offsets around impact (prioritizing impact center then horizontal neighbors). */
        public static int[][] candidateOffsets() {
            return new int[][] { {0, 0, 0}, {1, 0, 0}, {-1, 0, 0}, {0, 0, 1}, {0, 0, -1}, {0, 1, 0} };
        }

        public void remove(UUID player) { lastThrowMs.remove(player); }
        public void clearAll() { lastThrowMs.clear(); }
    }

    /** Team chat routing (!<msg> or /shout <msg> goes global in team matches). */
    public static final class ClassicChat {
        public static boolean shouldRouteToTeam(int teamSize, boolean isShout) {
            return teamSize >= 2 && !isShout;
        }

        public static boolean isBangShout(String message) {
            return message != null && message.startsWith("!") && message.trim().length() > 1;
        }

        public static String stripBangShout(String message) {
            if (!isBangShout(message)) return message == null ? "" : message;
            return message.substring(1).trim();
        }
    }

    /** Clean dragon-free CLASSIC endgame ladder (MIT Clean-Room). */
    public static final class ClassicEndgame {
        public static final boolean DRAGONS_ENABLED = false;
        public static final int REJOIN_SECONDS = 60;
        public static final int BED_DESTRUCTION_SEC = 1200; // 20:00
        public static final int UAV_INTERVAL_SEC = 25;
        public static final int UAV_DURATION_SEC = 4;
        public static final int BASE_FATIGUE_SEC = 25;
        public static final int DRAW_LIMIT_SEC = 1500; // 25:00

        public enum Stage { NORMAL, BED_DESTRUCTION, FINAL_DUEL, DRAW }

        public static Stage stageAt(int elapsedSeconds, int aliveTeams) {
            if (elapsedSeconds >= DRAW_LIMIT_SEC && aliveTeams > 1) return Stage.DRAW;
            if (aliveTeams == 2 && elapsedSeconds >= BED_DESTRUCTION_SEC) return Stage.FINAL_DUEL;
            if (elapsedSeconds >= BED_DESTRUCTION_SEC) return Stage.BED_DESTRUCTION;
            return Stage.NORMAL;
        }

        /** True during each 4-second Radar UAV pulse every 25s once beds are destroyed. */
        public static boolean isUavActive(int elapsedSeconds) {
            if (elapsedSeconds < BED_DESTRUCTION_SEC) return false;
            int offset = (elapsedSeconds - BED_DESTRUCTION_SEC) % UAV_INTERVAL_SEC;
            return offset < UAV_DURATION_SEC;
        }

        /** True if a player should enter Spectator Social on rejoin (bed broken while offline). */
        public static boolean rejoinAsSpectator(boolean bedAlive) {
            return !bedAlive;
        }
    }

    /** Smart Action Bar reminder while team bed is exposed (ONLY first 10 seconds of match). */
    public static final class ClassicBedGuard {
        public static final int REMINDER_WINDOW_SEC = 10;
        public static final String EXPOSED_ACTION_BAR = "\u00a7e\u26a0 \u00a1Protege tu cama! \u00a77(coloca bloques)";

        /** True only when the bed is alive, uncovered, and within the first 10 seconds. */
        public static boolean isExposed(boolean bedAlive, int adjacentDefenseBlocks, int elapsedSeconds) {
            return bedAlive && adjacentDefenseBlocks <= 0 && elapsedSeconds < REMINDER_WINDOW_SEC;
        }

        /** Legacy 2-arg helper assuming t=0. */
        public static boolean isExposed(boolean bedAlive, int adjacentDefenseBlocks) {
            return isExposed(bedAlive, adjacentDefenseBlocks, 0);
        }
    }

    /** Q-drop policy in CLASSIC: allow resources/blocks/utilities/tools in PLAYING, block prelobby/spectator/base wood sword. */
    public static final class ClassicDropPolicy {
        public static boolean canDrop(boolean inMatchLive, boolean isSpectator, boolean isStudio, boolean isLobbyItem, boolean isBaseWoodSword) {
            if (isStudio || !inMatchLive || isSpectator || isLobbyItem || isBaseWoodSword) return false;
            return true;
        }
    }

    /** Anti-abuse guard: invalidates resource drops thrown within 5s before player death. */
    public static final class DeathDropGuard {
        public static final long DEFAULT_LOCK_MS = 5000L;

        private static final class TrackedDrop {
            final UUID owner;
            final long droppedAtMs;
            TrackedDrop(UUID owner, long droppedAtMs) { this.owner = owner; this.droppedAtMs = droppedAtMs; }
        }

        private final Map<UUID, TrackedDrop> activeDrops = new HashMap<>();
        private final Set<UUID> blockedItems = new HashSet<>();

        public static boolean isResourceMaterial(String matName) {
            if (matName == null) return false;
            String m = matName.toUpperCase(Locale.ROOT);
            return m.equals("IRON_INGOT") || m.equals("GOLD_INGOT") || m.equals("DIAMOND") || m.equals("EMERALD");
        }

        public void recordDrop(UUID itemId, UUID ownerId, long nowMs, long lockMs) {
            if (itemId == null || ownerId == null) return;
            pruneExpired(nowMs, lockMs);
            activeDrops.put(itemId, new TrackedDrop(ownerId, nowMs));
        }

        public List<UUID> onOwnerDeath(UUID ownerId, long nowMs, long lockMs) {
            if (ownerId == null) return Collections.emptyList();
            List<UUID> invalidated = new ArrayList<>();
            Iterator<Map.Entry<UUID, TrackedDrop>> it = activeDrops.entrySet().iterator();
            while (it.hasNext()) {
                Map.Entry<UUID, TrackedDrop> en = it.next();
                if (nowMs - en.getValue().droppedAtMs > lockMs) {
                    it.remove();
                    continue;
                }
                if (ownerId.equals(en.getValue().owner)) {
                    blockedItems.add(en.getKey());
                    invalidated.add(en.getKey());
                    it.remove();
                }
            }
            return invalidated;
        }

        public boolean isBlocked(UUID itemId) {
            return itemId != null && blockedItems.contains(itemId);
        }

        public void consumeBlocked(UUID itemId) {
            blockedItems.remove(itemId);
        }

        private void pruneExpired(long nowMs, long lockMs) {
            activeDrops.entrySet().removeIf(en -> (nowMs - en.getValue().droppedAtMs) > lockMs);
        }

        public void clearAll() {
            activeDrops.clear();
            blockedItems.clear();
        }
    }

    /** Idea 4: Clutch Pad temporary glass offsets (5-block cross beneath feet). */
    public static int[][] clutchPadOffsets() {
        return new int[][] { {0, -1, 0}, {1, -1, 0}, {-1, -1, 0}, {0, -1, 1}, {0, -1, -1} };
    }

    /** Idea 6: Recall channeling (5.0s stand-still, 90s cooldown, zero >=0.5 HP damage). */
    public static final class RecallChannel {
        public static final long DURATION_MS = 5000L;
        public static final long COOLDOWN_MS = 90000L;
        public static final double MAX_MOVE_SQ = 0.15 * 0.15;
        public final double ox, oy, oz;
        public final long startMs;

        public RecallChannel(double ox, double oy, double oz, long startMs) {
            this.ox = ox;
            this.oy = oy;
            this.oz = oz;
            this.startMs = startMs;
        }

        public enum Status { CHANNELING, CANCELLED_MOVE, CANCELLED_DAMAGE, COMPLETE }

        public Status check(long nowMs, double x, double y, double z, boolean tookSignificantDamage) {
            if (tookSignificantDamage) return Status.CANCELLED_DAMAGE;
            double dx = x - ox, dy = y - oy, dz = z - oz;
            if (dx * dx + dy * dy + dz * dz > MAX_MOVE_SQ) return Status.CANCELLED_MOVE;
            if (nowMs - startMs >= DURATION_MS) return Status.COMPLETE;
            return Status.CHANNELING;
        }
    }

    /**
     * Policy for item pickup in CLASSIC: any living player in PLAYING (LIVE)
     * can pick up any item on the ground (generator drops, Q-drops from team or rivals).
     * Spectators, RESPAWNING, and prelobby players are blocked.
     */
    public static final class ClassicPickupPolicy {
        public static boolean canPickup(boolean sameArena, boolean isLive, boolean hasEconomy) {
            return sameArena && isLive && hasEconomy;
        }
    }

    /**
     * Pure-Java auto-loot summary & resource/block/utility filter for CLASSIC kills.
     */
    public static final class AutoLootTransfer {
        public final int iron;
        public final int gold;
        public final int diamond;
        public final int emerald;
        public final int blocks;
        public final int utilities;

        public AutoLootTransfer(int iron, int gold, int diamond, int emerald) {
            this(iron, gold, diamond, emerald, 0, 0);
        }

        public AutoLootTransfer(int iron, int gold, int diamond, int emerald, int blocks, int utilities) {
            this.iron = Math.max(0, iron);
            this.gold = Math.max(0, gold);
            this.diamond = Math.max(0, diamond);
            this.emerald = Math.max(0, emerald);
            this.blocks = Math.max(0, blocks);
            this.utilities = Math.max(0, utilities);
        }

        public boolean isEmpty() {
            return iron == 0 && gold == 0 && diamond == 0 && emerald == 0 && blocks == 0 && utilities == 0;
        }

        public static boolean isResource(String materialName) {
            return DeathDropGuard.isResourceMaterial(materialName);
        }

        public static boolean isBlock(String materialName) {
            if (materialName == null) return false;
            return materialName.equals("WOOL") || materialName.endsWith("_WOOL")
                    || materialName.equals("WOOD") || materialName.equals("PLANKS") || materialName.endsWith("_PLANKS")
                    || materialName.equals("SANDSTONE") || materialName.equals("END_STONE") || materialName.equals("ENDER_STONE")
                    || materialName.equals("TERRACOTTA") || materialName.endsWith("_TERRACOTTA")
                    || materialName.equals("HARD_CLAY") || materialName.equals("STAINED_CLAY")
                    || materialName.equals("GLASS") || materialName.endsWith("_STAINED_GLASS")
                    || materialName.equals("OBSIDIAN");
        }

        public static boolean isUtility(String materialName) {
            if (materialName == null) return false;
            return materialName.equals("FIREBALL") || materialName.equals("FIRE_CHARGE")
                    || materialName.equals("TNT")
                    || materialName.equals("SNOWBALL")
                    || materialName.equals("SLIME_BLOCK")
                    || materialName.equals("NETHER_STAR") || materialName.equals("PRISMARINE_SHARD")
                    || materialName.equals("MONSTER_EGG") || materialName.endsWith("_SPAWN_EGG")
                    || materialName.equals("EGG")
                    || materialName.equals("CHEST")
                    || materialName.equals("ENDER_PEARL")
                    || materialName.equals("GOLDEN_APPLE")
                    || materialName.equals("POTION") || materialName.equals("SPLASH_POTION")
                    || materialName.equals("ARROW");
        }

        public static boolean isLootMaterial(String materialName) {
            return isResource(materialName) || isBlock(materialName) || isUtility(materialName);
        }

        public String formatActionBar() {
            if (isEmpty()) return "";
            StringBuilder sb = new StringBuilder("\u00a7e\u2726 Bot\u00edn:");
            if (iron > 0) sb.append(" \u00a7f+").append(iron).append(" Hierro");
            if (gold > 0) sb.append(" \u00a76+").append(gold).append(" Oro");
            if (diamond > 0) sb.append(" \u00a7b+").append(diamond).append(" Diam.");
            if (emerald > 0) sb.append(" \u00a72+").append(emerald).append(" Esm.");
            if (blocks > 0) sb.append(" \u00a77+").append(blocks).append(" Bloq.");
            if (utilities > 0) sb.append(" \u00a7d+").append(utilities).append(" Util.");
            return sb.toString();
        }
    }

    /**
     * Rotating epic kill/bed/void messages without consecutive duplicates.
     */
    public static final class EpicMessages {
        private int lastBed = -1;
        private int lastVoidSolo = -1;
        private int lastVoidPush = -1;
        private int lastPvp = -1;

        private static final String[] BED_TEMPLATES = {
            "\u00a7c\u00a7l\u2716 CAMA DESTRUIDA \u00a78\u00bb \u00a7fLa cama de {TEAM} \u00a7ffue arrasada por {KILLER}\u00a77.",
            "\u00a7c\u00a7l\u2716 CAMA DESTRUIDA \u00a78\u00bb \u00a7f{KILLER} \u00a7fdestroz\u00f3 la cama de {TEAM}\u00a77!",
            "\u00a7c\u00a7l\u2716 CAMA DESTRUIDA \u00a78\u00bb \u00a7f{TEAM} \u00a7fperdi\u00f3 su cama ante {KILLER}\u00a77."
        };
        private static final String[] VOID_SOLO_TEMPLATES = {
            "{VICTIM} \u00a77cay\u00f3 al vac\u00edo sin mirar atr\u00e1s.",
            "{VICTIM} \u00a77prob\u00f3 la gravedad del vac\u00edo.",
            "{VICTIM} \u00a77dio un paso en falso hacia el abismo."
        };
        private static final String[] VOID_PUSH_TEMPLATES = {
            "{VICTIM} \u00a77fue enviado al vac\u00edo por {KILLER}\u00a77.",
            "{KILLER} \u00a77despach\u00f3 a {VICTIM} \u00a77directo al abismo.",
            "{VICTIM} \u00a77no sobrevivi\u00f3 al empuj\u00f3n de {KILLER}\u00a77."
        };
        private static final String[] PVP_TEMPLATES = {
            "{VICTIM} \u00a77cay\u00f3 en combate ante {KILLER}\u00a77.",
            "{KILLER} \u00a77elimin\u00f3 a {VICTIM}\u00a77.",
            "{VICTIM} \u00a77fue superado por {KILLER}\u00a77."
        };

        private int nextIdx(int last, int len) {
            int n = (last + 1) % len;
            return n;
        }

        public String bedDestroyed(String teamDisplay, String killerDisplay) {
            lastBed = nextIdx(lastBed, BED_TEMPLATES.length);
            return BED_TEMPLATES[lastBed].replace("{TEAM}", teamDisplay).replace("{KILLER}", killerDisplay);
        }

        public String voidSolo(String victimDisplay, boolean finalKill) {
            lastVoidSolo = nextIdx(lastVoidSolo, VOID_SOLO_TEMPLATES.length);
            String base = VOID_SOLO_TEMPLATES[lastVoidSolo].replace("{VICTIM}", victimDisplay);
            return finalKill ? base + " \u00a7b\u00a7lBAJA FINAL!" : base;
        }

        public String voidPush(String victimDisplay, String killerDisplay, boolean finalKill) {
            lastVoidPush = nextIdx(lastVoidPush, VOID_PUSH_TEMPLATES.length);
            String base = VOID_PUSH_TEMPLATES[lastVoidPush].replace("{VICTIM}", victimDisplay).replace("{KILLER}", killerDisplay);
            return finalKill ? base + " \u00a7b\u00a7lBAJA FINAL!" : base;
        }

        public String pvpKill(String victimDisplay, String killerDisplay, boolean finalKill) {
            lastPvp = nextIdx(lastPvp, PVP_TEMPLATES.length);
            String base = PVP_TEMPLATES[lastPvp].replace("{VICTIM}", victimDisplay).replace("{KILLER}", killerDisplay);
            return finalKill ? base + " \u00a7b\u00a7lBAJA FINAL!" : base;
        }
    }

    private ClassicMechanics() {}
}
