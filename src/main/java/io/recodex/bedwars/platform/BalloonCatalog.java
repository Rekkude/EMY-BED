package io.recodex.bedwars.platform;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * Single source of truth for EMY-BED island balloons (30 total, 0 duplicate IDs,
 * 100% backward-compatible with existing saved IDs + dynamic PLAYER_HEAD "Tu Cabeza").
 * Priced from BASE = 800 coins (~4.8 average wins).
 * Zero Bukkit dependencies for deterministic unit testing.
 */
public final class BalloonCatalog {
    public static final long BASE_PRICE = 800L;

    public enum Rarity {
        FREE("Gratis", "\u00a7f", "WHITE_STAINED_GLASS_PANE", 0),
        COMMON("Com\u00fan", "\u00a7a", "LIME_STAINED_GLASS_PANE", 1),
        RARE("Raro", "\u00a7b", "LIGHT_BLUE_STAINED_GLASS_PANE", 2),
        EPIC("\u00c9pico", "\u00a75", "PURPLE_STAINED_GLASS_PANE", 3),
        LEGENDARY("Legendario", "\u00a76", "ORANGE_STAINED_GLASS_PANE", 4);

        public final String label;
        public final String color;
        public final String borderPane;
        public final int rank;

        Rarity(String label, String color, String borderPane, int rank) {
            this.label = label;
            this.color = color;
            this.borderPane = borderPane;
            this.rank = rank;
        }
    }

    public static final class BalloonDef {
        public final String id;
        public final String label;
        public final Rarity rarity;
        public final long defaultPrice;
        public final String modernIcon;
        public final String legacyIcon;
        public final String textureHash; // optional Mojang skin hash
        public final String shortDesc;

        public BalloonDef(String id, String label, Rarity rarity, long defaultPrice,
                          String modernIcon, String legacyIcon, String textureHash, String shortDesc) {
            this.id = id;
            this.label = label;
            this.rarity = rarity;
            this.defaultPrice = defaultPrice;
            this.modernIcon = modernIcon;
            this.legacyIcon = legacyIcon;
            this.textureHash = textureHash;
            this.shortDesc = shortDesc;
        }

        public boolean isDynamicPlayerHead() {
            return "PLAYER_HEAD".equalsIgnoreCase(id);
        }
    }

    private static final List<BalloonDef> ALL = new ArrayList<>();
    private static final Map<String, BalloonDef> BY_ID = new LinkedHashMap<>();

    // Verified HTTP 200 Mojang texture hashes (reused from CosmeticsManager)
    public static final String TEX_RED_BALLOON    = "52dd11da04252f76b6934bc26612f54f264f30eed74df89941209e191bebc0a2";
    public static final String TEX_BLUE_BALLOON   = "b03338e1e9ae77cb28a195790fcbc0601c6588830ca429af19205c3e0642bed7";
    public static final String TEX_YELLOW_BALLOON = "cb1ae7a471729651b5667b81694e492808c5090c2b168f0a9190fd002ee50a26";
    public static final String TEX_WHITE_BALLOON  = "506e6d83cf7ed5cf7bf0e018ecb6039b046d8dc6db5569014fcab37b617f1399";
    public static final String TEX_GOLD_CROWN     = "91b0a5bbc697c0c42a6cf1b9c4c4435b07322fce5bb27d82b6930843e5ab7a09";
    public static final String TEX_BLAZE          = "b78ef2e4cf2c41a2d14bfde9caff10219f5b1bf5b35a49eb51c6467882cb5f0";
    public static final String TEX_ICE_CLEAR      = "82da68bbc9bd4ccbc6dac39dfde5db5b0bca8358224b4df3fbf0fb6f37bf7499";
    public static final String TEX_POKEBALL       = "d43d4b7ac24a1d650ddf73bd140f49fc12d2736fc14a8dc25c0f3f29d85f8f";
    public static final String TEX_EARTH_PLANET   = "1289d5b178626ea23d0b0c3d2df5c085e8375056bf685b5ed5bb477fe8472d94";
    public static final String TEX_DRAGON         = "ffcdae586b52403b92b1857ee4331bac636af08bab92ba5750a54a83331a6353";
    public static final String TEX_STEAMPUNK      = "5123b88846d66e1cfe2f664a36ad4a22b1a4c2f2e4d295f41fe5e929b9e7d8";

