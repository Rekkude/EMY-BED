package io.recodex.bedwars.platform.shop;

import java.util.*;

/**
 * Clean-room MIT pure-Java helpers for EMY-BED Alma EMY (FASE B.6),
 * CombatProfile, real Base Forge scaling, entity caps, MatchAwardsTracker,
 * TeamPing cooldowns, and LootPop formatting. Zero Bukkit dependency.
 */
public final class AlmaEmy {
    public enum CombatProfile { FAST, TACTICAL }

    /** Cosmetic island NPC themes selectable per team (compatible 1.8.8 / 1.21.4). */
    public enum NpcTheme {
        VILLAGER("VILLAGER"),
        ZOMBIE("ZOMBIE"),
        SKELETON("SKELETON"),
        BLAZE("BLAZE"),
        WITCH("WITCH"),
        IRON_GOLEM("IRON_GOLEM");

        public final String entityTypeName;
        NpcTheme(String entityTypeName) { this.entityTypeName = entityTypeName; }

        public static NpcTheme parse(String raw) {
            if (raw == null) return VILLAGER;
            String s = raw.trim().toUpperCase(Locale.ROOT);
            if (s.equals("GOLEM") || s.equals("IRON_GOLEM")) return IRON_GOLEM;
            for (NpcTheme t : values()) if (t.name().equals(s)) return t;
            return VILLAGER;
        }
    }

    /** Base Forge & Map generator constants (CLASSIC calmed rhythm). */
    public static final double BASE_IRON_INTERVAL_SEC = 1.8;
    public static final double BASE_GOLD_INTERVAL_SEC = 7.0;

    /** Base Forge scaling: Nv.0 1.0x, Nv.1 +50%, Nv.2 +100%, Nv.3 +100% + Emerald (45s), Nv.4 +200% + Emerald (25s). */
    public static double forgeIntervalSec(double baseIntervalSec, int forgeLevel, boolean turbo) {
        int lv = Math.max(0, Math.min(4, forgeLevel));
        double speedMult = 1.0;
        if (lv == 1) speedMult = 1.5;
        else if (lv == 2 || lv == 3) speedMult = 2.0;
        else if (lv >= 4) speedMult = 3.0;
        if (turbo) speedMult *= 1.25;
        return Math.max(0.4, baseIntervalSec / speedMult);
    }

    /** Integer convenience overload. */
    public static int forgeInterval(int baseInterval, int forgeLevel, boolean turbo) {
        return Math.max(1, (int) Math.round(forgeIntervalSec(baseInterval, forgeLevel, turbo)));
    }

    /** Forge upgrade diamond cost: 2/4/6/8 (Solo/Duos) or 4/8/12/16 (3v3/4v4). */
    public static int forgeCostDiamonds(int nextLevel, boolean large) {
        int lv = Math.max(1, Math.min(4, nextLevel));
        return large ? lv * 4 : lv * 2;
    }

    /** Base island Emerald interval unlocked at Forge level 3 (45s) and accelerated at level 4 (25s). */
    public static int forgeBaseEmeraldInterval(int forgeLevel, boolean turbo) {
        if (forgeLevel < 3) return -1;
        int base = forgeLevel >= 4 ? 25 : 45;
        if (turbo) base = Math.max(1, (int) Math.round(base / 1.25));
        return base;
    }

    /** Diamond generator intervals: Nv.I 30s -> Nv.II 20s (04:00) -> Nv.III 12s (12:00). */
    public static int diamondIntervalSec(int matchSeconds) {
        if (matchSeconds >= 720) return 12;
        if (matchSeconds >= 240) return 20;
        return 30;
    }

    public static String diamondTierRoman(int matchSeconds) {
        if (matchSeconds >= 720) return "III";
        if (matchSeconds >= 240) return "II";
        return "I";
    }

    /** Emerald (Mid) generator intervals: Nv.I 55s -> Nv.II 40s (08:00) -> Nv.III 25s (16:00). */
    public static int emeraldIntervalSec(int matchSeconds) {
        if (matchSeconds >= 960) return 25;
        if (matchSeconds >= 480) return 40;
        return 55;
    }

