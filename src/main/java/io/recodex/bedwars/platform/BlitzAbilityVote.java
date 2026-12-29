package io.recodex.bedwars.platform;

import java.util.*;

/**
 * Pure-Java manager for live BLITZ ("El Precio del Oro") prelobby Ability Voting.
 * - 6 balanced abilities with real, measurable gameplay effects.
 * - 1 vote per UUID (changeable until match starts), removed automatically on quit/leave.
 * - Deterministic winner resolution: majority wins; ties broken by enum order; 0 votes -> PURE.
 * - Admin force override supported for TEST (1 player) / debugging.
 * Zero Bukkit dependencies for deterministic unit testing and dual 1.8.8 / 1.21.4 / Bedrock safety.
 */
public final class BlitzAbilityVote {
    public enum Ability {
        PURE("Modo Puro", "IRON_SWORD", "IRON_SWORD",
                "Sin habilidad extra.",
                "BLITZ cl\u00e1sico: El Precio del Oro."),
        GOLD_RUSH("Fiebre del Oro", "GOLD_INGOT", "GOLD_INGOT",
                "+35% de Oro en dividendos y bajas.",
                "Econom\u00eda acelerada desde el inicio."),
        SAFE_VAULT("B\u00f3veda Segura", "SHIELD", "IRON_CHESTPLATE",
                "-50% p\u00e9rdida de Oro al morir o caer.",
                "Resistencia I (4s) al reaparecer."),
        LIGHT_STEP("Pasos Ligeros", "FEATHER", "FEATHER",
                "Velocidad I constante en partida.",
                "M\u00e1s movilidad sin alterar el knockback."),
        ARENA_SURGE("Impulso de Arena", "BLAZE_POWDER", "BLAZE_POWDER",
                "+8 Oro por eliminaci\u00f3n enemiga.",
                "+15 Oro al romper carga de cama."),
        VIGOR("Vigor Dorado", "GOLDEN_APPLE", "GOLDEN_APPLE",
                "2 corazones dorados (12s) por baja.",
                "Absorci\u00f3n I tambi\u00e9n al reaparecer.");

        public final String displayName;
        public final String modernIcon;
        public final String legacyIcon;
        public final String line1;
        public final String line2;

        Ability(String displayName, String modernIcon, String legacyIcon, String line1, String line2) {
            this.displayName = displayName;
            this.modernIcon = modernIcon;
            this.legacyIcon = legacyIcon;
            this.line1 = line1;
            this.line2 = line2;
        }

        public static Ability parse(String raw) {
            if (raw == null || raw.trim().isEmpty()) return null;
            String k = raw.trim().toUpperCase(Locale.ROOT);
            for (Ability a : values()) {
                if (a.name().equals(k) || a.displayName.equalsIgnoreCase(raw.trim())) return a;
            }
            if (k.startsWith("GOLD") || k.startsWith("FIEBRE")) return GOLD_RUSH;
            if (k.startsWith("SAFE") || k.startsWith("BOVEDA") || k.startsWith("B\u00d3VEDA") || k.startsWith("ESCUDO")) return SAFE_VAULT;
            if (k.startsWith("LIGHT") || k.startsWith("PASO") || k.startsWith("SPEED")) return LIGHT_STEP;
            if (k.startsWith("ARENA") || k.startsWith("IMPULSO") || k.startsWith("SURGE")) return ARENA_SURGE;
            if (k.startsWith("VIGOR") || k.startsWith("REGEN")) return VIGOR;
            if (k.startsWith("PURE") || k.startsWith("PURO") || k.startsWith("NONE")) return PURE;
            return null;
        }
    }

    public static final String GUI_TITLE = "\u00a76\u2726 \u00a7lHabilidades BLITZ";
    public static final int[] GUI_SLOTS = {10, 11, 12, 14, 15, 16};
    public static final double GOLD_RUSH_MULTIPLIER = 1.35;
    public static final double SAFE_VAULT_LOSS_FACTOR = 0.50;
    public static final int ARENA_SURGE_KILL_BONUS = 8;
    public static final int ARENA_SURGE_BED_BONUS = 15;
    public static final int SAFE_VAULT_RESPAWN_RES_TICKS = 80;
    public static final int VIGOR_ABSORPTION_TICKS = 240;

    private final Map<String, Map<UUID, Ability>> votesByArena = new HashMap<>();
    private final Map<String, Ability> activeByArena = new HashMap<>();
    private final Map<String, Ability> forcedByArena = new HashMap<>();
    private boolean votingEnabled = true;