    static {
        // FREE (0)
        reg("NONE", "Ninguno", Rarity.FREE, 0L, "BARRIER", "REDSTONE", null, "Sin globo flotante.");
        reg("CLASSIC", "Cl\u00e1sico", Rarity.FREE, 0L, "PLAYER_HEAD", "SKULL_ITEM", TEX_WHITE_BALLOON, "Globo cl\u00e1sico del color de tu equipo.");

        // COMMON (~1.0x BASE = 800-900)
        reg("GOLD", "Globo Dorado", Rarity.COMMON, 800L, "GOLD_INGOT", "GOLD_INGOT", TEX_GOLD_CROWN, "Globo brillante de oro cl\u00e1sico.");
        reg("SLIME", "Slime Saltar\u00edn", Rarity.COMMON, 800L, "SLIME_BALL", "SLIME_BALL", null, "Rebota con estilo sobre tu base.");
        reg("SEA_LANTERN", "Linterna Marina", Rarity.COMMON, 850L, "SEA_LANTERN", "PRISMARINE_CRYSTALS", null, "Luz oce\u00e1nica cristalina.");
        reg("CLASSIC_CYAN", "Cl\u00e1sico Cian", Rarity.COMMON, 900L, "PRISMARINE_CRYSTALS", "INK_SACK", TEX_BLUE_BALLOON, "Variante azul cian del globo cl\u00e1sico.");

        // RARE (~1.7x-2.2x BASE = 1,400-1,750)
        reg("EMERALD", "Esmeralda", Rarity.RARE, 1400L, "EMERALD", "EMERALD", null, "Brillo verde de la isla central.");
        reg("CRIMSON", "Carmes\u00ed", Rarity.RARE, 1400L, "REDSTONE", "REDSTONE", TEX_RED_BALLOON, "Globo rojo intenso de combate.");
        reg("CREEPER", "Creeper", Rarity.RARE, 1450L, "CREEPER_HEAD", "SKULL_ITEM", null, "Un cl\u00e1sico explosivo de Minecraft.");
        reg("DIAMOND", "Diamante", Rarity.RARE, 1500L, "DIAMOND", "DIAMOND", null, "Joya flotante de alto nivel.");
        reg("OBSIDIAN", "Obsidiana", Rarity.RARE, 1500L, "CRYING_OBSIDIAN", "OBSIDIAN", null, "Oscuro e indestructible.");
        reg("BLAZE", "Blaze / Fuego", Rarity.RARE, 1500L, "BLAZE_POWDER", "BLAZE_POWDER", TEX_BLAZE, "Energ\u00eda ardiente del Nether.");
        reg("ICE", "Hielo Cristalino", Rarity.RARE, 1500L, "PACKED_ICE", "ICE", TEX_ICE_CLEAR, "Escarcha brillante flotando.");
        reg("ENDERMAN", "Enderman", Rarity.RARE, 1550L, "ENDER_EYE", "EYE_OF_ENDER", null, "Te observa desde las alturas.");
        reg("TNT", "TNT", Rarity.RARE, 1600L, "TNT", "TNT", null, "Peligro a\u00e9reo sobre tu isla.");
        reg("MAGMA", "Bola de Magma", Rarity.RARE, 1650L, "MAGMA_CREAM", "MAGMA_CREAM", null, "N\u00facleo volc\u00e1nico candente.");
        reg("GOLDEN_APPLE", "Manzana Dorada", Rarity.RARE, 1750L, "GOLDEN_APPLE", "GOLDEN_APPLE", null, "S\u00edmbolo de victoria en PvP.");

        // EPIC (~3.0x-4.0x BASE = 2,400-3,200)
        reg("CASINO_CHIP", "Ficha All-In", Rarity.EPIC, 2400L, "GOLD_BLOCK", "GOLD_BLOCK", null, "Edici\u00f3n especial Blitz Casino.");
        reg("AMETHYST_CRYSTAL", "Cristal de Amatista", Rarity.EPIC, 2500L, "AMETHYST_SHARD", "PRISMARINE_CRYSTALS", null, "Resonancia p\u00farpura de la Grieta.");
        reg("FLYING_BED", "Cama Voladora", Rarity.EPIC, 2600L, "RED_BED", "BED", null, "Tu cama vigila desde el cielo.");
        reg("FALLOUT_CORE", "N\u00facleo Radiactivo", Rarity.EPIC, 2800L, "BEACON", "EMERALD", null, "Edici\u00f3n especial Refugio 77.");
        reg("POKEBALL", "Bola Bicolor Arcade", Rarity.EPIC, 2800L, "ENDER_PEARL", "ENDER_PEARL", TEX_POKEBALL, "Cl\u00e1sica esfera arcade coleccionable.");
        reg("PLAYER_HEAD", "Tu Cabeza", Rarity.EPIC, 3000L, "PLAYER_HEAD", "SKULL_ITEM", null, "Usa tu propia skin real como globo.");
        reg("STEAMPUNK", "Steampunk", Rarity.EPIC, 3100L, "COMPASS", "COMPASS", TEX_STEAMPUNK, "Engranajes y bronce flotante.");

        // LEGENDARY (~5.0x-7.0x BASE = 4,000-5,600)
        reg("PLANET", "Globo Terr\u00e1queo", Rarity.LEGENDARY, 4000L, "MAP", "EMPTY_MAP", TEX_EARTH_PLANET, "Un planeta entero sobre tu base.");
        reg("BACKROOMS_ZERO", "Cubo Amarillo 0", Rarity.LEGENDARY, 4400L, "SPONGE", "SPONGE", null, "Edici\u00f3n especial Nivel 0.");
        reg("ROYAL_CROWN", "Corona Dorada", Rarity.LEGENDARY, 4600L, "GOLDEN_HELMET", "GOLD_HELMET", TEX_GOLD_CROWN, "La corona definitiva de campe\u00f3n.");
        reg("WITHER", "Wither", Rarity.LEGENDARY, 4800L, "WITHER_SKELETON_SKULL", "SKULL_ITEM", null, "Terror ancestral sobre tu isla.");
        reg("DRAGON", "Drag\u00f3n del End", Rarity.LEGENDARY, 5200L, "DRAGON_EGG", "DRAGON_EGG", TEX_DRAGON, "El s\u00edmbolo supremo de BedWars.");
        reg("COSMIC_STAR", "Estrella C\u00f3smica", Rarity.LEGENDARY, 5600L, "NETHER_STAR", "NETHER_STAR", null, "Resplandor estelar legendario.");
    }

