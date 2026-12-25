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

        public String formatChat() {
            if (isEmpty()) return "";
            StringBuilder sb = new StringBuilder("\u00a78\u25b8 \u00a7eBot\u00edn:");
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
     * Global NPC access policy in CLASSIC: any living player in PLAYING can open
     * any island's TIENDA or MEJORAS (own or rival, with rival bed alive or destroyed),
     * and upgrades always apply to the clicking player's own team.
     */
    public static final class NpcAccessPolicy {
        public static boolean canInteract(boolean isPlaying, boolean isLivePlayer) {
            return isPlaying && isLivePlayer;
        }

        public static int resolveTargetTeam(int clickerTeam, int npcTeam) {
            return clickerTeam;
        }
    }

    /**
     * Rotating epic kill/bed/void messages without consecutive duplicates.
     */
    public static final class EpicMessages {
        public static final String PREFIX_COMBAT = "";
        public static final String PREFIX_EVENT = "\u00a7b\u2726 ";
        public static final String PREFIX_SYSTEM = "\u00a7b\u00a7lEMY \u00a78\u25b8 ";

        private int lastBed = -1;
        private int lastBedOwn = -1;
        private int lastVoidSolo = -1;
        private int lastVoidPush = -1;
        private int lastPvp = -1;
        private int lastFinalPvp = -1;
        private int lastFinalVoid = -1;

        private static final String[] BED_TEMPLATES = {
            "\u00a7c\u00a7l\u2716 \u00a7f\u00a1La cama de <team> \u00a7fcay\u00f3 en manos de <breaker>\u00a7f!",
            "\u00a7c\u00a7l\u2716 \u00a7f<breaker> \u00a7farras\u00f3 la cama de <team>\u00a7f!",
            "\u00a7c\u00a7l\u2716 \u00a7fSe acab\u00f3 el descanso para <team>\u00a7f: obra de <breaker>\u00a7f.",
            "\u00a7c\u00a7l\u2716 \u00a7f<breaker> \u00a7fdej\u00f3 a <team> \u00a7fsin cama ni reaparici\u00f3n.",
            "\u00a7c\u00a7l\u2716 \u00a7fLa defensa de <team> \u00a7fcay\u00f3 ante <breaker>\u00a7f!"
        };
        private static final String[] BED_OWN_TEMPLATES = {
            "\u00a7c\u00a7l\u2716 \u00a7c\u00a1Tu cama ha sido destruida! \u00a77Ya no reaparecer\u00e1s.",
            "\u00a7c\u00a7l\u2716 \u00a7c\u00a1Te quedaste sin cama! \u00a77Cada vida cuenta ahora."
        };
        private static final String[] VOID_SOLO_TEMPLATES = {
            "<victim> \u00a77calcul\u00f3 mal el salto al vac\u00edo.",
            "<victim> \u00a77se despidi\u00f3 del puente.",
            "<victim> \u00a77confi\u00f3 demasiado en el borde.",
            "<victim> \u00a77descubri\u00f3 que ah\u00ed no hab\u00eda bloque.",
            "<victim> \u00a77le dej\u00f3 el trabajo f\u00e1cil a la gravedad.",
            "<victim> \u00a77fue a buscar oro al abismo.",
            "<victim> \u00a77olvid\u00f3 poner el \u00faltimo bloque.",
            "<victim> \u00a77se fue de viaje sin billete de vuelta."
        };
        private static final String[] VOID_PUSH_TEMPLATES = {
            "<victim> \u00a77cay\u00f3 al vac\u00edo gracias a <killer>\u00a77.",
            "<killer> \u00a77envi\u00f3 a <victim> \u00a77al abismo.",
            "<victim> \u00a77no pudo agarrarse tras el golpe de <killer>\u00a77.",
            "<killer> \u00a77le recort\u00f3 el puente a <victim>\u00a77.",
            "<victim> \u00a77sali\u00f3 volando del mapa cortes\u00eda de <killer>\u00a77.",
            "<killer> \u00a77invit\u00f3 a <victim> \u00a77a conocer el vac\u00edo.",
            "<victim> \u00a77qued\u00f3 sin piso por culpa de <killer>\u00a77."
        };
        private static final String[] PVP_TEMPLATES = {
            "<victim> \u00a77fue eliminado por <killer>\u00a77.",
            "<victim> \u00a77no aguant\u00f3 el duelo contra <killer>\u00a77.",
            "<killer> \u00a77mand\u00f3 a dormir a <victim>\u00a77.",
            "<victim> \u00a77se qued\u00f3 sin respuesta ante <killer>\u00a77.",
            "<killer> \u00a77le dio clases de PvP a <victim>\u00a77.",
            "<victim> \u00a77prob\u00f3 el filo de <killer>\u00a77.",
            "<killer> \u00a77despach\u00f3 a <victim> \u00a77en un segundo.",
            "<victim> \u00a77no vio venir el combo de <killer>\u00a77.",
            "<killer> \u00a77se qued\u00f3 con la base y con <victim>\u00a77."
        };
        private static final String[] FINAL_PVP_TEMPLATES = {
            "<victim> \u00a77fue borrado del mapa por <killer>\u00a77. \u00a7b\u00a7l\u00a1FINAL!",
            "<killer> \u00a77cerr\u00f3 el tel\u00f3n para <victim>\u00a77. \u00a7b\u00a7l\u00a1FINAL!",
            "<victim> \u00a77qued\u00f3 fuera de combate ante <killer>\u00a77. \u00a7b\u00a7l\u00a1FINAL!"
        };
        private static final String[] FINAL_VOID_TEMPLATES = {
            "<killer> \u00a77mand\u00f3 a <victim> \u00a77al vac\u00edo definitivo. \u00a7b\u00a7l\u00a1FINAL!",
            "<victim> \u00a77se despidi\u00f3 de la partida por <killer>\u00a77. \u00a7b\u00a7l\u00a1FINAL!"
        };

        private int nextIdx(int last, int len) {
            return (last + 1) % len;
        }

        public String bedDestroyed(String teamDisplay, String killerDisplay) {
            lastBed = nextIdx(lastBed, BED_TEMPLATES.length);
            return BED_TEMPLATES[lastBed].replace("<team>", teamDisplay).replace("<breaker>", killerDisplay);
        }

        public String bedDestroyedOwn() {
            lastBedOwn = nextIdx(lastBedOwn, BED_OWN_TEMPLATES.length);
            return BED_OWN_TEMPLATES[lastBedOwn];
        }

        public String voidSolo(String victimDisplay, boolean finalKill) {
            lastVoidSolo = nextIdx(lastVoidSolo, VOID_SOLO_TEMPLATES.length);
            String base = VOID_SOLO_TEMPLATES[lastVoidSolo].replace("<victim>", victimDisplay);
            return finalKill ? base + " \u00a7b\u00a7l\u00a1FINAL!" : base;
        }

        public String voidPush(String victimDisplay, String killerDisplay, boolean finalKill) {
            if (finalKill) {
                lastFinalVoid = nextIdx(lastFinalVoid, FINAL_VOID_TEMPLATES.length);
                return FINAL_VOID_TEMPLATES[lastFinalVoid].replace("<victim>", victimDisplay).replace("<killer>", killerDisplay);
            }
            lastVoidPush = nextIdx(lastVoidPush, VOID_PUSH_TEMPLATES.length);
            return VOID_PUSH_TEMPLATES[lastVoidPush].replace("<victim>", victimDisplay).replace("<killer>", killerDisplay);
        }

        public String pvpKill(String victimDisplay, String killerDisplay, boolean finalKill) {
            if (finalKill) {
                lastFinalPvp = nextIdx(lastFinalPvp, FINAL_PVP_TEMPLATES.length);
                return FINAL_PVP_TEMPLATES[lastFinalPvp].replace("<victim>", victimDisplay).replace("<killer>", killerDisplay);
            }
            lastPvp = nextIdx(lastPvp, PVP_TEMPLATES.length);
            return PVP_TEMPLATES[lastPvp].replace("<victim>", victimDisplay).replace("<killer>", killerDisplay);
        }
        public String generatorUpgrade(String tierKey) {
            if ("diamond_2".equals(tierKey)) return "\u00a7b\u2726 \u00a7f\u00a1Los generadores de \u00a7bDiamante \u00a7fsuben a \u00a7bNivel II\u00a7f! \u00a77Sal a pelear por las mejoras.";
            if ("emerald_2".equals(tierKey)) return "\u00a7a\u2726 \u00a7f\u00a1Los generadores de \u00a7aEsmeralda \u00a7fsuben a \u00a7aNivel II\u00a7f! \u00a77El centro est\u00e1 pagando m\u00e1s.";
            if ("diamond_3".equals(tierKey)) return "\u00a7b\u2726 \u00a7f\u00a1\u00a7bDiamante Nivel III \u00a7factivo! \u00a77Es hora de equipar al equipo.";
            if ("emerald_3".equals(tierKey)) return "\u00a7a\u2726 \u00a7f\u00a1\u00a7aEsmeralda Nivel III \u00a7factivo! \u00a77El control de Mid decide la partida.";
            return "";
        }
    }

    /**
     * Multi-arena visibility and chat isolation policy (Lobby <-> Arena A <-> Arena B).
     * Respects 4/4 invisibility and spectator state inside the same arena.
     */
    public static final class ArenaVisibilityService {
        public static boolean canSee(String viewerScope, String targetScope,
                                     boolean targetInvisible, boolean targetSpectator, boolean viewerSpectator) {
            if (viewerScope == null || targetScope == null || !viewerScope.equals(targetScope)) return false;
            if (targetInvisible && !viewerSpectator) return false;
            if (targetSpectator && !viewerSpectator) return false;
            return true;
        }

        public static boolean canReceiveChat(String senderScope, String recipientScope) {
            return senderScope != null && senderScope.equals(recipientScope);
        }
    }

    /**
     * Team quick-ping + intelligent auto-ping service (strict team privacy, 4s marker, max 2/team).
     */
    public static final class TeamPingService {
        public static final long MANUAL_COOLDOWN_MS = 4000L;
        public static final long AUTO_COOLDOWN_MS = 7000L;
        public static final long RESOURCE_AUTO_COOLDOWN_MS = 25000L;
        public static final long DURATION_MS = 4000L;
        public static final int MAX_ACTIVE_PER_TEAM = 2;

        public enum PingType {
            INCOMING("\u00a7c\u26a0", "\u00a1Vienen!"),
            DEFEND("\u00a7e\u2691", "Defiendan"),
            ATTACK("\u00a7a\u25b8", "\u00a1Ataquen aqu\u00ed!"),
            HELP("\u00a7b\u2726", "\u00a1Necesito ayuda!");
            public final String icon;
            public final String label;
            PingType(String icon, String label) { this.icon = icon; this.label = label; }
        }

        public enum AutoPingType {
            INTRUDER("\u00a7c\u26a0", "\u00a1Enemigo cerca de la base!"),
            SOS("\u00a7b\u2726", "\u00a1Aliado bajo 40% HP en combate!"),
            BED_EXPOSED("\u00a7a\u25b8", "\u00a1Cama rival expuesta!"),
            RESOURCE_READY("\u00a7e\u2726", "Recursos listos en generador");
            public final String icon;
            public final String label;
            AutoPingType(String icon, String label) { this.icon = icon; this.label = label; }
        }

        public static final class ActivePing {
            public final UUID ownerId;
            public final int team;
            public final String label;
            public final String icon;
            public final double x, y, z;
            public final long expiresAtMs;
            public ActivePing(UUID ownerId, int team, String icon, String label, double x, double y, double z, long expiresAtMs) {
                this.ownerId = ownerId; this.team = team; this.icon = icon; this.label = label;
                this.x = x; this.y = y; this.z = z; this.expiresAtMs = expiresAtMs;
            }
        }

        private final Map<UUID, Long> manualCooldowns = new HashMap<>();
        private final Map<String, Long> autoCooldowns = new HashMap<>();
        private final Map<Integer, List<ActivePing>> activeByTeam = new HashMap<>();
        private final Set<UUID> mutedPlayers = new HashSet<>();

        public boolean toggleMute(UUID playerId) {
            if (mutedPlayers.remove(playerId)) return false;
            mutedPlayers.add(playerId);
            return true;
        }

        public boolean isMuted(UUID playerId) {
            return mutedPlayers.contains(playerId);
        }

        public ActivePing triggerManual(UUID playerId, int team, PingType type, double x, double y, double z, long nowMs) {
            Long last = manualCooldowns.get(playerId);
            if (last != null && nowMs - last < MANUAL_COOLDOWN_MS) return null;
            manualCooldowns.put(playerId, nowMs);
            List<ActivePing> list = activeByTeam.computeIfAbsent(team, k -> new ArrayList<>());
            list.removeIf(p -> p.expiresAtMs <= nowMs || p.ownerId.equals(playerId));
            while (list.size() >= MAX_ACTIVE_PER_TEAM) list.remove(0);
            ActivePing ping = new ActivePing(playerId, team, type.icon, type.label, x, y, z, nowMs + DURATION_MS);
            list.add(ping);
            return ping;
        }

        public ActivePing triggerAuto(String arenaId, int team, AutoPingType type, boolean targetInvisible, double x, double y, double z, long nowMs) {
            if (type == AutoPingType.INTRUDER && targetInvisible) return null;
            String key = arenaId + ":" + team + ":" + type.name();
            long cd = (type == AutoPingType.RESOURCE_READY) ? RESOURCE_AUTO_COOLDOWN_MS : AUTO_COOLDOWN_MS;
            Long last = autoCooldowns.get(key);
            if (last != null && nowMs - last < cd) return null;
            autoCooldowns.put(key, nowMs);
            List<ActivePing> list = activeByTeam.computeIfAbsent(team, k -> new ArrayList<>());
            list.removeIf(p -> p.expiresAtMs <= nowMs);
            while (list.size() >= MAX_ACTIVE_PER_TEAM) list.remove(0);
            ActivePing ping = new ActivePing(new UUID(0L, team), team, type.icon, type.label, x, y, z, nowMs + DURATION_MS);
            list.add(ping);
            return ping;
        }

        public List<ActivePing> activeForTeam(int team, long nowMs) {
            List<ActivePing> list = activeByTeam.get(team);
            if (list == null) return Collections.emptyList();
            list.removeIf(p -> p.expiresAtMs <= nowMs);
            return new ArrayList<>(list);
        }

        public void removePlayer(UUID playerId) {
            manualCooldowns.remove(playerId);
        }

        public void clearAll() {
            manualCooldowns.clear();
            autoCooldowns.clear();
            activeByTeam.clear();
        }
    }

    /**
     * Atomic fair-split helper for island generators when >= 2 living teammates stand together.
     */
    public static final class FairSplitPolicy {
        public static boolean shouldSplit(boolean enabled, int livingTeammatesInRadius) {
            return enabled && livingTeammatesInRadius >= 2;
        }

        public static int nextRecipientIndex(int currentCursor, int count) {
            if (count <= 0) return 0;
            return Math.floorMod(currentCursor + 1, count);
        }
    }

    /**
     * Clutch / low-HP pulse tracker near own or rival bed.
     */
    public static final class ClutchPulseTracker {
        public static final double HP_THRESHOLD = 4.0;
        public static final double BED_RADIUS_SQ = 64.0;
        public static final long COOLDOWN_MS = 8000L;
        public static final long SURVIVE_WINDOW_MS = 5000L;

        private final Map<UUID, Long> lastPulseMs = new HashMap<>();
        private final Map<UUID, Long> clutchStartMs = new HashMap<>();

        public boolean checkTrigger(UUID playerId, double hp, double distSqToBed, long nowMs) {
            if (hp <= 0.0 || hp > HP_THRESHOLD || distSqToBed > BED_RADIUS_SQ) return false;
            Long last = lastPulseMs.get(playerId);
            if (last != null && nowMs - last < COOLDOWN_MS) return false;
            lastPulseMs.put(playerId, nowMs);
            clutchStartMs.put(playerId, nowMs);
            return true;
        }

        public boolean consumeSuccessfulClutch(UUID playerId, long nowMs) {
            Long start = clutchStartMs.remove(playerId);
            return start != null && (nowMs - start) <= SURVIVE_WINDOW_MS;
        }

        public void clearPlayer(UUID playerId) {
            lastPulseMs.remove(playerId);
            clutchStartMs.remove(playerId);
        }

        public void clearAll() {
            lastPulseMs.clear();
            clutchStartMs.clear();
        }
    }

    /**
     * Atomic 1-click basic restock policy (no partial deductions or deliveries).
     */
    public static final class RestockKitPolicy {
        public static boolean canRestock(int availableCurrency, int cost, boolean hasInventorySpace) {
            return cost >= 0 && availableCurrency >= cost && hasInventorySpace;
        }
    }

    /**
     * Anti-abuse underdog forge boost policy:
     * - Never triggers before Rejoin 60s expires
     * - Never triggers on normal deaths/RESPAWNING or in Solo/1v1 or Endgame
     * - Blocks leave/rejoin abuse loops (>= 2 cycles)
     * - Revokes immediately on reconnect; non-stackable (<= 25%)
     */
    public static final class UnderdogBalancePolicy {
        public static final int DEFAULT_BOOST_PERCENT = 20;
        public static final int MAX_BOOST_PERCENT = 25;
        public static final int MAX_ABUSE_CYCLES = 2;

        private final Map<UUID, Integer> leaveRejoinCycles = new HashMap<>();
        private final Map<String, Set<Integer>> activeBoostTeams = new HashMap<>();

        public int recordLeaveRejoinCycle(UUID playerId) {
            int next = leaveRejoinCycles.getOrDefault(playerId, 0) + 1;
            leaveRejoinCycles.put(playerId, next);
            return next;
        }

        public boolean isAbuseBlocked(UUID playerId) {
            return leaveRejoinCycles.getOrDefault(playerId, 0) >= MAX_ABUSE_CYCLES;
        }

        public int evaluateTeamBoost(String arenaId, int teamId, int activeTeamPlayers, int maxRivalActivePlayers,
                                     boolean isSoloMode, boolean isEndgame, boolean rejoinPending, int configuredPercent) {
            if (isSoloMode || isEndgame || rejoinPending || activeTeamPlayers <= 0 || activeTeamPlayers >= maxRivalActivePlayers) {
                Set<Integer> set = activeBoostTeams.get(arenaId);
                if (set != null) set.remove(teamId);
                return 0;
            }
            int capped = Math.min(MAX_BOOST_PERCENT, Math.max(0, configuredPercent));
            if (capped > 0) activeBoostTeams.computeIfAbsent(arenaId, k -> new HashSet<>()).add(teamId);
            return capped;
        }

        public boolean isTeamBoosted(String arenaId, int teamId) {
            Set<Integer> set = activeBoostTeams.get(arenaId);
            return set != null && set.contains(teamId);
        }

        public void clearArena(String arenaId) {
            activeBoostTeams.remove(arenaId);
        }

        public void clearAll() {
            leaveRejoinCycles.clear();
            activeBoostTeams.clear();
        }
    }

    /**
     * ArenaCameraService MVP: auto-configured WAYSTONE viewpoints + TEAM_CAM cycling.
     * Enforces anti-ghosting (blocks rivals, respects 4/4 invisibility) and clean teardown.
     */
    public static final class ArenaCameraService {
        public static final class CameraPoint {
            public final String id;
            public final String label;
            public final double x, y, z;
            public final float yaw, pitch;
            public final boolean autoGenerated;

            public CameraPoint(String id, String label, double x, double y, double z, float yaw, float pitch, boolean autoGenerated) {
                this.id = id; this.label = label; this.x = x; this.y = y; this.z = z;
                this.yaw = yaw; this.pitch = pitch; this.autoGenerated = autoGenerated;
            }
        }

        private final Map<String, List<CameraPoint>> waystonesByArena = new HashMap<>();
        private final Map<UUID, Integer> waystoneCursor = new HashMap<>();
        private final Map<UUID, UUID> teamCamTarget = new HashMap<>();

        public static float[] lookAt(double fx, double fy, double fz, double tx, double ty, double tz) {
            double dx = tx - fx, dy = ty - fy, dz = tz - fz;
            double horiz = Math.sqrt(dx * dx + dz * dz);
            float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
            float pitch = (float) Math.toDegrees(-Math.atan2(dy, Math.max(0.001, horiz)));
            return new float[]{yaw, Math.max(-90f, Math.min(90f, pitch))};
        }

        public static double[] adjustForObstruction(double x, double y, double z, double midX, double midZ,
                                                    java.util.function.Predicate<double[]> isSolid) {
            double cx = x, cy = y, cz = z;
            for (int step = 0; step < 6; step++) {
                if (!isSolid.test(new double[]{cx, cy, cz})) return new double[]{cx, cy, cz};
                if (step < 4) cy += 2.0;
                else {
                    cx += (midX - cx) * 0.25;
                    cz += (midZ - cz) * 0.25;
                }
            }
            return new double[]{cx, cy, cz};
        }

        public static String formatDisplayName(String arenaId, String explicitDisplayName) {
            if (explicitDisplayName != null && !explicitDisplayName.trim().isEmpty()) {
                return explicitDisplayName.trim();
            }
            if (arenaId == null || arenaId.trim().isEmpty()) return "Arena";
            String[] parts = arenaId.trim().replace('-', ' ').replace('_', ' ').split("\\s+");
            StringBuilder sb = new StringBuilder();
            for (String w : parts) {
                if (w.isEmpty()) continue;
                if (sb.length() > 0) sb.append(' ');
                sb.append(Character.toUpperCase(w.charAt(0)));
                if (w.length() > 1) sb.append(w.substring(1).toLowerCase());
            }
            return sb.length() == 0 ? "Arena" : sb.toString();
        }

        public List<CameraPoint> registerAutoWaystones(String arenaId, double midX, double midY, double midZ,
                                                       double[][] teamSpawns, String[] teamLabels) {
            List<CameraPoint> list = new ArrayList<>();
            // Diagonal cinematic angle outside Mid (radius=20, height=+11.5 -> pitch ~29.9 deg, inside 28-40 deg)
            double midCamX = midX + 20.0;
            double midCamY = midY + 11.5;
            double midCamZ = midZ;
            float[] midLook = lookAt(midCamX, midCamY, midCamZ, midX, midY, midZ);
            list.add(new CameraPoint("mid_overview", "Mid", midCamX, midCamY, midCamZ, midLook[0], midLook[1], true));
            if (teamSpawns != null) {
                for (int i = 0; i < teamSpawns.length; i++) {
                    double[] sp = teamSpawns[i];
                    if (sp == null || sp.length < 3) continue;
                    double dx = sp[0] - midX, dz = sp[2] - midZ;
                    double len = Math.max(1.0, Math.sqrt(dx * dx + dz * dz));
                    double cx = sp[0] + (dx / len) * 8.5;
                    double cz = sp[2] + (dz / len) * 8.5;
                    double cy = sp[1] + 9.0;
                    float[] ang = lookAt(cx, cy, cz, sp[0], sp[1], sp[2]);
                    String lbl = (teamLabels != null && i < teamLabels.length) ? teamLabels[i] : ("Equipo " + (i + 1));
                    list.add(new CameraPoint("team_island_" + i, "Isla " + lbl, cx, cy, cz, ang[0], ang[1], true));
                }
            }
            waystonesByArena.put(arenaId, list);
            return list;
        }

        public void setCustomPoint(String arenaId, CameraPoint pt) {
            List<CameraPoint> list = waystonesByArena.computeIfAbsent(arenaId, k -> new ArrayList<>());
            list.removeIf(p -> p.id.equalsIgnoreCase(pt.id));
            list.add(pt);
        }

        public List<CameraPoint> waystones(String arenaId) {
            List<CameraPoint> list = waystonesByArena.get(arenaId);
            return list == null ? Collections.emptyList() : list;
        }

        public CameraPoint getMid(String arenaId) {
            for (CameraPoint pt : waystones(arenaId)) if ("mid_overview".equals(pt.id)) return pt;
            List<CameraPoint> all = waystones(arenaId);
            return all.isEmpty() ? null : all.get(0);
        }

        public CameraPoint cycleWaystone(UUID viewerId, String arenaId) {
            List<CameraPoint> list = waystones(arenaId);
            if (list.isEmpty()) return null;
            int idx = (waystoneCursor.getOrDefault(viewerId, -1) + 1) % list.size();
            waystoneCursor.put(viewerId, idx);
            teamCamTarget.remove(viewerId);
            return list.get(idx);
        }

        public UUID cycleTeamCam(UUID viewerId, List<UUID> aliveTeammates) {
            if (aliveTeammates == null || aliveTeammates.isEmpty()) {
                teamCamTarget.remove(viewerId);
                return null;
            }
            UUID cur = teamCamTarget.get(viewerId);
            int idx = cur == null ? 0 : (aliveTeammates.indexOf(cur) + 1) % aliveTeammates.size();
            UUID next = aliveTeammates.get(idx);
            teamCamTarget.put(viewerId, next);
            return next;
        }

        public static boolean canSpectateTarget(int viewerTeam, int targetTeam, boolean targetInvisible, boolean viewerIsAdmin) {
            if (viewerIsAdmin) return true;
            if (viewerTeam != targetTeam) return false;
            return !targetInvisible;
        }

        public enum IntroPhase { MID_PAN, ISLAND_DESCENT, COMPLETE }

        public static IntroPhase introPhaseAt(double elapsedSec, double durationSec) {
            if (durationSec <= 0.0 || elapsedSec >= durationSec) return IntroPhase.COMPLETE;
            double midEnd = durationSec * 0.4; // T-10 -> T-6
            return elapsedSec < midEnd ? IntroPhase.MID_PAN : IntroPhase.ISLAND_DESCENT;
        }

        public static double easeOutQuad(double t) {
            double c = Math.max(0.0, Math.min(1.0, t));
            return 1.0 - (1.0 - c) * (1.0 - c);
        }

        public static double easeInOutQuad(double t) {
            double c = Math.max(0.0, Math.min(1.0, t));
            return c < 0.5 ? 2.0 * c * c : 1.0 - Math.pow(-2.0 * c + 2.0, 2.0) / 2.0;
        }

        public static float shortestAngleDelta(float from, float to) {
            float diff = ((to - from + 540f) % 360f) - 180f;
            return diff < -180f ? diff + 360f : diff;
        }

        public static String introActionBar(IntroPhase phase) {
            return introActionBar(phase, false);
        }

        public static String introActionBar(IntroPhase phase, boolean usesNexus) {
            if (phase == IntroPhase.MID_PAN) return "\u00a7e\u25b8 \u00a7fControla \u00a7bMid \u00a7fy \u00a7aEsmeraldas \u00a7fpara dominar la partida";
            if (phase == IntroPhase.ISLAND_DESCENT) return usesNexus
                    ? "\u00a7e\u25b8 \u00a7fProtege tu nexo \u00a78\u2022 \u00a7fPrepara tu primer puente"
                    : "\u00a7e\u25b8 \u00a7fProtege tu cama \u00a78\u2022 \u00a7fPrepara tu primer puente";
            return "";
        }

        public enum IntroCue { START, DESCENT, T3, T2, T1, SPAWN }

        public static final class IntroCueTracker {
            private final Set<IntroCue> fired = new HashSet<>();

            public List<IntroCue> pollDue(double elapsedSec, double durationSec, boolean soundsEnabled) {
                if (!soundsEnabled) return Collections.emptyList();
                List<IntroCue> due = new ArrayList<>();
                double rem = durationSec - elapsedSec;
                if (elapsedSec >= 0.0 && fired.add(IntroCue.START)) due.add(IntroCue.START);
                if (elapsedSec >= durationSec * 0.4 && fired.add(IntroCue.DESCENT)) due.add(IntroCue.DESCENT);
                if (rem <= 3.0 && rem > 2.0 && fired.add(IntroCue.T3)) due.add(IntroCue.T3);
                if (rem <= 2.0 && rem > 1.0 && fired.add(IntroCue.T2)) due.add(IntroCue.T2);
                if (rem <= 1.0 && rem > 0.0 && fired.add(IntroCue.T1)) due.add(IntroCue.T1);
                if (elapsedSec >= durationSec && fired.add(IntroCue.SPAWN)) due.add(IntroCue.SPAWN);
                return due;
            }

            public boolean hasFired(IntroCue cue) { return fired.contains(cue); }
            public void reset() { fired.clear(); }
        }

        public static double smoothstep(double t) {
            if (!Double.isFinite(t)) return 0.0;
            double c = Math.max(0.0, Math.min(1.0, t));
            return c * c * (3.0 - 2.0 * c);
        }

        public static float lerpYaw(float fromYaw, float toYaw, double t) {
            if (!Float.isFinite(fromYaw) || !Float.isFinite(toYaw)) return 0.0f;
            double c = Math.max(0.0, Math.min(1.0, Double.isFinite(t) ? t : 0.0));
            double delta = ((toYaw - fromYaw + 540.0) % 360.0) - 180.0;
            double res = (fromYaw + delta * c) % 360.0;
            if (res < 0.0) res += 360.0;
            return (float) res;
        }

        public static float clampPitch(float pitch) {
            if (!Float.isFinite(pitch)) return 0.0f;
            return Math.max(-90.0f, Math.min(90.0f, pitch));
        }

        public static double[] sampleIntroPose(double elapsedSec, double durationSec,
                                               CameraPoint mid, CameraPoint island,
                                               double spawnX, double spawnY, double spawnZ) {
            IntroPhase phase = introPhaseAt(elapsedSec, durationSec);
            if (phase == IntroPhase.COMPLETE) {
                return new double[]{spawnX, spawnY, spawnZ, island != null ? island.yaw : 0.0, 0.0};
            }
            if (phase == IntroPhase.MID_PAN && mid != null) {
                double midEnd = Math.max(0.1, durationSec * 0.4);
                double t = smoothstep(elapsedSec / midEnd);
                // Diagonal orbital arc around Mid at radius=20, pitch ~28-40 deg (never 90 deg top-down)
                double cx = mid.x - 20.0;
                double cz = mid.z;
                double targetY = mid.y - 11.5;
                double angle = t * Math.PI * 0.85;
                double radius = 20.0;
                double x = cx + Math.cos(angle) * radius;
                double z = cz + Math.sin(angle) * radius;
                double y = mid.y;
                float[] ang = lookAt(x, y, z, cx, targetY, cz);
                return new double[]{x, y, z, ang[0], clampPitch(ang[1])};
            }
            double startSec = durationSec * 0.4;
            double span = Math.max(0.1, durationSec - startSec);
            double t = smoothstep((elapsedSec - startSec) / span);
            double sx = island != null ? island.x : spawnX;
            double sy = island != null ? island.y : spawnY + 8.0;
            double sz = island != null ? island.z : spawnZ;
            double x = sx + (spawnX - sx) * t;
            double y = sy + ((spawnY + 1.5) - sy) * t;
            double z = sz + (spawnZ - sz) * t;
            float[] ang = lookAt(x, y, z, spawnX, spawnY, spawnZ);
            return new double[]{x, y, z, ang[0], clampPitch(ang[1])};
        }

        public void exitCamera(UUID viewerId) {
            waystoneCursor.remove(viewerId);
            teamCamTarget.remove(viewerId);
        }

        public void clearArena(String arenaId) {
            waystonesByArena.remove(arenaId);
        }

        public void clearAll() {
            waystonesByArena.clear();
            waystoneCursor.clear();
            teamCamTarget.clear();
        }
    }

    /**
     * Policy for clean deterministic arena resets between consecutive matches.
     */
    public static final class ArenaResetPolicy {
        private static final Set<String> TEMP_ENTITIES = new HashSet<>(Arrays.asList(
            "ITEM", "DROPPED_ITEM",
            "ARROW", "SPECTRAL_ARROW", "FIREBALL", "SMALL_FIREBALL",
            "SNOWBALL", "EGG", "ENDER_PEARL",
            "TNT", "PRIMED_TNT",
            "IRON_GOLEM", "SILVERFISH"
        ));

        public static boolean shouldSweepEntity(String entityTypeName, boolean isProtectedNpcOrHolo) {
            if (isProtectedNpcOrHolo || entityTypeName == null) return false;
            return TEMP_ENTITIES.contains(entityTypeName.toUpperCase());
        }

        public static String formatResetLog(String arenaId, long elapsedMs, int blocksRestored, int entitiesRemoved) {
            return "[EMY-BED] Arena " + arenaId + " reseteada en " + Math.max(0L, elapsedMs)
                    + " ms (bloques=" + Math.max(0, blocksRestored) + ", entidades=" + Math.max(0, entitiesRemoved) + ")";
        }
    }

    /**
     * Mandatory checklist validator for BedWars arenas (CLASSIC and BLITZ).
     */
    public static final class ArenaChecklistPolicy {
        public static List<String> validate(boolean hasBed, boolean hasShopNpc, boolean hasUpgradesNpc,
                                            boolean hasEnderChest, boolean hasTeamChest,
                                            boolean hasIslandGen, boolean hasDiamondGen, boolean hasEmeraldGen) {
            List<String> missing = new ArrayList<>();
            if (!hasBed) missing.add("bed");
            if (!hasShopNpc) missing.add("npc_tienda");
            if (!hasUpgradesNpc) missing.add("npc_mejoras");
            if (!hasEnderChest) missing.add("ender_chest");
            if (!hasTeamChest) missing.add("team_chest");
            if (!hasIslandGen) missing.add("gen_isla");
            if (!hasDiamondGen) missing.add("gen_diamante");
            if (!hasEmeraldGen) missing.add("gen_esmeralda");
            return missing;
        }
    }

    /**
     * Dynamic team activation policy: only teams with >= 1 assigned player keep their physical bed.
     * Empty teams have beds removed to AIR, show muted X on scoreboard, and keep NPCs intact.
     */
    public static final class DynamicTeamActivationPolicy {
        public static Set<Integer> computeActiveTeams(Collection<Integer> memberTeams) {
            Set<Integer> active = new HashSet<>();
            if (memberTeams != null) {
                for (Integer t : memberTeams) {
                    if (t != null && t >= 0) active.add(t);
                }
            }
            return active;
        }

        public static boolean shouldKeepBed(int teamId, Set<Integer> activeTeams) {
            return activeTeams != null && activeTeams.contains(teamId);
        }

        public static String bedStatusGlyph(int teamId, Set<Integer> activeTeams, boolean bedAlive) {
            if (!shouldKeepBed(teamId, activeTeams) || !bedAlive) return "\u00a78\u2717";
            return "\u00a7a\u2713";
        }
    }

    /**
     * Logical containment boundary for WAITING / PRELOBBY platforms (1.8.8 and 1.21.4+).
     */
    public static final class PrelobbyBounds {
        public static final double DEFAULT_MAX_RADIUS = 18.0;
        public static final double DEFAULT_MAX_DROP = 3.0;
        public static final double DEFAULT_MAX_RISE = 10.0;

        public static boolean isOutOfBounds(double px, double py, double pz,
                                            double cx, double cy, double cz,
                                            double maxRadius, double maxDrop, double maxRise) {
            if (py < cy - maxDrop || py > cy + maxRise) return true;
            double dx = px - cx, dz = pz - cz;
            return (dx * dx + dz * dz) > (maxRadius * maxRadius);
        }
    }

    /**
     * Pure-Java anti-block / no-build zone around generators (island, diamond, emerald).
     * Blocks placing blocks/liquids within horizontal Chebyshev radius (default 1 => 3x3)
     * and vertical range [gy, gy + height] (default height 3).
     */
    public static final class GeneratorNoBuild {
        public static final int DEFAULT_RADIUS = 1;
        public static final int DEFAULT_HEIGHT = 3;
        public static final String WARNING_TEXT = "\u00a7e\u26a0 \u00a7fNo puedes colocar bloques sobre ni junto a un generador.";
        public static final long WARNING_COOLDOWN_MS = 1500L;

        private GeneratorNoBuild() {}

        public static boolean isInside(int bx, int by, int bz, int gx, int gy, int gz, int radius, int height) {
            int r = Math.max(0, radius);
            int h = Math.max(0, height);
            return Math.abs(bx - gx) <= r && Math.abs(bz - gz) <= r && by >= gy && by <= gy + h;
        }

        public static boolean isInsideAny(int bx, int by, int bz, int[][] generators, int radius, int height) {
            if (generators == null) return false;
            for (int[] g : generators) {
                if (g != null && g.length >= 3 && isInside(bx, by, bz, g[0], g[1], g[2], radius, height)) return true;
            }
            return false;
        }
    }

    /**
     * Pure-Java container interaction check (CHEST / TRAPPED_CHEST / ENDER_CHEST allowed in LIVE).
     */
    public static boolean isContainerMaterial(String matName) {
        return "CHEST".equals(matName) || "TRAPPED_CHEST".equals(matName) || "ENDER_CHEST".equals(matName);
    }

    /**
     * Only pause island generators (IRON_INGOT / GOLD_INGOT) for empty teams.
     * DIAMOND and EMERALD generators are neutral and must NEVER be paused.
     */
    public static boolean shouldPauseGenerator(String matName, int team, Set<Integer> activeTeams) {
        if (!"IRON_INGOT".equals(matName) && !"GOLD_INGOT".equals(matName)) return false;
        return team >= 0 && activeTeams != null && !activeTeams.contains(team);
    }

    /** True for any sword material across 1.8.8 and 1.21.4+ (cannot be dropped in LIVE). */
    public static boolean isSwordMaterial(String matName) {
        return matName != null && matName.endsWith("_SWORD");
    }

    /** True for real block container inventory types allowed in LIVE. */
    public static boolean isContainerInventoryType(String typeName) {
        return "CHEST".equals(typeName) || "ENDER_CHEST".equals(typeName);
    }

    /** Absolute protection for WAITING / COUNTDOWN / INTRO (even OP / CREATIVE unless editing). */
    public static boolean isPrelobbyProtected(String stateName, boolean introActive, boolean isEditing) {
        if (isEditing) return false;
        return introActive || "WAITING".equals(stateName) || "COUNTDOWN".equals(stateName);
    }

    /** Wrapped lore lines (<= 32 visible chars each) for Red de Retencion (1.8.9 safe). */
    public static final String[] TRAP_WEB_LORE = {
        "\u00a77Crea 2-3 telara\u00f1as por \u00a7e3 s",
        "\u00a77para frenar enemigos.",
        "\u00a78No afecta camas ni generadores."
    };

    /**
     * Pure-Java smooth animation math for Diamond/Emerald floating generator icons.
     */
    public static final class GeneratorAnim {
        public static final float DEFAULT_YAW_STEP = 7.0f;
        public static final double BOB_FREQUENCY = 0.12;
        public static final double BOB_AMPLITUDE = 0.18;

        private GeneratorAnim() {}

        public static float nextYaw(float currentYaw, float stepDeg) {
            if (!Float.isFinite(currentYaw)) return 0.0f;
            float next = (currentYaw + stepDeg) % 360.0f;
            return next < 0.0f ? next + 360.0f : next;
        }

        public static double bobOffsetY(long tick) {
            double off = Math.sin(tick * BOB_FREQUENCY) * BOB_AMPLITUDE;
            return Double.isFinite(off) ? off : 0.0;
        }
    }

    private ClassicMechanics() {}
}
