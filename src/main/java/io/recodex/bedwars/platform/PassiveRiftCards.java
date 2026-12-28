package io.recodex.bedwars.platform;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/**
 * Pure-Java persistent passive Rift Cards for FRACTURE (Lobby unlock + Prelobby equip only).
 * Zero in-game consumables and zero Nether Star during PLAYING.
 */
public final class PassiveRiftCards {
    public static final int BASE_REVIVE_SECONDS = 10;
    public static final int MEDIC_REVIVE_SECONDS = 6;
    public static final int BASE_REVIVE_TICKS = BASE_REVIVE_SECONDS * 20;   // 200
    public static final int MEDIC_REVIVE_TICKS = MEDIC_REVIVE_SECONDS * 20; // 120
    public static final int DOWNED_BLEEDOUT_SECONDS = 25;
    public static final int DOWNED_BLEEDOUT_TICKS = DOWNED_BLEEDOUT_SECONDS * 20; // 500
    public static final double VOID_FEET_FALL_MULT = 0.70;
    public static final int RESPAWN_EXTRA_WOOL = 16;
    public static final int RESONANT_FORGE_CHANCE_PCT = 15;
    public static final int LIGHT_STEP_SPEED_TICKS = 80; // 4 s

    public enum Card {
        SUPPLY_FAST("Suministro R\u00e1pido", 0L, "+16 lanas al reaparecer"),
        VOID_FEET("Pies de Vac\u00edo", 0L, "-30% da\u00f1o por ca\u00edda"),
        RIFT_MEDIC("M\u00e9dico de Grieta", 600L, "Reanima en 6s en vez de 10s"),
        RESONANT_FORGE("Forja Resonante", 800L, "15% +1 Hierro extra en forja"),
        LIGHT_STEP("Paso Ligero", 1000L, "SPEED I por 4s al reaparecer");

        public final String displayName;
        public final long price;
        public final String description;

        Card(String displayName, long price, String description) {
            this.displayName = displayName;
            this.price = price;
            this.description = description;
        }

        public boolean isFree() { return price == 0L; }

        public static Card parse(String raw) {
            if (raw == null) return SUPPLY_FAST;
            for (Card c : values()) if (c.name().equalsIgnoreCase(raw) || c.displayName.equalsIgnoreCase(raw)) return c;
            return SUPPLY_FAST;
        }
    }

    public enum BuyResult { OK, ALREADY_OWNED, INSUFFICIENT_FUNDS, INVALID }

    private final Map<UUID, Set<Card>> unlocked = new HashMap<>();
    private final Map<UUID, Card> equipped = new HashMap<>();

    public boolean isUnlocked(UUID id, Card card) {
        if (card == null) return false;
        if (card.isFree()) return true;
        return id != null && unlocked.getOrDefault(id, Collections.emptySet()).contains(card);
    }

    public void unlock(UUID id, Card card) {
        if (id == null || card == null || card.isFree()) return;
        unlocked.computeIfAbsent(id, k -> EnumSet.noneOf(Card.class)).add(card);
    }

    public BuyResult buy(UUID id, Card card, long balance) {
        if (id == null || card == null) return BuyResult.INVALID;
        if (isUnlocked(id, card)) return BuyResult.ALREADY_OWNED;
        if (balance < card.price) return BuyResult.INSUFFICIENT_FUNDS;
        unlock(id, card);
        equipped.put(id, card);
        return BuyResult.OK;
    }

    public boolean equip(UUID id, Card card) {
        if (id == null || card == null || !isUnlocked(id, card)) return false;
        equipped.put(id, card);
        return true;
    }

    public Card activeCard(UUID id) {
        if (id == null) return Card.SUPPLY_FAST;
        Card c = equipped.get(id);
        return (c != null && isUnlocked(id, c)) ? c : Card.SUPPLY_FAST;
    }

    public int reviveTicksFor(UUID helperId) {
        return activeCard(helperId) == Card.RIFT_MEDIC ? MEDIC_REVIVE_TICKS : BASE_REVIVE_TICKS;
    }

    public int reviveSecondsFor(UUID helperId) {
        return activeCard(helperId) == Card.RIFT_MEDIC ? MEDIC_REVIVE_SECONDS : BASE_REVIVE_SECONDS;
    }

    public double fallDamageMultiplier(UUID id) {
        return activeCard(id) == Card.VOID_FEET ? VOID_FEET_FALL_MULT : 1.0;
    }

    public int respawnSpeedTicks(UUID id) {
        return activeCard(id) == Card.LIGHT_STEP ? LIGHT_STEP_SPEED_TICKS : 40; // default 2s or 4s with card
    }

    public void save(Path path) throws IOException {
        Set<UUID> all = new TreeSet<>(Comparator.comparing(UUID::toString));
        all.addAll(unlocked.keySet());
        all.addAll(equipped.keySet());
        StringBuilder sb = new StringBuilder();
        for (UUID id : all) {
            sb.append(id).append(".active=").append(activeCard(id).name()).append('\n');
            List<String> names = new ArrayList<>();
            for (Card c : unlocked.getOrDefault(id, Collections.emptySet())) names.add(c.name());
            Collections.sort(names);
            sb.append(id).append(".unlocked=").append(String.join(",", names)).append('\n');
        }
        if (path.getParent() != null) Files.createDirectories(path.getParent());
        Files.write(path, sb.toString().getBytes(StandardCharsets.UTF_8));
    }

    public static PassiveRiftCards load(Path path) throws IOException {
        PassiveRiftCards store = new PassiveRiftCards();
        if (path == null || !Files.isRegularFile(path)) return store;
        for (String line : Files.readAllLines(path, StandardCharsets.UTF_8)) {
            int eq = line.indexOf('=');
            if (eq <= 0) continue;
            String k = line.substring(0, eq).trim();
            String v = line.substring(eq + 1).trim();
            int dot = k.indexOf('.');
            if (dot <= 0) continue;
            UUID id;
            try { id = UUID.fromString(k.substring(0, dot)); } catch (IllegalArgumentException ex) { continue; }
            String field = k.substring(dot + 1);
            if ("active".equals(field)) store.equipped.put(id, Card.parse(v));
            else if ("unlocked".equals(field) && !v.isEmpty()) {
                for (String tok : v.split(",")) {
                    Card c = Card.parse(tok.trim());
                    if (!c.isFree()) store.unlock(id, c);
                }
            }
        }
        return store;
    }
}
