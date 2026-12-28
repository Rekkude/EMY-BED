package io.recodex.bedwars.platform;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/**
 * Pure-Java registry and persistence store for customizable Victory Animations (ENDING phase).
 * All 5 animations are 100% visual (0 damage, 0 fire, 0 pickupable items, 0 permanent block edits).
 * Zero Bukkit dependencies for deterministic unit testing and dual 1.8.8 / 1.21.4 safety.
 */
public final class VictoryAnimationRegistry {
    public enum VictoryAnimationType {
        CLASSIC_FIREWORKS("Fuegos Tem\u00e1ticos", 0L, "R\u00e1faga de fuegos con los colores del modo"),
        LIGHTNING_STORM("Tormenta de Rayos", 250L, "Anillo de rel\u00e1mpagos visuales sin da\u00f1o"),
        GOLD_FOUNTAIN("Fuente de Tesoros", 400L, "Fuente de oro, diamantes y esmeraldas visuales"),
        VOID_VORTEX("V\u00f3rtice de Grieta", 550L, "Doble espiral ascendente morada y celeste"),
        TEAM_CONFETTI("Lluvia del Equipo", 700L, "Explosi\u00f3n festiva del color de tu equipo");

        public final String displayName;
        public final long price;
        public final String description;

        VictoryAnimationType(String displayName, long price, String description) {
            this.displayName = displayName;
            this.price = price;
            this.description = description;
        }

        public boolean isFree() { return price == 0L; }

        public static VictoryAnimationType parse(String raw) {
            if (raw == null) return CLASSIC_FIREWORKS;
            for (VictoryAnimationType t : values()) {
                if (t.name().equalsIgnoreCase(raw) || t.displayName.equalsIgnoreCase(raw)) return t;
            }
            return CLASSIC_FIREWORKS;
        }
    }

    public enum BuyResult { OK, ALREADY_OWNED, INSUFFICIENT_FUNDS, INVALID }

    public static final String GUI_TITLE = "\u00a76\u2726 \u00a7lAnimaciones de Victoria";

    private final Map<UUID, Set<VictoryAnimationType>> unlocked = new HashMap<>();
    private final Map<UUID, VictoryAnimationType> equipped = new HashMap<>();

    public boolean isUnlocked(UUID id, VictoryAnimationType type) {
        if (type == null) return false;
        if (type.isFree()) return true;
        return id != null && unlocked.getOrDefault(id, Collections.emptySet()).contains(type);
    }

    public VictoryAnimationType active(UUID id) {
        if (id == null) return VictoryAnimationType.CLASSIC_FIREWORKS;
        VictoryAnimationType eq = equipped.get(id);
        return (eq != null && isUnlocked(id, eq)) ? eq : VictoryAnimationType.CLASSIC_FIREWORKS;
    }

    public BuyResult buy(UUID id, VictoryAnimationType type, long balance) {
        if (id == null || type == null) return BuyResult.INVALID;
        if (isUnlocked(id, type)) return BuyResult.ALREADY_OWNED;
        if (balance < type.price) return BuyResult.INSUFFICIENT_FUNDS;
        unlocked.computeIfAbsent(id, k -> EnumSet.noneOf(VictoryAnimationType.class)).add(type);
        equipped.put(id, type);
        return BuyResult.OK;
    }

    public boolean equip(UUID id, VictoryAnimationType type) {
        if (id == null || type == null || !isUnlocked(id, type)) return false;
        equipped.put(id, type);
        return true;
    }

    public String statusLine(UUID id, VictoryAnimationType type) {
        if (active(id) == type) return "\u00a7a\u2714 EQUIPADA";
        if (isUnlocked(id, type)) return "\u00a7e\u2726 DESBLOQUEADA \u00a78(Clic para equipar)";
        return "\u00a76\ud83d\udd12 " + type.price + " Monedas \u00a78(Clic izq.: Comprar)";
    }

    public void save(Path path) throws IOException {
        Set<UUID> all = new TreeSet<>(Comparator.comparing(UUID::toString));
        all.addAll(unlocked.keySet());
        all.addAll(equipped.keySet());
        StringBuilder sb = new StringBuilder();
        for (UUID id : all) {
            List<String> names = new ArrayList<>();
            for (VictoryAnimationType t : unlocked.getOrDefault(id, Collections.emptySet())) names.add(t.name());
            Collections.sort(names);
            sb.append(id).append(".unlocked=").append(String.join(",", names)).append('\n');
            sb.append(id).append(".equipped=").append(active(id).name()).append('\n');
        }
        if (path.getParent() != null) Files.createDirectories(path.getParent());
        Files.write(path, sb.toString().getBytes(StandardCharsets.UTF_8));
    }

    public static VictoryAnimationRegistry load(Path path) throws IOException {
        VictoryAnimationRegistry reg = new VictoryAnimationRegistry();
        if (path == null || !Files.isRegularFile(path)) return reg;
        for (String line : Files.readAllLines(path, StandardCharsets.UTF_8)) {
            int eq = line.indexOf('=');
            if (eq <= 0) continue;
            String key = line.substring(0, eq).trim();
            String val = line.substring(eq + 1).trim();
            int dot = key.indexOf('.');
            if (dot <= 0) continue;
            UUID id;
            try { id = UUID.fromString(key.substring(0, dot)); } catch (IllegalArgumentException ex) { continue; }
            String field = key.substring(dot + 1);
            if ("unlocked".equals(field) && !val.isEmpty()) {
                for (String tok : val.split(",")) {
                    VictoryAnimationType t = VictoryAnimationType.parse(tok.trim());
                    if (!t.isFree()) reg.unlocked.computeIfAbsent(id, k -> EnumSet.noneOf(VictoryAnimationType.class)).add(t);
                }
            } else if ("equipped".equals(field)) {
                reg.equipped.put(id, VictoryAnimationType.parse(val));
            }
        }
        return reg;
    }
}
