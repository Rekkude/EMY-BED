package io.recodex.bedwars.platform;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/**
 * Pure-Java manager for BLITZ Connector Bridge "Caja Fuerte" chests:
 * - 3 unlockable types (persisted per UUID via Monedas in Lobby)
 * - Per-team prelobby voting (deterministic, locked types blocked, default ROULETTE)
 * - One-shot free claim in-game (no inventory open, no double-claim)
 * Zero Bukkit dependencies for deterministic unit testing and dual 1.8.8 / 1.21.4 safety.
 */
public final class BlitzChests {
    public enum BlitzChestType {
        ROULETTE("Ruleta All-In", 0L, "45% Oro | 25% Buff | 20% Asedio | 10% Jackpot"),
        GOLD_VAULT("B\u00f3veda de Oro", 750L, "Garantiza +25 Oro"),
        TACTICAL("Cofre T\u00e1ctico", 1000L, "Garantiza 1 Manzana Dorada + 1 Fireball");

        public final String displayName;
        public final long price;
        public final String description;

        BlitzChestType(String displayName, long price, String description) {
            this.displayName = displayName;
            this.price = price;
            this.description = description;
        }

        public boolean isFree() { return price == 0L; }

        public static BlitzChestType parse(String raw) {
            if (raw == null) return ROULETTE;
            for (BlitzChestType t : values()) {
                if (t.name().equalsIgnoreCase(raw) || t.displayName.equalsIgnoreCase(raw)) return t;
            }
            return ROULETTE;
        }
    }

    public enum BuyResult { OK, ALREADY_OWNED, INSUFFICIENT_FUNDS, INVALID }
    public enum VoteResult { OK, LOCKED, INVALID }

    public enum RewardKind { GOLD, SPEED_BUFF, ABSORPTION_BUFF, SIEGE_PACK, JACKPOT, TACTICAL_PACK }

    public static final class Reward {
        public final RewardKind kind;
        public final int gold;
        public final boolean goldenApple;
        public final boolean fireCharge;
        public final int teamWool;
        public final String actionBar;

        public Reward(RewardKind kind, int gold, boolean goldenApple, boolean fireCharge, int teamWool, String actionBar) {
            this.kind = kind;
            this.gold = gold;
            this.goldenApple = goldenApple;
            this.fireCharge = fireCharge;
            this.teamWool = teamWool;
            this.actionBar = actionBar;
        }
    }

    private final Map<UUID, Set<BlitzChestType>> unlocked = new HashMap<>();
    // arenaId -> (playerId -> vote)
    private final Map<String, Map<UUID, BlitzChestType>> votesByArena = new HashMap<>();
    // arenaId -> (playerId -> team)
    private final Map<String, Map<UUID, Integer>> voteTeamsByArena = new HashMap<>();
    // arenaId -> (team -> winning type)
    private final Map<String, Map<Integer, BlitzChestType>> activeTeamTypes = new HashMap<>();
    // arenaId -> set of claimed cell keys "x:y:z"
    private final Map<String, Set<String>> claimedCells = new HashMap<>();

    public boolean isUnlocked(UUID id, BlitzChestType type) {
        if (type == null) return false;
        if (type.isFree()) return true;
        return id != null && unlocked.getOrDefault(id, Collections.emptySet()).contains(type);
    }

    public void unlock(UUID id, BlitzChestType type) {
        if (id == null || type == null || type.isFree()) return;
        unlocked.computeIfAbsent(id, k -> EnumSet.noneOf(BlitzChestType.class)).add(type);
    }

    public BuyResult buy(UUID id, BlitzChestType type, long balance) {
        if (id == null || type == null) return BuyResult.INVALID;
        if (isUnlocked(id, type)) return BuyResult.ALREADY_OWNED;
        if (balance < type.price) return BuyResult.INSUFFICIENT_FUNDS;
        unlock(id, type);
        return BuyResult.OK;
    }

    public VoteResult voteForTeam(String arenaId, int team, UUID playerId, BlitzChestType type) {
        if (arenaId == null || playerId == null || type == null || team < 0) return VoteResult.INVALID;
        if (!isUnlocked(playerId, type)) return VoteResult.LOCKED;
        votesByArena.computeIfAbsent(arenaId, k -> new HashMap<>()).put(playerId, type);
        voteTeamsByArena.computeIfAbsent(arenaId, k -> new HashMap<>()).put(playerId, team);
        return VoteResult.OK;
    }

    public BlitzChestType voteOf(String arenaId, UUID playerId) {
        Map<UUID, BlitzChestType> m = votesByArena.get(arenaId);
        return m == null ? null : m.get(playerId);
    }

    /** Deterministic per-team resolution: ROULETTE wins ties and serves as default when no votes. */
    public BlitzChestType resolveTeamWinner(String arenaId, int team) {
        Map<UUID, BlitzChestType> votes = votesByArena.get(arenaId);
        Map<UUID, Integer> teams = voteTeamsByArena.get(arenaId);
        if (votes == null || teams == null) return BlitzChestType.ROULETTE;
        EnumMap<BlitzChestType, Integer> counts = new EnumMap<>(BlitzChestType.class);
        for (BlitzChestType t : BlitzChestType.values()) counts.put(t, 0);
        for (Map.Entry<UUID, BlitzChestType> en : votes.entrySet()) {
            Integer t = teams.get(en.getKey());
            if (t != null && t == team) {
                counts.put(en.getValue(), counts.get(en.getValue()) + 1);
            }
        }
        BlitzChestType best = BlitzChestType.ROULETTE;
        int bestCount = counts.get(BlitzChestType.ROULETTE);
        for (BlitzChestType cand : new BlitzChestType[]{BlitzChestType.GOLD_VAULT, BlitzChestType.TACTICAL}) {
            int c = counts.get(cand);
            if (c > bestCount) { best = cand; bestCount = c; }
        }
        return best;
    }

