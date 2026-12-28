package io.recodex.bedwars.platform;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.*;
import java.util.*;

/**
 * Pure-Java catalog and persistence model for EMY-BED cosmetics
 * (island balloon skins & bed break effects).
 * Zero Bukkit dependencies for deterministic unit testing and dual 1.8.8 / 1.21.4 compatibility.
 */
public final class CosmeticsRules {
    public enum BalloonSkin {
        CLASSIC("Cl\u00e1sico", 0L),
        CASINO_CHIP("Ficha All-In", 1200L),
        AMETHYST_CRYSTAL("Cristal de Amatista", 1400L),
        GOLD("Corona dorada", 800L);

        public final String label;
        public final long defaultPrice;

        BalloonSkin(String label, long defaultPrice) {
            this.label = label;
            this.defaultPrice = defaultPrice;
        }

        public static BalloonSkin parse(String raw) {
            if (raw == null) return CLASSIC;
            for (BalloonSkin s : values()) if (s.name().equalsIgnoreCase(raw)) return s;
            return CLASSIC;
        }
    }

    public enum BedBreakEffect {
        NONE("Ninguno", 0L),
        SOFT_LIGHTNING("Rayo cosm\u00e9tico", 850L),
        FIREWORKS("Fuegos artificiales de equipo", 1000L),
        AMETHYST_BURST("Explosi\u00f3n de Amatista", 1300L);

        public final String label;
        public final long defaultPrice;

        BedBreakEffect(String label, long defaultPrice) {
            this.label = label;
            this.defaultPrice = defaultPrice;
        }

        public static BedBreakEffect parse(String raw) {
            if (raw == null) return NONE;
            for (BedBreakEffect e : values()) if (e.name().equalsIgnoreCase(raw)) return e;
            return NONE;
        }
    }

    public enum PurchaseResult { OK, ALREADY_OWNED, INSUFFICIENT_FUNDS, INVALID }

    /** Minimal persistent per-UUID profile store for coins, unlocked items, and active selections. */
    public static final class ProfileStore {
        private final Map<UUID, Long> coins = new HashMap<>();
        private final Map<UUID, Set<String>> unlocked = new HashMap<>();
        private final Map<UUID, BalloonSkin> selectedBalloon = new HashMap<>();
        private final Map<UUID, BedBreakEffect> selectedBedBreak = new HashMap<>();

        public long balance(UUID id) {
            return id == null ? 0L : coins.getOrDefault(id, 0L);
        }

        public void addCoins(UUID id, long amount) {
            if (id == null || amount <= 0L) return;
            coins.put(id, balance(id) + amount);
        }

        public boolean isBalloonUnlocked(UUID id, BalloonSkin skin) {
            if (skin == null) return false;
            if (skin.defaultPrice == 0L) return true;
            return id != null && unlocked.getOrDefault(id, Collections.emptySet()).contains("BALLOON:" + skin.name());
        }

        public boolean isBedBreakUnlocked(UUID id, BedBreakEffect eff) {
            if (eff == null) return false;
            if (eff.defaultPrice == 0L) return true;
            return id != null && unlocked.getOrDefault(id, Collections.emptySet()).contains("BED:" + eff.name());
        }

        public PurchaseResult buyBalloon(UUID id, BalloonSkin skin) {
            if (id == null || skin == null) return PurchaseResult.INVALID;
            if (isBalloonUnlocked(id, skin)) return PurchaseResult.ALREADY_OWNED;
            long bal = balance(id);
            if (bal < skin.defaultPrice) return PurchaseResult.INSUFFICIENT_FUNDS;
            coins.put(id, bal - skin.defaultPrice);
            unlocked.computeIfAbsent(id, k -> new LinkedHashSet<>()).add("BALLOON:" + skin.name());
            selectedBalloon.put(id, skin);
            return PurchaseResult.OK;
        }

        public PurchaseResult buyBedBreak(UUID id, BedBreakEffect eff) {
            if (id == null || eff == null) return PurchaseResult.INVALID;
            if (isBedBreakUnlocked(id, eff)) return PurchaseResult.ALREADY_OWNED;
            long bal = balance(id);
            if (bal < eff.defaultPrice) return PurchaseResult.INSUFFICIENT_FUNDS;
            coins.put(id, bal - eff.defaultPrice);
            unlocked.computeIfAbsent(id, k -> new LinkedHashSet<>()).add("BED:" + eff.name());
            selectedBedBreak.put(id, eff);
            return PurchaseResult.OK;
        }

        public boolean equipBalloon(UUID id, BalloonSkin skin) {
            if (!isBalloonUnlocked(id, skin)) return false;
            selectedBalloon.put(id, skin);
            return true;
        }

        public boolean equipBedBreak(UUID id, BedBreakEffect eff) {
            if (!isBedBreakUnlocked(id, eff)) return false;
            selectedBedBreak.put(id, eff);
            return true;
        }

        public BalloonSkin activeBalloon(UUID id) {
            return id == null ? BalloonSkin.CLASSIC : selectedBalloon.getOrDefault(id, BalloonSkin.CLASSIC);
        }

        public BedBreakEffect activeBedBreak(UUID id) {
            return id == null ? BedBreakEffect.NONE : selectedBedBreak.getOrDefault(id, BedBreakEffect.NONE);
        }

        public void save(Path path) throws IOException {
            Set<UUID> allIds = new TreeSet<>(Comparator.comparing(UUID::toString));
            allIds.addAll(coins.keySet());
            allIds.addAll(unlocked.keySet());
            allIds.addAll(selectedBalloon.keySet());
            allIds.addAll(selectedBedBreak.keySet());
            StringBuilder sb = new StringBuilder();
            for (UUID id : allIds) {
                sb.append(id).append(".coins=").append(balance(id)).append('\n');
                sb.append(id).append(".balloon=").append(activeBalloon(id).name()).append('\n');
                sb.append(id).append(".bed=").append(activeBedBreak(id).name()).append('\n');
                List<String> unl = new ArrayList<>(unlocked.getOrDefault(id, Collections.emptySet()));
                Collections.sort(unl);
                sb.append(id).append(".unlocked=").append(String.join(",", unl)).append('\n');
            }
            if (path.getParent() != null) Files.createDirectories(path.getParent());
            Files.write(path, sb.toString().getBytes(StandardCharsets.UTF_8));
        }

        public static ProfileStore load(Path path) throws IOException {
            ProfileStore store = new ProfileStore();
            if (path == null || !Files.isRegularFile(path)) return store;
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
                if ("coins".equals(field)) {
                    try { store.coins.put(id, Math.max(0L, Long.parseLong(val))); } catch (NumberFormatException ignored) {}
                } else if ("balloon".equals(field)) {
                    store.selectedBalloon.put(id, BalloonSkin.parse(val));
                } else if ("bed".equals(field)) {
                    store.selectedBedBreak.put(id, BedBreakEffect.parse(val));
                } else if ("unlocked".equals(field) && !val.isEmpty()) {
                    Set<String> set = store.unlocked.computeIfAbsent(id, k -> new LinkedHashSet<>());
                    for (String tok : val.split(",")) if (!tok.trim().isEmpty()) set.add(tok.trim());
                }
            }
            return store;
        }
    }

    private CosmeticsRules() {}
}
