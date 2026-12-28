package io.recodex.bedwars.platform;

import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.UUID;

/**
 * Pure-Java model & palette rules for the 3D Hall of Legends (zero Bukkit dependency).
 * Supports 4 automatic preset styles: emy, medieval, obsidian, minimal.
 */
public final class HallOfLegendsRules {
    public enum Style {
        EMY("emy", "\u00a76", "\u00a7e",
                "QUARTZ_BLOCK", "GOLD_BLOCK", "IRON_BLOCK", "COPPER_BLOCK", "GOLD_BLOCK"),
        MEDIEVAL("medieval", "\u00a76", "\u00a77",
                "DARK_OAK_PLANKS", "STONE_BRICKS", "IRON_BLOCK", "OXIDIZED_COPPER", "GOLD_BLOCK"),
        OBSIDIAN("obsidian", "\u00a7d", "\u00a7b",
                "OBSIDIAN", "DEEPSLATE", "AMETHYST_BLOCK", "NETHERITE_BLOCK", "QUARTZ_BLOCK"),
        MINIMAL("minimal", "\u00a7f", "\u00a77",
                null, null, null, null, null);

        public final String id;
        public final String primaryColor;
        public final String secondaryColor;
        public final String baseBlock;
        public final String top1Block;
        public final String top2Block;
        public final String top3Block;
        public final String trimBlock;

        Style(String id, String primaryColor, String secondaryColor,
              String baseBlock, String top1Block, String top2Block, String top3Block, String trimBlock) {
            this.id = id;
            this.primaryColor = primaryColor;
            this.secondaryColor = secondaryColor;
            this.baseBlock = baseBlock;
            this.top1Block = top1Block;
            this.top2Block = top2Block;
            this.top3Block = top3Block;
            this.trimBlock = trimBlock;
        }

        public boolean placesBlocks() {
            return this != MINIMAL && baseBlock != null;
        }

        public String accentForRank(int rank) {
            if (rank == 1) return top1Block;
            if (rank == 2) return top2Block;
            return top3Block;
        }

        public static Style parseSafe(String raw) {
            if (raw == null || raw.trim().isEmpty()) return EMY;
            String n = raw.trim().toLowerCase(Locale.ROOT);
            for (Style s : values()) if (s.id.equals(n)) return s;
            return EMY;
        }
    }

    public static final class LegendSnapshot {
        public final int rank;
        public final UUID uuid;
        public final String playerName;
        public final long wins;
        public final long beds;
        public final String balloon;

        public LegendSnapshot(int rank, UUID uuid, String playerName, long wins, long beds, String balloon) {
            this.rank = rank;
            this.uuid = uuid;
            this.playerName = playerName == null || playerName.trim().isEmpty() ? "---" : playerName.trim();
            this.wins = Math.max(0L, wins);
            this.beds = Math.max(0L, beds);
            this.balloon = balloon == null || balloon.trim().isEmpty() ? "Est\u00e1ndar" : balloon.trim();
        }
    }

    public static final List<String> DEFAULT_HOLOGRAM_FORMAT = Collections.unmodifiableList(Arrays.asList(
            "&6&l#%rank% &f%player%",
            "&7Victorias: &e%wins% &8| &7Camas: &b%beds%"
    ));

    private HallOfLegendsRules() {}

    public static boolean shouldAnimate(double minDistanceSq, double renderDistance) {
        if (!Double.isFinite(minDistanceSq) || !Double.isFinite(renderDistance) || renderDistance <= 0.0) return false;
        return minDistanceSq <= (renderDistance * renderDistance);
    }

    public static double nextRotationYaw(double currentYaw, double speedDegPerTick) {
        double next = (currentYaw + speedDegPerTick) % 360.0;
        return next < 0.0 ? next + 360.0 : next;
    }

    public static String formatLine(String template, LegendSnapshot snap) {
        if (template == null || snap == null) return "";
        return template.replace('&', '\u00a7')
                .replace("%rank%", String.valueOf(snap.rank))
                .replace("%player%", snap.playerName)
                .replace("%wins%", String.valueOf(snap.wins))
                .replace("%beds%", String.valueOf(snap.beds))
                .replace("%balloon%", snap.balloon);
    }

    public static String formatSummary(LegendSnapshot snap, Style style) {
        Style st = style == null ? Style.EMY : style;
        return st.primaryColor + "\u2726 Top #" + snap.rank + " \u00a7f" + snap.playerName
                + " \u00a78| " + st.secondaryColor + "Victorias: \u00a7e" + snap.wins
                + " \u00a78| \u00a77Camas: \u00a7b" + snap.beds
                + " \u00a78| \u00a77Globo: \u00a7d" + snap.balloon;
    }

    public static double pedestalHeightForRank(int rank) {
        if (rank == 1) return 2.0;
        if (rank == 2) return 1.5;
        return 1.0;
    }
}