    public void freezeArenaWinners(String arenaId, int teamCount) {
        if (arenaId == null) return;
        Map<Integer, BlitzChestType> map = new HashMap<>();
        for (int t = 0; t < teamCount; t++) {
            map.put(t, resolveTeamWinner(arenaId, t));
        }
        activeTeamTypes.put(arenaId, map);
    }

    public BlitzChestType activeTypeForTeam(String arenaId, int team) {
        Map<Integer, BlitzChestType> m = activeTeamTypes.get(arenaId);
        if (m == null) return BlitzChestType.ROULETTE;
        return m.getOrDefault(team, BlitzChestType.ROULETTE);
    }

    public boolean claim(String arenaId, String cellKey) {
        if (arenaId == null || cellKey == null) return false;
        return claimedCells.computeIfAbsent(arenaId, k -> new HashSet<>()).add(cellKey);
    }

    public boolean isClaimed(String arenaId, String cellKey) {
        Set<String> s = claimedCells.get(arenaId);
        return s != null && s.contains(cellKey);
    }

    public void clearArena(String arenaId) {
        votesByArena.remove(arenaId);
        voteTeamsByArena.remove(arenaId);
        activeTeamTypes.remove(arenaId);
        claimedCells.remove(arenaId);
    }

    public void clearAll() {
        votesByArena.clear();
        voteTeamsByArena.clear();
        activeTeamTypes.clear();
        claimedCells.clear();
    }

    /** Exact deterministic reward roll (roll0to99 in 0..99). */
    public static Reward rollReward(BlitzChestType type, int roll0to99) {
        int r = Math.floorMod(roll0to99, 100);
        if (type == BlitzChestType.GOLD_VAULT) {
            return new Reward(RewardKind.GOLD, 25, false, false, 0,
                "\u00a76\u2726 B\u00f3veda de Oro: \u00a7e+25 Oro");
        }
        if (type == BlitzChestType.TACTICAL) {
            return new Reward(RewardKind.TACTICAL_PACK, 0, true, true, 0,
                "\u00a7b\u2726 Cofre T\u00e1ctico: \u00a7e1 Manzana Dorada + 1 Fireball");
        }
        // ROULETTE: 45% +15..25 Oro, 25% buff, 20% siege pack, 10% JACKPOT
        if (r < 45) {
            int g = 15 + (r % 11); // 15..25
            return new Reward(RewardKind.GOLD, g, false, false, 0,
                "\u00a76\u2726 Ruleta All-In: \u00a7e+" + g + " Oro");
        }
        if (r < 70) {
            if ((r & 1) == 0) {
                return new Reward(RewardKind.SPEED_BUFF, 0, false, false, 0,
                    "\u00a7b\u2726 Ruleta All-In: \u00a7bVelocidad II (12s)");
            }
            return new Reward(RewardKind.ABSORPTION_BUFF, 0, false, false, 0,
                "\u00a7e\u2726 Ruleta All-In: \u00a7eAbsorci\u00f3n I (15s)");
        }
        if (r < 90) {
            return new Reward(RewardKind.SIEGE_PACK, 0, false, true, 16,
                "\u00a7c\u2726 Ruleta All-In: \u00a7f1 Fireball + 16 Bloques");
        }
        return new Reward(RewardKind.JACKPOT, 40, true, false, 0,
            "\u00a76\u2726 \u00a1JACKPOT! \u00a7e+40 Oro + 1 Manzana Dorada");
    }

    public void save(Path path) throws IOException {
        Set<UUID> all = new TreeSet<>(Comparator.comparing(UUID::toString));
        all.addAll(unlocked.keySet());
        StringBuilder sb = new StringBuilder();
        for (UUID id : all) {
            List<String> names = new ArrayList<>();
            for (BlitzChestType t : unlocked.getOrDefault(id, Collections.emptySet())) names.add(t.name());
            Collections.sort(names);
            sb.append(id).append('=').append(String.join(",", names)).append('\n');
        }
        if (path.getParent() != null) Files.createDirectories(path.getParent());
        Files.write(path, sb.toString().getBytes(StandardCharsets.UTF_8));
    }

    public static BlitzChests load(Path path) throws IOException {
        BlitzChests store = new BlitzChests();
        if (path == null || !Files.isRegularFile(path)) return store;
        for (String line : Files.readAllLines(path, StandardCharsets.UTF_8)) {
            int eq = line.indexOf('=');
            if (eq <= 0) continue;
            UUID id;
            try { id = UUID.fromString(line.substring(0, eq).trim()); } catch (IllegalArgumentException ex) { continue; }
            String val = line.substring(eq + 1).trim();
            if (!val.isEmpty()) {
                for (String tok : val.split(",")) {
                    BlitzChestType t = BlitzChestType.parse(tok.trim());
                    if (!t.isFree()) store.unlock(id, t);
                }
            }
        }
        return store;
    }
}