    private static void reg(String id, String label, Rarity rarity, long price,
                            String modernIcon, String legacyIcon, String tex, String desc) {
        BalloonDef d = new BalloonDef(id, label, rarity, price, modernIcon, legacyIcon, tex, desc);
        ALL.add(d);
        BY_ID.put(id, d);
    }

    public static String normalizeId(String raw) {
        if (raw == null) return "NONE";
        String k = raw.trim().toUpperCase(Locale.ROOT);
        if ("BLAZE_FIRE".equals(k)) return "BLAZE";
        if ("ICE_CYAN".equals(k)) return "ICE";
        if ("POKEBALL".equals(k)) return "POKEBALL";
        return k;
    }

    public static List<BalloonDef> all() {
        return Collections.unmodifiableList(ALL);
    }

    public static String[] allIds() {
        String[] out = new String[ALL.size()];
        for (int i = 0; i < ALL.size(); i++) out[i] = ALL.get(i).id;
        return out;
    }

    public static BalloonDef find(String rawId) {
        return BY_ID.get(normalizeId(rawId));
    }

    public static boolean hasDuplicates() {
        Set<String> seen = new HashSet<>();
        for (BalloonDef d : ALL) {
            if (!seen.add(d.id)) return true;
        }
        return false;
    }

    public static long effectivePrice(String id, Map<String, Long> overrides) {
        BalloonDef d = find(id);
        if (d == null) return 0L;
        if (overrides != null) {
            Long ov = overrides.get(d.id);
            if (ov != null && ov >= 0L) return ov;
        }
        return d.defaultPrice;
    }

    public static boolean isEnabled(String id, Map<String, Boolean> enabledOverrides) {
        BalloonDef d = find(id);
        if (d == null) return false;
        if (enabledOverrides != null) {
            Boolean en = enabledOverrides.get(d.id);
            if (en != null) return en;
        }
        return true;
    }

    public static Rarity rarityByPriceOrDef(String id, long effectivePrice) {
        BalloonDef d = find(id);
        if (d != null) return d.rarity;
        if (effectivePrice <= 0L) return Rarity.FREE;
        if (effectivePrice <= 1000L) return Rarity.COMMON;
        if (effectivePrice <= 1900L) return Rarity.RARE;
        if (effectivePrice <= 3500L) return Rarity.EPIC;
        return Rarity.LEGENDARY;
    }

    private BalloonCatalog() {}
}
