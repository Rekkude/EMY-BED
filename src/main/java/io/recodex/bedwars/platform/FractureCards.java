package io.recodex.bedwars.platform;

import java.util.*;

/**
 * Pure-Java specification and state tracker for FRACTURE shop additions:
 * - PvP Fishing Rod (5 Gold)
 * - 5 consumable "Cartas de Grieta" with per-player cooldowns,
 *   temporary emergency bridge cells (8s TTL), and team forge overload (20s).
 * Zero Bukkit dependencies for unit testing and dual 1.8.8 / 1.21.4 safety.
 */
public final class FractureCards {
    public static final int FISHING_ROD_GOLD_COST = 5;
    public static final int BRIDGE_MAX_BLOCKS = 8;
    public static final long BRIDGE_TTL_MS = 8_000L;
    public static final double GRAVITY_WAVE_RADIUS = 4.0;
    public static final long FORGE_OVERLOAD_DURATION_MS = 20_000L;
    public static final int GOLD_TO_CREDITS = 2;
    public static final int EMERALD_TO_CREDITS = 8;

    public enum Currency {
        GOLD("Oro", GOLD_TO_CREDITS),
        EMERALD("Esmeralda", EMERALD_TO_CREDITS);

        public final String displayName;
        public final int creditValue;

        Currency(String displayName, int creditValue) {
            this.displayName = displayName;
            this.creditValue = creditValue;
        }
    }

    public enum Card {
        VOID_STEP("Paso del Vac\u00edo", Currency.GOLD, 4, 10,
            "Impulso hacia adelante + 2.5s Velocidad II"),
        BRIDGE_EMERGENCY("Puente de Emergencia", Currency.GOLD, 6, 14,
            "8 bloques temporales morados (8s)"),
        GRAVITY_WAVE("Onda de Gravedad", Currency.EMERALD, 1, 15,
            "Empuja enemigos en radio de 4 bloques"),
        AMETHYST_SHIELD("Escudo de Amatista", Currency.EMERALD, 2, 20,
            "Absorci\u00f3n II (8s) + Resistencia I (6s)"),
        FORGE_OVERLOAD("Sobrecarga de Forja", Currency.EMERALD, 3, 35,
            "Duplica el drop de tu forja (20s)");

        public final String title;
        public final Currency currency;
        public final int cost;
        public final int cooldownSeconds;
        public final String shortEffect;

        Card(String title, Currency currency, int cost, int cooldownSeconds, String shortEffect) {
            this.title = title;
            this.currency = currency;
            this.cost = cost;
            this.cooldownSeconds = cooldownSeconds;
            this.shortEffect = shortEffect;
        }

        public String costLabel() {
            String unit = (currency == Currency.EMERALD && cost > 1) ? "Esmeraldas" : currency.displayName;
            return cost + " " + unit;
        }

        public int creditCost() {
            return cost * currency.creditValue;
        }

        public static Card fromDisplayName(String raw) {
            if (raw == null) return null;
            String clean = stripColor(raw).trim();
            for (Card c : values()) {
                if (clean.equalsIgnoreCase(c.title) || clean.contains(c.title)) return c;
            }
            return null;
        }
    }

    public static final class BridgeCell {
        public final String arenaId;
        public final int x, y, z;
        public final long expiresAtMs;

        public BridgeCell(String arenaId, int x, int y, int z, long expiresAtMs) {
            this.arenaId = arenaId;
            this.x = x;
            this.y = y;
            this.z = z;
            this.expiresAtMs = expiresAtMs;
        }
    }

    private final Map<String, Long> cooldownUntilMs = new HashMap<>();
    private final Map<String, Long> forgeOverloadUntilMs = new HashMap<>();
    private final List<BridgeCell> bridgeCells = new ArrayList<>();

    private static String cdKey(UUID id, Card card) {
        return id + ":" + card.name();
    }

    public int remainingCooldownSec(UUID id, Card card, long nowMs) {
        if (id == null || card == null) return 0;
        long until = cooldownUntilMs.getOrDefault(cdKey(id, card), 0L);
        if (nowMs >= until) return 0;
        return (int) Math.ceil((until - nowMs) / 1000.0);
    }

    public boolean tryUse(UUID id, Card card, long nowMs) {
        if (id == null || card == null) return false;
        if (remainingCooldownSec(id, card, nowMs) > 0) return false;
        cooldownUntilMs.put(cdKey(id, card), nowMs + card.cooldownSeconds * 1000L);
        return true;
    }

    public void activateOverload(String teamKey, long nowMs) {
        if (teamKey == null || teamKey.isEmpty()) return;
        forgeOverloadUntilMs.put(teamKey, nowMs + FORGE_OVERLOAD_DURATION_MS);
    }

    public boolean isOverloaded(String teamKey, long nowMs) {
        if (teamKey == null) return false;
        return nowMs < forgeOverloadUntilMs.getOrDefault(teamKey, 0L);
    }

    public int forgeDropMultiplier(String teamKey, long nowMs) {
        return isOverloaded(teamKey, nowMs) ? 2 : 1;
    }

    public void trackBridgeCell(String arenaId, int x, int y, int z, long nowMs) {
        if (arenaId == null) return;
        bridgeCells.add(new BridgeCell(arenaId, x, y, z, nowMs + BRIDGE_TTL_MS));
    }

    public List<BridgeCell> popExpiredBridgeCells(long nowMs) {
        if (bridgeCells.isEmpty()) return Collections.emptyList();
        List<BridgeCell> expired = new ArrayList<>();
        Iterator<BridgeCell> it = bridgeCells.iterator();
        while (it.hasNext()) {
            BridgeCell c = it.next();
            if (nowMs >= c.expiresAtMs) {
                expired.add(c);
                it.remove();
            }
        }
        return expired;
    }

    public List<BridgeCell> popArenaBridgeCells(String arenaId) {
        if (arenaId == null || bridgeCells.isEmpty()) return Collections.emptyList();
        List<BridgeCell> out = new ArrayList<>();
        Iterator<BridgeCell> it = bridgeCells.iterator();
        while (it.hasNext()) {
            BridgeCell c = it.next();
            if (arenaId.equals(c.arenaId)) {
                out.add(c);
                it.remove();
            }
        }
        return out;
    }

    public int trackedBridgeCount(String arenaId) {
        int n = 0;
        for (BridgeCell c : bridgeCells) if (arenaId.equals(c.arenaId)) n++;
        return n;
    }

    public void clearPlayer(UUID id) {
        if (id == null) return;
        String prefix = id + ":";
        cooldownUntilMs.entrySet().removeIf(en -> en.getKey().startsWith(prefix));
    }

    public void clearArena(String arenaId) {
        if (arenaId == null) return;
        String prefix = arenaId + ":";
        forgeOverloadUntilMs.entrySet().removeIf(en -> en.getKey().startsWith(prefix));
        popArenaBridgeCells(arenaId);
    }

    public void clearAll() {
        cooldownUntilMs.clear();
        forgeOverloadUntilMs.clear();
        bridgeCells.clear();
    }

    private static String stripColor(String s) {
        StringBuilder sb = new StringBuilder(s.length());
        for (int i = 0; i < s.length(); i++) {
            char ch = s.charAt(i);
            if (ch == '\u00a7' && i + 1 < s.length()) { i++; continue; }
            sb.append(ch);
        }
        return sb.toString();
    }
}