    public boolean isVotingEnabled() {
        return votingEnabled;
    }

    public void setVotingEnabled(boolean enabled) {
        this.votingEnabled = enabled;
    }

    public boolean vote(String arenaId, UUID playerId, Ability ability) {
        if (!votingEnabled || arenaId == null || playerId == null || ability == null) return false;
        votesByArena.computeIfAbsent(arenaId, k -> new HashMap<>()).put(playerId, ability);
        return true;
    }

    public boolean removeVote(String arenaId, UUID playerId) {
        if (arenaId == null || playerId == null) return false;
        Map<UUID, Ability> m = votesByArena.get(arenaId);
        if (m == null) return false;
        return m.remove(playerId) != null;
    }

    public Ability voteOf(String arenaId, UUID playerId) {
        Map<UUID, Ability> m = votesByArena.get(arenaId);
        return m == null ? null : m.get(playerId);
    }

    public int totalVotes(String arenaId) {
        Map<UUID, Ability> m = votesByArena.get(arenaId);
        return m == null ? 0 : m.size();
    }

    public int countFor(String arenaId, Ability ability) {
        Map<UUID, Ability> m = votesByArena.get(arenaId);
        if (m == null || ability == null) return 0;
        int c = 0;
        for (Ability v : m.values()) if (v == ability) c++;
        return c;
    }

    public int percentFor(String arenaId, Ability ability) {
        int tot = totalVotes(arenaId);
        if (tot <= 0) return 0;
        return (int) Math.round((countFor(arenaId, ability) * 100.0) / tot);
    }

    public void forceAbility(String arenaId, Ability ability) {
        if (arenaId == null) return;
        if (ability == null) forcedByArena.remove(arenaId);
        else forcedByArena.put(arenaId, ability);
    }

    public Ability forcedOf(String arenaId) {
        return arenaId == null ? null : forcedByArena.get(arenaId);
    }

    /** Deterministic resolution: forced override > strict majority > enum-order tie-break > PURE (0 votes). */
    public Ability resolveWinner(String arenaId) {
        Ability forced = forcedOf(arenaId);
        if (forced != null) return forced;
        int tot = totalVotes(arenaId);
        if (tot <= 0) return Ability.PURE;
        Ability best = Ability.PURE;
        int bestCount = -1;
        for (Ability cand : Ability.values()) {
            int c = countFor(arenaId, cand);
            if (c > bestCount) {
                bestCount = c;
                best = cand;
            }
        }
        return best;
    }

    public Ability freezeWinner(String arenaId) {
        if (arenaId == null) return Ability.PURE;
        Ability win = resolveWinner(arenaId);
        activeByArena.put(arenaId, win);
        return win;
    }

    public Ability activeOf(String arenaId) {
        if (arenaId == null) return Ability.PURE;
        return activeByArena.getOrDefault(arenaId, Ability.PURE);
    }

    public boolean isActive(String arenaId, Ability ability) {
        return ability != null && activeOf(arenaId) == ability;
    }

    /** Applies GOLD_RUSH (+35%) multiplier when active. */
    public int applyGoldBonus(String arenaId, int baseGold) {
        if (baseGold <= 0) return baseGold;
        if (activeOf(arenaId) == Ability.GOLD_RUSH) {
            return (int) Math.max(baseGold + 1, Math.round(baseGold * GOLD_RUSH_MULTIPLIER));
        }
        return baseGold;
    }

    /** Applies SAFE_VAULT (-50%) reduction to death/void gold loss when active. */
    public int applyDeathLoss(String arenaId, int baseLoss) {
        if (baseLoss <= 0) return 0;
        if (activeOf(arenaId) == Ability.SAFE_VAULT) {
            return (int) Math.round(baseLoss * SAFE_VAULT_LOSS_FACTOR);
        }
        return baseLoss;
    }

    public int killGoldBonus(String arenaId) {
        return activeOf(arenaId) == Ability.ARENA_SURGE ? ARENA_SURGE_KILL_BONUS : 0;
    }

    public int bedChargeGoldBonus(String arenaId) {
        return activeOf(arenaId) == Ability.ARENA_SURGE ? ARENA_SURGE_BED_BONUS : 0;
    }

    public void clearArena(String arenaId) {
        if (arenaId == null) return;
        votesByArena.remove(arenaId);
        activeByArena.remove(arenaId);
    }

    public void clearAll() {
        votesByArena.clear();
        activeByArena.clear();
        forcedByArena.clear();
    }
}