    public static String emeraldTierRoman(int matchSeconds) {
        if (matchSeconds >= 960) return "III";
        if (matchSeconds >= 480) return "II";
        return "I";
    }

    /** Ground caps: Iron 32 (40 large), Gold 12, Diamond 4, Emerald 4. */
    public static int groundCapIron(boolean large) { return large ? 40 : 32; }
    public static int groundCapGold(boolean large) { return 12; }
    public static int groundCapDiamond(boolean large) { return 4; }
    public static int groundCapEmerald(boolean large) { return 4; }

    /** Per-player tactical ping cooldown (3s) and active duration (4s). */
    public static final class TeamPing {
        public static final long COOLDOWN_MS = 3000L;
        public static final long DURATION_MS = 4000L;
        private final Map<UUID, Long> lastMs = new HashMap<>();

        public boolean allow(UUID player, long nowMs) {
            Long prev = lastMs.get(player);
            if (prev != null && nowMs - prev < COOLDOWN_MS) return false;
            lastMs.put(player, nowMs);
            return true;
        }

        public void remove(UUID player) { lastMs.remove(player); }
        public void clearAll() { lastMs.clear(); }
    }

    /** Loot Pop exact mineral pickup formatter. */
    public static String lootPopText(String materialName, int amount) {
        int amt = Math.max(1, amount);
        if (materialName == null) return "";
        String m = materialName.toUpperCase(Locale.ROOT);
        if (m.equals("IRON_INGOT")) return "\u00a7f+" + amt + " Hierro";
        if (m.equals("GOLD_INGOT")) return "\u00a76+" + amt + " Oro";
        if (m.equals("DIAMOND")) return "\u00a7b+" + amt + " Diamante";
        if (m.equals("EMERALD")) return "\u00a7a+" + amt + " Esmeralda";
        return "";
    }

    /** Clutch detection (<= 4 HP remaining on elimination/kill). */
    public static boolean isClutchKill(double hpRemaining) {
        return hpRemaining > 0.0 && hpRemaining <= 4.0;
    }

    /** Bounded per-team utility caps and cooldowns (CLASSIC). */
    public static final int MAX_SILVERFISH_PER_TEAM = 3;
    public static final int MAX_GOLEM_PER_TEAM = 3;
    public static final int MAX_SLIMEPAD_PER_TEAM = 2;
    public static final int FIREBALL_MAX_INV = 8;
    public static final int TNT_MAX_INV = 4;
    public static final int TNT_MAX_ACTIVE_PER_TEAM = 4;
    public static final long FIREBALL_COOLDOWN_MS = 0L;
    public static final long TNT_COOLDOWN_MS = 0L;
    public static final long GOLEM_COOLDOWN_MS = 3_000L;
    public static final long SILVERFISH_COOLDOWN_MS = 5_000L;
    public static final long SLIMEPAD_COOLDOWN_MS = 20_000L;
    public static final int SILVERFISH_TTL_SEC = 15;
    public static final int GOLEM_TTL_SEC = 240;
    public static final int SLIMEPAD_TTL_SEC = 15;

    /** Generic per-player millisecond cooldown tracker (zero Bukkit dependency). */
    public static final class CooldownTracker {
        private final long cooldownMs;
        private final Map<UUID, Long> lastMs = new HashMap<>();

        public CooldownTracker(long cooldownMs) {
            this.cooldownMs = Math.max(0L, cooldownMs);
        }

        public boolean allow(UUID player, long nowMs) {
            if (cooldownMs <= 0L) return true;
            if (player == null) return false;
            Long prev = lastMs.get(player);
            if (prev != null && nowMs - prev < cooldownMs) return false;
            lastMs.put(player, nowMs);
            return true;
        }

        public long remainingSec(UUID player, long nowMs) {
            if (cooldownMs <= 0L || player == null) return 0L;
            Long prev = lastMs.get(player);
            if (prev == null) return 0L;
            long rem = cooldownMs - (nowMs - prev);
            return rem <= 0L ? 0L : (rem + 999L) / 1000L;
        }

        public void remove(UUID player) { lastMs.remove(player); }
        public void clearAll() { lastMs.clear(); }
    }

    public static boolean canSpawnForTeam(int activeCount, int maxAllowed) {
        return activeCount < maxAllowed;
    }

    /** Compact tower blueprint offsets (forward, up, right) for incremental 3-4 blocks/tick placement. */
    public static List<int[]> compactTowerOffsets() {
        List<int[]> out = new ArrayList<>();
        // Small 3x3 ring walls height 3 + ladder column + small top lip
        for (int y = 0; y < 3; y++) {
            out.add(new int[]{1, y, -1}); out.add(new int[]{1, y, 0}); out.add(new int[]{1, y, 1});
            out.add(new int[]{0, y, -1}); out.add(new int[]{0, y, 1});
            out.add(new int[]{-1, y, -1}); out.add(new int[]{-1, y, 1});
            if (y > 0) out.add(new int[]{-1, y, 0});
        }
        // Top lip
        out.add(new int[]{1, 3, -1}); out.add(new int[]{1, 3, 0}); out.add(new int[]{1, 3, 1});
        out.add(new int[]{0, 3, -1}); out.add(new int[]{0, 3, 1});
        out.add(new int[]{-1, 3, -1}); out.add(new int[]{-1, 3, 0}); out.add(new int[]{-1, 3, 1});
        return out;
    }

    /** Fun MVP awards tracker + 1-per-player GG tracker. */
    public static final class MatchAwardsTracker {
        private final Map<UUID, Integer> beds = new HashMap<>();
        private final Map<UUID, Integer> voidKills = new HashMap<>();
        private final Map<UUID, Integer> blocksPlaced = new HashMap<>();
        private final Map<UUID, Integer> clutchKills = new HashMap<>();
        private final Map<UUID, Integer> shadowKills = new HashMap<>();
        private final Map<UUID, Integer> cheersSent = new HashMap<>();
        private final Map<UUID, Integer> cheersReceived = new HashMap<>();
        private final Set<UUID> ggSent = new HashSet<>();

        public void recordBed(UUID id) { if (id != null) beds.put(id, beds.getOrDefault(id, 0) + 1); }
        public void recordVoidKill(UUID id) { if (id != null) voidKills.put(id, voidKills.getOrDefault(id, 0) + 1); }
        public void recordBlock(UUID id) { if (id != null) blocksPlaced.put(id, blocksPlaced.getOrDefault(id, 0) + 1); }
        public void recordClutch(UUID id) { if (id != null) clutchKills.put(id, clutchKills.getOrDefault(id, 0) + 1); }
        public void recordShadowKill(UUID id) { if (id != null) shadowKills.put(id, shadowKills.getOrDefault(id, 0) + 1); }
        public void recordCheer(UUID sender, UUID receiver) {
            if (sender != null) cheersSent.put(sender, cheersSent.getOrDefault(sender, 0) + 1);
            if (receiver != null) cheersReceived.put(receiver, cheersReceived.getOrDefault(receiver, 0) + 1);
        }
        public int cheersSent(UUID id) { return id == null ? 0 : cheersSent.getOrDefault(id, 0); }
        public int cheersReceived(UUID id) { return id == null ? 0 : cheersReceived.getOrDefault(id, 0); }
        public int beds(UUID id) { return id == null ? 0 : beds.getOrDefault(id, 0); }
        public int voidKills(UUID id) { return id == null ? 0 : voidKills.getOrDefault(id, 0); }
        public int blocksPlaced(UUID id) { return id == null ? 0 : blocksPlaced.getOrDefault(id, 0); }

        public boolean claimGg(UUID id) { return id != null && ggSent.add(id); }

        public static final class Award {
            public final String title;
            public final UUID winner;
            public final int value;
            public Award(String title, UUID winner, int value) {
                this.title = title; this.winner = winner; this.value = value;
            }
        }

        private static Award top(String title, Map<UUID, Integer> map) {
            UUID best = null;
            int bestVal = 0;
            for (Map.Entry<UUID, Integer> en : map.entrySet()) {
                if (en.getValue() > bestVal) { best = en.getKey(); bestVal = en.getValue(); }
            }
            return best == null ? null : new Award(title, best, bestVal);
        }

        public List<Award> computeAwards(UUID lastStanding) {
            List<Award> out = new ArrayList<>();
            Award a;
            if ((a = top("Demolici\u00f3n", beds)) != null) out.add(a);
            if ((a = top("Pesadilla del Vac\u00edo", voidKills)) != null) out.add(a);
            if ((a = top("Arquitecto", blocksPlaced)) != null) out.add(a);
            if ((a = top("Sombra", shadowKills)) != null) out.add(a);
            if ((a = top("\u00a1CLUTCH!", clutchKills)) != null) out.add(a);
            if ((a = top("Compa\u00f1erismo", cheersReceived)) != null) out.add(a);
            if (lastStanding != null) out.add(new Award("\u00daltimo en pie", lastStanding, 1));
            return out;
        }

        public void clearAll() {
            beds.clear(); voidKills.clear(); blocksPlaced.clear();
            clutchKills.clear(); shadowKills.clear();
            cheersSent.clear(); cheersReceived.clear(); ggSent.clear();
        }
    }

    /** Social spectator state: anti-ghosting Team Cam lock, 20s cheer cooldown, and mute toggle. */
    public static final class SpectatorSocial {
        public static final long CHEER_COOLDOWN_MS = 20_000L;
        public static final int MAX_MENU_TITLE_188 = 30;
        public static final String TITLE_ALLIES = "\u00a78EMY \u00a77\u25b8 \u00a7b\u00a7lALIADOS";
        public static final String TITLE_CHEERS = "\u00a78EMY \u00a77\u25b8 \u00a7a\u00a7lALIENTO";
        public static final String TITLE_STYLE = "\u00a78EMY \u00a77\u25b8 \u00a7e\u00a7lTU ESTILO";
        public static final String[] CHEER_MESSAGES = {
            "\u00a1Buen clutch!",
            "\u00a1\u00c1nimo, t\u00fa puedes!",
            "\u00a1Bien jugado!"
        };

        private final Map<UUID, Long> lastCheerMs = new HashMap<>();
        private final Set<UUID> mutedCheers = new HashSet<>();

        public static boolean mustLockTeamCam(int aliveAllies) {
            return aliveAllies >= 1;
        }

        public static String formatCheerActionBar(String senderName, String message) {
            return "\u00a7b\u2726 " + senderName + ": \u00a7f" + message;
        }

        public boolean allowCheer(UUID spectator, long nowMs) {
            if (spectator == null) return false;
            Long prev = lastCheerMs.get(spectator);
            if (prev != null && nowMs - prev < CHEER_COOLDOWN_MS) return false;
            lastCheerMs.put(spectator, nowMs);
            return true;
        }

        public long remainingCooldownSec(UUID spectator, long nowMs) {
            Long prev = lastCheerMs.get(spectator);
            if (prev == null) return 0L;
            long rem = CHEER_COOLDOWN_MS - (nowMs - prev);
            return rem <= 0L ? 0L : (rem + 999L) / 1000L;
        }

        public boolean isMuted(UUID target) { return target != null && mutedCheers.contains(target); }

        /** Toggle cheer muting; returns true if now MUTED, false if UNMUTED. */
        public boolean toggleMute(UUID target) {
            if (target == null) return false;
            if (!mutedCheers.add(target)) {
                mutedCheers.remove(target);
                return false;
            }
            return true;
        }

        public void remove(UUID id) {
            lastCheerMs.remove(id);
            mutedCheers.remove(id);
        }

        public void clearAll() {
            lastCheerMs.clear();
            mutedCheers.clear();
        }
    }

    private AlmaEmy() {}
}
